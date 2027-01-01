package com.jhaiian.clint.downloads.torrent.feeds

import android.content.Context
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.downloads.torrent.TorrentMagnet
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentRoute
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

internal sealed interface TorrentFeedFile {
    class Magnet(val magnet: TorrentMagnet) : TorrentFeedFile
    class Content(val bytes: ByteArray, val charset: String?) : TorrentFeedFile
}

internal object TorrentFeedClient {

    private const val MAX_BYTES = 10L * 1024 * 1024
    private const val TIMEOUT_SECONDS = 60L

    private val client: OkHttpClient by lazy {
        ClintDownloadManager.transferClient.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
    }

    fun page(context: Context, url: String): TorrentFeedPage {
        if (TorrentNetwork.lacksVpn(context)) throw TorrentFeedException(TorrentFeedFailure.VPN)
        val file = try {
            open(context, url)
        } catch (_: IOException) {
            throw TorrentFeedException(TorrentFeedFailure.NETWORK)
        }
        val content = file as? TorrentFeedFile.Content
        return content?.let { TorrentFeedParser.parse(it.bytes, it.charset, url) } ?: throw TorrentFeedException(TorrentFeedFailure.NOT_A_FEED)
    }

    fun open(context: Context, link: String): TorrentFeedFile {
        if (TorrentLinks.isMagnet(link)) return magnet(link)
        val url = link.toHttpUrlOrNull() ?: throw IOException("Unsupported address")
        val request = Request.Builder().url(url).header("User-Agent", ClintGecko.nativeUserAgent())
        if (url.username.isNotEmpty()) request.header("Authorization", Credentials.basic(url.username, url.password))
        return TorrentRoute.current(context).client(client, context).newCall(request.build()).execute().use { response ->
            val target = response.header("Location").orEmpty()
            if (TorrentLinks.isMagnet(target)) return magnet(target)
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val source = response.body.source()
            if (source.request(MAX_BYTES + 1)) throw IOException("The file is too large")
            TorrentFeedFile.Content(source.buffer.readByteArray(), response.body.contentType()?.charset()?.name())
        }
    }

    private fun magnet(link: String): TorrentFeedFile =
        TorrentFeedFile.Magnet(TorrentLinks.findMagnet(link) ?: throw IOException("Broken magnet link"))
}
