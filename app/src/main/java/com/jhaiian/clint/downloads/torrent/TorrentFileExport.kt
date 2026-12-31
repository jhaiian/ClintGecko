package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal object TorrentFileExport {

    private const val SHARE_FOLDER = "shared_torrents"

    fun fileName(name: String): String = TorrentPaths.clean(name) + ".torrent"

    suspend fun save(context: Context, infoHash: String, target: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = read(context, infoHash)
            val stream = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Cannot open the chosen file")
            stream.use { it.write(bytes) }
        }.isSuccess
    }

    suspend fun share(context: Context, infoHash: String, name: String, chooserTitle: String): Boolean {
        val file = withContext(Dispatchers.IO) { runCatching { writeShared(context, infoHash, name) }.getOrNull() } ?: return false
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = TorrentLinks.MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    private fun writeShared(context: Context, infoHash: String, name: String): File {
        val folder = File(context.cacheDir, SHARE_FOLDER)
        folder.deleteRecursively()
        folder.mkdirs()
        return File(folder, fileName(name)).apply { writeBytes(read(context, infoHash)) }
    }

    private fun read(context: Context, infoHash: String): ByteArray =
        TorrentStore.readMetadata(context, infoHash)?.toTorrentFile()?.takeIf { it.isNotEmpty() }
            ?: throw IOException("No torrent file for $infoHash")
}
