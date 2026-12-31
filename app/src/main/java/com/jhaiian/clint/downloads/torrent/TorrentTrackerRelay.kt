package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Network
import android.util.Base64
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadDns
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.Dns
import okhttp3.HttpUrl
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

    private class VpnClient(val network: Network, val client: OkHttpClient)

    private class VpnDns(private val network: Network) : Dns {
        override fun lookup(hostname: String): List<InetAddress> = network.getAllByName(hostname).toList()
    }

    private class Reply(val code: Int, val body: ByteArray = ByteArray(0))

    private val token = UUID.randomUUID().toString().replace("-", "")
    private val server = ServerSocket(0, BACKLOG, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(MAX_REQUESTS, "clint-torrent-relay"))
    private var vpnClient: VpnClient? = null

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

    fun wrap(url: String): String {
        if (url.toHttpUrlOrNull() == null) return url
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
        val reply = trackerUrl(target)?.let { forward(it, userAgent) } ?: Reply(HTTP_BAD_GATEWAY)
        val head = "HTTP/1.1 ${reply.code} Tracker\r\nContent-Type: text/plain\r\nContent-Length: ${reply.body.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(head.toByteArray() + reply.body)
            flush()
        }
    }

    private fun trackerUrl(target: String): HttpUrl? {
        val query = target.substringAfter("?$PARAMETER=", "")
        val parameter = query.substringBefore('&')
        if (parameter.substringBefore('.') != token) return null
        val url = String(Base64.decode(parameter.substringAfter('.'), BASE64_FLAGS))
        return (url + (if ('?' in url) "&" else "?") + query.substringAfter('&', "")).toHttpUrlOrNull()
    }

    private fun forward(url: HttpUrl, userAgent: String?): Reply {
        val request = Request.Builder().url(url).apply { if (userAgent != null) header("User-Agent", userAgent) }.build()
        return try {
            client().newCall(request).execute().use { response ->
                val source = response.body.source()
                source.request(MAX_RESPONSE_BYTES)
                Reply(response.code, source.buffer.readByteArray(minOf(source.buffer.size, MAX_RESPONSE_BYTES)))
            }
        } catch (_: IOException) {
            Reply(HTTP_BAD_GATEWAY)
        }
    }

    private fun client(): OkHttpClient {
        if (!TorrentNetwork.isVpnOnly(context)) return directClient
        val network = TorrentNetwork.vpn(context)?.network ?: throw IOException("No VPN connection")
        synchronized(this) {
            vpnClient?.takeIf { it.network == network }?.let { return it.client }
            val client = directClient.newBuilder()
                .socketFactory(network.socketFactory)
                .dns(if (DownloadDns.isSecure(context)) DownloadDns else VpnDns(network))
                .build()
            vpnClient = VpnClient(network, client)
            return client
        }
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
        const val USER_AGENT_HEADER = "User-Agent:"
        const val BASE64_FLAGS = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        const val BACKLOG = 64
        const val MAX_REQUESTS = 48
        const val MAX_HEADERS = 64
        const val SOCKET_TIMEOUT_MS = 10_000
        const val CALL_TIMEOUT_SECONDS = 25L
        const val MAX_RESPONSE_BYTES = 1024L * 1024L
        const val HTTP_BAD_GATEWAY = 502
    }
}
