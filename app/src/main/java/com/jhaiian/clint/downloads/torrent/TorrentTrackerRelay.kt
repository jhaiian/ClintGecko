package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.util.Base64
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

internal class TorrentTrackerRelay(private val context: Context) : Closeable {

    private class RoutedClient(val route: TorrentRoute, val client: OkHttpClient)

    private class Announce(val tracker: String, val query: String)

    private class Reply(val code: Int, val body: ByteArray = ByteArray(0))

    private val token = UUID.randomUUID().toString().replace("-", "")
    private val server = ServerSocket(0, BACKLOG, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(MAX_REQUESTS, "clint-torrent-relay"))
    private var routedClient: RoutedClient? = null

    private val directClient: OkHttpClient by lazy {
        ClintDownloadManager.transferClient.newBuilder()
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addNetworkInterceptor(LoopbackGuard)
            .build()
    }

    init {
        thread(isDaemon = true, name = "clint-torrent-relay") {
            ignoreErrors {
                while (true) {
                    val socket = server.accept()
                    scope.launch { ignoreErrors { socket.use(::serve) } }
                }
            }
        }
    }

    fun wrap(url: String, usesProxy: Boolean): String? {
        val isSupported = url.toHttpUrlOrNull() != null || usesProxy && url.startsWith(UDP_SCHEME, ignoreCase = true)
        if (!isSupported) return url.takeUnless { usesProxy }
        val encoded = Base64.encodeToString(url.toByteArray(), BASE64_FLAGS)
        return "http://127.0.0.1:${server.localPort}/announce?$PARAMETER=$token.$encoded"
    }

    fun original(url: String): String {
        val encoded = url.substringAfter("?$PARAMETER=$token.", "")
        return if (encoded.isEmpty()) url else String(Base64.decode(encoded, BASE64_FLAGS))
    }

    override fun close() {
        ignoreErrors { server.close() }
        scope.cancel()
    }

    private fun serve(socket: Socket) {
        socket.soTimeout = SOCKET_TIMEOUT_MS
        val reader = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1)
        val target = reader.readLine().orEmpty().split(' ').getOrElse(1) { "" }
        val headers = generateSequence { reader.readLine() }.take(MAX_HEADERS).takeWhile { it.isNotEmpty() }.toList()
        val userAgent = headers.firstOrNull { it.startsWith(USER_AGENT_HEADER, ignoreCase = true) }?.substring(USER_AGENT_HEADER.length)?.trim()
        val reply = readAnnounce(target)?.let { answer(it, userAgent) } ?: Reply(HTTP_BAD_GATEWAY)
        val head = "HTTP/1.1 ${reply.code} Tracker\r\nContent-Type: text/plain\r\nContent-Length: ${reply.body.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(head.toByteArray() + reply.body)
            flush()
        }
    }

    private fun readAnnounce(target: String): Announce? {
        val query = target.substringAfter("?$PARAMETER=", "")
        val parameter = query.substringBefore('&')
        if (parameter.substringBefore('.') != token) return null
        return Announce(String(Base64.decode(parameter.substringAfter('.'), BASE64_FLAGS)), query.substringAfter('&', ""))
    }

    private fun answer(announce: Announce, userAgent: String?): Reply = try {
        val route = TorrentRoute.current(context)
        if (announce.tracker.startsWith(UDP_SCHEME, ignoreCase = true)) announceOverUdp(announce, route)
        else forward(announce, route, userAgent)
    } catch (_: IOException) {
        Reply(HTTP_BAD_GATEWAY)
    }

    private fun announceOverUdp(announce: Announce, route: TorrentRoute): Reply {
        val proxy = route.proxy ?: throw IOException("No proxy for a UDP tracker")
        val address = ("http://" + announce.tracker.substring(UDP_SCHEME.length)).toHttpUrlOrNull() ?: throw IOException("Invalid tracker address")
        return Reply(HTTP_OK, TorrentUdpTracker(proxy, route.network).announce(address.host, address.port, announce.query))
    }

    private fun forward(announce: Announce, route: TorrentRoute, userAgent: String?): Reply {
        val address = announce.tracker + (if ('?' in announce.tracker) "&" else "?") + announce.query
        val url = address.toHttpUrlOrNull() ?: throw IOException("Invalid tracker address")
        val request = Request.Builder().url(url).apply { if (userAgent != null) header("User-Agent", userAgent) }.build()
        return client(route).newCall(request).execute().use { response ->
            val source = response.body.source()
            source.request(MAX_RESPONSE_BYTES)
            Reply(response.code, source.buffer.readByteArray(minOf(source.buffer.size, MAX_RESPONSE_BYTES)))
        }
    }

    private fun client(route: TorrentRoute): OkHttpClient = synchronized(this) {
        routedClient?.takeIf { it.route == route }?.client
            ?: route.client(directClient, context).also { routedClient = RoutedClient(route, it) }
    }

    private object LoopbackGuard : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val route = chain.connection()?.route()
            if (route != null && route.proxy.type() == Proxy.Type.DIRECT) {
                val address = route.socketAddress.address
                if (address == null || address.isLoopbackAddress || address.isAnyLocalAddress) throw IOException("Blocked tracker address")
            }
            return chain.proceed(chain.request())
        }
    }

    private companion object {
        const val PARAMETER = "c"
        const val UDP_SCHEME = "udp://"
        const val USER_AGENT_HEADER = "User-Agent:"
        const val BASE64_FLAGS = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        const val BACKLOG = 64
        const val MAX_REQUESTS = 48
        const val MAX_HEADERS = 64
        const val SOCKET_TIMEOUT_MS = 10_000
        const val CALL_TIMEOUT_SECONDS = 25L
        const val MAX_RESPONSE_BYTES = 1024L * 1024L
        const val HTTP_OK = 200
        const val HTTP_BAD_GATEWAY = 502
    }
}
