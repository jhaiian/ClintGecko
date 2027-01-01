package com.jhaiian.clint.downloads.torrent

import android.content.Context
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadWorker
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

internal class TorrentMaker(
    private val context: Context,
    private val files: TorrentFiles,
    name: String,
    private val onProgress: (percent: Int) -> Unit
) {
    private val name = TorrentPaths.torrentName(name)
    private val pieceBytes = TorrentPieceHasher.pieceBytesFor(files.totalBytes)
    private val buffer = ByteArray(DownloadWorker.SAF_COPY_BUFFER_BYTES)
    private var bytesRead = 0L
    private var shownPercent = 0

    suspend fun make(seeds: Boolean): TorrentCreation.Done {
        ClintDownloadManager.init(context).join()
        val copy = if (seeds && files.root == null) reserveCopy() else null
        try {
            val metadata = TorrentMetadata.parse(torrentFile(hash(copy))) ?: throw TorrentException(context, R.string.torrent_file_export_failed)
            TorrentStore.writeMetadata(context, metadata)
            val root = copy ?: files.root
            if (seeds && root != null) seed(metadata, root, isCopy = copy != null)
            return TorrentCreation.Done(name, metadata.infoHash, metadata.magnet, isSeeding = seeds)
        } catch (e: Throwable) {
            copy?.deleteRecursively()
            throw e
        }
    }

    private fun reserveCopy(): File {
        if (DownloadFileHelper.needsLegacyStoragePermission(context)) throw TorrentException(context, R.string.download_storage_permission_message)
        val biggest = files.entries.maxBy { it.size }
        val directory = DownloadCategories.resolveDir(DownloadCategories.isEnabled(context), DownloadFileHelper.resolveDownloadDir(), biggest.path)
        directory.mkdirs()
        TorrentStorage.requireSpace(context, directory, files.totalBytes)
        return File(directory, TorrentStorage.reserve(context, directory, name, files.isFolder))
    }

    private suspend fun hash(copy: File?): ByteArray {
        val hasher = TorrentPieceHasher(pieceBytes)
        for (entry in files.entries) {
            val target = copy?.let { files.locate(it, entry) }
            target?.parentFile?.mkdirs()
            files.open(context, entry).use { input ->
                target?.outputStream().use { output -> read(input, output, hasher, entry.size) }
            }
        }
        return hasher.finish()
    }

    private suspend fun read(input: InputStream, output: OutputStream?, hasher: TorrentPieceHasher, size: Long) {
        var left = size
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = input.read(buffer)
            if (count == -1) break
            left -= count
            if (left < 0L) break
            hasher.update(buffer, count)
            output?.write(buffer, 0, count)
            showProgress(count)
        }
        if (left != 0L) throw IOException("A file changed while it was being read")
    }

    private fun showProgress(count: Int) {
        bytesRead += count
        val percent = (bytesRead * 100 / files.totalBytes).toInt()
        if (percent == shownPercent) return
        shownPercent = percent
        onProgress(percent)
    }

    private fun torrentFile(pieces: ByteArray): ByteArray {
        val trackers = TorrentTrackers.list(context)
        return Bencode.encode(
            buildMap<String, Any> {
                if (trackers.isNotEmpty()) {
                    put("announce", trackers.first())
                    put("announce-list", trackers.map { listOf(it) })
                }
                put("created by", CREATED_BY)
                put("creation date", System.currentTimeMillis() / 1000)
                put("info", info(pieces))
            }
        )
    }

    private fun info(pieces: ByteArray): Map<String, Any> = buildMap {
        if (files.isFolder) put("files", files.entries.map { mapOf("length" to it.size, "path" to it.path.split('/')) })
        else put("length", files.totalBytes)
        put("name", name)
        put("piece length", pieceBytes)
        put("pieces", pieces)
    }

    private suspend fun seed(metadata: TorrentMetadata, root: File, isCopy: Boolean) {
        if (ClintDownloadManager.findActiveTorrent(metadata.infoHash) != null) {
            if (isCopy) root.deleteRecursively()
            return
        }
        val source = metadata.source().copy(
            rootName = root.name, savePath = root.parent.orEmpty(), reuseExisting = true,
            downloaded = true, seeding = true, startedByUser = true
        )
        if (!TorrentStorage.hasAllFiles(source, metadata)) throw TorrentException(context, R.string.torrent_error_seed_files)
        ClintDownloadManager.addCreatedTorrent(context, source, files.totalBytes)
        TorrentSeeding.resumeByUser(context)
    }

    private companion object {
        const val CREATED_BY = "Clint"
    }
}
