package com.jhaiian.clint.downloads.torrent

import android.net.Network
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.nio.ByteBuffer
import kotlin.random.Random

internal class TorrentUdpTracker(private val proxy: TorrentProxy, private val network: Network?) {

    private class Answer(val bytes: ByteArray, val isIpv6: Boolean) {
        private val buffer = ByteBuffer.wrap(bytes)

        fun int(offset: Int): Int = buffer.getInt(offset)
        fun long(offset: Int): Long = buffer.getLong(offset)
    }

    private class Refusal(val reason: String) : IOException(reason)

    fun announce(host: String, port: Int, query: String): ByteArray = try {
        TorrentSocks(proxy, network).useUdp(ANSWER_TIMEOUT_MS) { relay ->
            DatagramSocket().use { socket ->
                network?.bindSocket(socket)
                socket.soTimeout = ANSWER_TIMEOUT_MS
                val target = TorrentSocks.encode(host, port)
                val connection = ask(socket, relay, target, PROTOCOL_ID, CONNECT, ByteArray(0), CONNECT_BYTES).long(HEADER_BYTES)
                success(ask(socket, relay, target, connection, ANNOUNCE, announcement(query), ANNOUNCE_BYTES))
            }
        }
    } catch (e: Refusal) {
        failure(e.reason)
    }

    private fun ask(
        socket: DatagramSocket,
        relay: InetSocketAddress,
        target: ByteArray,
        connection: Long,
        action: Int,
        body: ByteArray,
        minimumBytes: Int
    ): Answer {
        val transaction = Random.nextInt()
        val header = ByteBuffer.allocate(REQUEST_HEADER_BYTES).putLong(connection).putInt(action).putInt(transaction).array()
        val message = ByteArray(RESERVED_BYTES) + target + header + body
        repeat(ATTEMPTS) {
            socket.send(DatagramPacket(message, message.size, relay))
            val answer = receive(socket, transaction) ?: return@repeat
            if (answer.int(0) == ERROR) throw Refusal(String(answer.bytes, HEADER_BYTES, answer.bytes.size - HEADER_BYTES))
            if (answer.int(0) != action || answer.bytes.size < minimumBytes) throw IOException("Unexpected tracker answer")
            return answer
        }
        throw IOException("The tracker did not answer")
    }

    private fun receive(socket: DatagramSocket, transaction: Int): Answer? {
        val buffer = ByteArray(MAX_ANSWER_BYTES)
        try {
            while (true) {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val start = RESERVED_BYTES + addressBytes(buffer)
                if (packet.length < start + HEADER_BYTES) continue
                val answer = Answer(buffer.copyOfRange(start, packet.length), isIpv6 = buffer[RESERVED_BYTES] == TorrentSocks.IPV6)
                if (answer.int(TRANSACTION_OFFSET) == transaction) return answer
            }
        } catch (_: SocketTimeoutException) {
            return null
        }
    }

    private fun addressBytes(packet: ByteArray): Int = 1 + Short.SIZE_BYTES + when (packet[RESERVED_BYTES]) {
        TorrentSocks.IPV4 -> TorrentSocks.IPV4_BYTES
        TorrentSocks.IPV6 -> TorrentSocks.IPV6_BYTES
        else -> 1 + packet[RESERVED_BYTES + 1].toUByte().toInt()
    }

    private fun announcement(query: String): ByteArray {
        val parameters = query.split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
        fun number(name: String): Long = parameters[name]?.toLongOrNull() ?: 0L
        val event = when (parameters["event"]) {
            "completed" -> 1
            "started" -> 2
            "stopped" -> 3
            else -> 0
        }
        return ByteBuffer.allocate(ANNOUNCE_BODY_BYTES)
            .put(hash(parameters["info_hash"]))
            .put(hash(parameters["peer_id"]))
            .putLong(number("downloaded"))
            .putLong(number("left"))
            .putLong(number("uploaded"))
            .putInt(event)
            .putInt(0)
            .putInt(parameters["key"]?.toLongOrNull(HEX)?.toInt() ?: 0)
            .putInt(parameters["numwant"]?.toIntOrNull() ?: -1)
            .putShort(number("port").toShort())
            .array()
    }

    private fun hash(value: String?): ByteArray {
        val bytes = URLDecoder.decode(value.orEmpty(), Charsets.ISO_8859_1.name()).toByteArray(Charsets.ISO_8859_1)
        if (bytes.size != HASH_BYTES) throw IOException("Incomplete announce")
        return bytes
    }

    private fun success(answer: Answer): ByteArray {
        val peerBytes = Short.SIZE_BYTES + if (answer.isIpv6) TorrentSocks.IPV6_BYTES else TorrentSocks.IPV4_BYTES
        val count = (answer.bytes.size - ANNOUNCE_BYTES) / peerBytes
        val peers = answer.bytes.copyOfRange(ANNOUNCE_BYTES, ANNOUNCE_BYTES + count * peerBytes)
        val name = if (answer.isIpv6) "6:peers6" else "5:peers"
        val counts = "8:completei${answer.int(SEEDERS_OFFSET)}e10:incompletei${answer.int(LEECHERS_OFFSET)}e"
        val numbers = "${counts}8:intervali${answer.int(HEADER_BYTES)}e"
        return "d$numbers$name${peers.size}:".toByteArray() + peers + "e".toByteArray()
    }

    private fun failure(reason: String): ByteArray {
        val bytes = reason.toByteArray()
        return "d14:failure reason${bytes.size}:".toByteArray() + bytes + "e".toByteArray()
    }

    private companion object {
        const val PROTOCOL_ID = 0x41727101980L
        const val CONNECT = 0
        const val ANNOUNCE = 1
        const val ERROR = 3
        const val ATTEMPTS = 2
        const val ANSWER_TIMEOUT_MS = 3_000
        const val HEX = 16
        const val HASH_BYTES = 20
        const val RESERVED_BYTES = 3
        const val HEADER_BYTES = 8
        const val TRANSACTION_OFFSET = 4
        const val LEECHERS_OFFSET = 12
        const val SEEDERS_OFFSET = 16
        const val CONNECT_BYTES = 16
        const val ANNOUNCE_BYTES = 20
        const val REQUEST_HEADER_BYTES = 16
        const val ANNOUNCE_BODY_BYTES = 82
        const val MAX_ANSWER_BYTES = 8 * 1024
    }
}
