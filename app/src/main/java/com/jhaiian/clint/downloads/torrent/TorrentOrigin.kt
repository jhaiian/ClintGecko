package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedClient
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

internal sealed interface TorrentOrigin {
    class Magnet(val magnet: TorrentMagnet) : TorrentOrigin
    class Link(val url: String, val userAgent: String, val referer: String, val cookies: String) : TorrentOrigin
    class FeedLink(val url: String) : TorrentOrigin
    class Document(val uri: Uri) : TorrentOrigin
    class LocalFile(val file: File) : TorrentOrigin
}

internal object TorrentOriginReader {

    private const val MAX_FILE_BYTES = 10 * 1024 * 1024

    suspend fun read(context: Context, origin: TorrentOrigin, onSwarm: (TorrentSwarm) -> Unit): TorrentMetadata {
        val bytes = when (origin) {
            is TorrentOrigin.Magnet -> return TorrentEngine.fetchMetadata(context, origin.magnet, onSwarm)
            is TorrentOrigin.Link -> load { download(origin) } ?: throw TorrentException(context, R.string.download_manual_error_network)
            is TorrentOrigin.FeedLink -> when (val file = load { TorrentFeedClient.open(context, origin.url) }) {
                is TorrentFeedFile.Magnet -> return TorrentEngine.fetchMetadata(context, file.magnet, onSwarm)
                is TorrentFeedFile.Content -> file.bytes
                null -> throw TorrentException(context, R.string.download_manual_error_network)
            }
            is TorrentOrigin.Document -> load { context.contentResolver.openInputStream(origin.uri)?.use(::readUpToLimit) }
            is TorrentOrigin.LocalFile -> load { origin.file.inputStream().use(::readUpToLimit) }
        }
        return runInterruptible(Dispatchers.IO) { bytes?.let { TorrentMetadata.parse(it) } }
            ?: throw TorrentException(context, R.string.torrent_error_invalid_file)
    }

    private suspend fun <T> load(read: () -> T?): T? = runInterruptible(Dispatchers.IO) {
        try {
            read()
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun download(link: TorrentOrigin.Link): ByteArray? {
        val request = Request.Builder().url(link.url).header("User-Agent", link.userAgent)
        if (link.referer.isNotEmpty()) request.header("Referer", link.referer)
        if (link.cookies.isNotEmpty()) request.header("Cookie", link.cookies)
        return ClintDownloadManager.transferClient.newCall(request.build()).execute().use { response ->
            if (response.isSuccessful) readUpToLimit(response.body.byteStream()) else null
        }
    }

    private fun readUpToLimit(stream: InputStream): ByteArray {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (bytes.size() < MAX_FILE_BYTES) {
            val count = stream.read(buffer)
            if (count < 0) break
            bytes.write(buffer, 0, count)
        }
        return bytes.toByteArray()
    }
}
