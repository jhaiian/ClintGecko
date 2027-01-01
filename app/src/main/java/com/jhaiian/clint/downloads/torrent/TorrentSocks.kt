package com.jhaiian.clint.downloads.torrent

import android.net.Network
import okhttp3.Dns
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.nio.ByteBuffer
import javax.net.SocketFactory

internal class TorrentSocks(private val proxy: TorrentProxy, private val network: Network?) {

    val dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> = listOf(InetAddress.getByAddress(hostname, UNRESOLVED))
    }

    val socketFactory = object : SocketFactory() {
        override fun createSocket(): Socket = TunnelSocket()
        override fun createSocket(host: String, port: Int): Socket = throw UnsupportedOperationException()
        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket = throw UnsupportedOperationException()
        override fun createSocket(host: InetAddress, port: Int): Socket = throw UnsupportedOperationException()
        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
            throw UnsupportedOperationException()
    }

    private inner class TunnelSocket : Socket() {
        override fun connect(endpoint: SocketAddress, timeout: Int) {
            val target = endpoint as InetSocketAddress
            network?.bindSocket(this)
            super.connect(proxyAddress(), timeout)
            request(this, CONNECT, encode(target.hostString, target.port))
        }
    }

    fun <T> useUdp(timeoutMs: Int, action: (InetSocketAddress) -> T): T = Socket().use { control ->
        network?.bindSocket(control)
        control.soTimeout = timeoutMs
        control.connect(proxyAddress(), timeoutMs)
        action(request(control, UDP_ASSOCIATE, encode(ANY_ADDRESS, 0)))
    }

    private fun proxyAddress(): InetSocketAddress =
        InetSocketAddress(network?.getByName(proxy.host) ?: InetAddress.getByName(proxy.host), proxy.port)

    private fun request(socket: Socket, command: Byte, target: ByteArray): InetSocketAddress {
        val input = DataInputStream(socket.getInputStream())
        val output = socket.getOutputStream()
        val methods = if (proxy.username.isEmpty()) byteArrayOf(NO_LOGIN) else byteArrayOf(NO_LOGIN, LOGIN)
        output.write(byteArrayOf(VERSION, methods.size.toByte()) + methods)
        if (input.readByte() != VERSION) throw IOException("Not a SOCKS5 proxy")
        when (input.readByte()) {
            NO_LOGIN -> Unit
            LOGIN -> login(input, output)
            else -> throw IOException("The proxy needs another login method")
        }
        output.write(byteArrayOf(VERSION, command, 0) + target)
        input.readByte()
        val status = input.readUnsignedByte()
        if (status != 0) throw IOException("The proxy refused the request with code $status")
        input.readByte()
        return boundAddress(socket, input)
    }

    private fun login(input: DataInputStream, output: OutputStream) {
        output.write(byteArrayOf(LOGIN_VERSION) + sized(proxy.username) + sized(proxy.password))
        input.readByte()
        if (input.readUnsignedByte() != 0) throw IOException("The proxy refused the login")
    }

    private fun boundAddress(socket: Socket, input: DataInputStream): InetSocketAddress {
        val type = input.readByte()
        val size = when (type) {
            IPV4 -> IPV4_BYTES
            IPV6 -> IPV6_BYTES
            else -> input.readUnsignedByte()
        }
        val bytes = ByteArray(size).also(input::readFully)
        val port = input.readUnsignedShort()
        val address = if (type == HOSTNAME) null else InetAddress.getByAddress(bytes).takeUnless { it.isAnyLocalAddress }
        return InetSocketAddress(address ?: socket.inetAddress, port)
    }

    companion object {
        const val IPV4: Byte = 1
        const val HOSTNAME: Byte = 3
        const val IPV6: Byte = 4
        const val IPV4_BYTES = 4
        const val IPV6_BYTES = 16
        private const val VERSION: Byte = 5
        private const val LOGIN_VERSION: Byte = 1
        private const val NO_LOGIN: Byte = 0
        private const val LOGIN: Byte = 2
        private const val CONNECT: Byte = 1
        private const val UDP_ASSOCIATE: Byte = 3
        private const val MAX_TEXT_BYTES = 255
        private const val ANY_ADDRESS = "0.0.0.0"
        private val UNRESOLVED = byteArrayOf(192.toByte(), 0, 2, 1)

        fun encode(host: String, port: Int): ByteArray {
            val isLiteral = ':' in host || host.all { it.isDigit() || it == '.' }
            val address = if (isLiteral) literal(InetAddress.getByName(host).address) else byteArrayOf(HOSTNAME) + sized(host)
            return address + ByteBuffer.allocate(Short.SIZE_BYTES).putShort(port.toShort()).array()
        }

        private fun literal(bytes: ByteArray): ByteArray = byteArrayOf(if (bytes.size == IPV4_BYTES) IPV4 else IPV6) + bytes

        private fun sized(text: String): ByteArray {
            val bytes = text.toByteArray()
            if (bytes.size > MAX_TEXT_BYTES) throw IOException("Too long for a SOCKS5 proxy")
            return byteArrayOf(bytes.size.toByte()) + bytes
        }
    }
}
