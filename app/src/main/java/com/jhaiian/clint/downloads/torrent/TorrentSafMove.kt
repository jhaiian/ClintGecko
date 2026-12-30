package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.documentfile.provider.DocumentFile
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadLifecycle
import com.jhaiian.clint.downloads.DownloadLog
import com.jhaiian.clint.downloads.DownloadNotificationHelper
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadWorker
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class TorrentSafMove private constructor(
    private val context: Context,
    private var item: DownloadItem,
    private var source: TorrentSource,
    private val files: List<TorrentStoredFile>
) {
    private val totalBytes = files.sumOf { it.size }
    private var copiedBytes = 0L

    private suspend fun run() {
        try {
            item = item.copy(status = DownloadStatus.COPYING_TEMP, copyProgress = 0)
            save()
            DownloadNotificationHelper.showCopyingTempNotification(context, item)
            val moved = withContext(Dispatchers.IO) { if (source.multiFile) moveFolder() else moveFile() }
            source = source.copy(savePath = "", moveTarget = "")
            item = item.copy(
                status = DownloadStatus.DELETING_TEMP, copyProgress = 100, torrent = source,
                filename = DocumentFile.fromTreeUri(context, moved)?.name ?: item.filename, file = null, contentUri = moved.toString()
            )
            save()
            DownloadNotificationHelper.showDeletingTempNotification(context, item)
            withContext(Dispatchers.IO) { TorrentStorage.tempDir(context, item.id).deleteRecursively() }
            DownloadLifecycle.complete(context, item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            DownloadLog.e(item.id, "SAF") { "Moving the torrent to the chosen folder failed (${e.javaClass.simpleName}: ${e.message}); what is left is moved on the next try" }
            DownloadLifecycle.fail(
                context, item, e.message ?: context.getString(R.string.download_error_unknown), kind = DownloadWorker.safFailureKind(e)
            )
        }
    }

    private suspend fun save() {
        ClintDownloadManager.persistDownload(item)
        ClintDownloadManager.publish(item)
    }

    private suspend fun moveFile(): Uri {
        val stored = files.single()
        val directory = directory()
        val name = DownloadFileHelper.uniqueSafName(directory, stored.path)
        val document = SafFolder(context, directory.uri).createFile(name)
        copy(stored, document)
        return document
    }

    private suspend fun moveFolder(): Uri {
        val root = startedRoot() ?: createRoot()
        val folder = SafFolder(context, root)
        val waiting = files.filter { it.file.exists() }
        copiedBytes = totalBytes - waiting.sumOf { it.size }
        waiting.firstOrNull()?.let { folder.delete(TorrentStorage.insideRoot(it.path)) }
        for (stored in waiting) {
            copy(stored, folder.createFile(TorrentStorage.insideRoot(stored.path)))
            stored.file.delete()
        }
        return root
    }

    private fun startedRoot(): Uri? =
        source.moveTarget.ifEmpty { null }?.let(Uri::parse)?.takeIf { DocumentFile.fromTreeUri(context, it)?.isDirectory == true }

    private suspend fun createRoot(): Uri {
        val directory = directory()
        val taken = directory.listFiles().mapNotNullTo(HashSet()) { it.name?.lowercase() }
        val name = generateSequence(0) { it + 1 }
            .map { TorrentPaths.numbered(source.rootName, it, isFolder = true) }
            .first { it.lowercase() !in taken }
        val root = SafFolder(context, directory.uri).createFolder(name)
        source = source.copy(moveTarget = root.toString())
        item = item.copy(torrent = source)
        ClintDownloadManager.persistDownload(item)
        return root
    }

    private fun directory(): DocumentFile {
        val treeUri = DownloadFileHelper.getSafTreeUri(context, item) ?: throw inaccessible(R.string.download_error_saf_no_access)
        val chosen = DocumentFile.fromTreeUri(context, treeUri) ?: throw inaccessible(R.string.download_error_saf_no_access)
        if (!chosen.canWrite()) throw inaccessible(R.string.download_error_saf_not_writable)
        return if (item.categorizeEnabled) DownloadCategories.resolveSafCategoryDir(chosen, source.category) else chosen
    }

    private fun inaccessible(@StringRes message: Int) = DownloadWorker.SafAccessException(context.getString(message))

    private suspend fun copy(stored: TorrentStoredFile, document: Uri) {
        val buffer = ByteArray(DownloadWorker.SAF_COPY_BUFFER_BYTES)
        try {
            val output = context.contentResolver.openOutputStream(document) ?: throw inaccessible(R.string.download_error_saf_no_stream)
            output.use { out ->
                stored.file.inputStream().use { input ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        showCopied(read)
                    }
                }
            }
        } catch (e: Throwable) {
            ignoreErrors { DocumentsContract.deleteDocument(context.contentResolver, document) }
            throw e
        }
    }

    private fun showCopied(bytes: Int) {
        copiedBytes += bytes
        val progress = (copiedBytes * 100 / totalBytes).toInt()
        if (progress == item.copyProgress) return
        item = item.copy(copyProgress = progress)
        DownloadNotificationHelper.showCopyingTempNotificationThrottled(context, item)
        ClintDownloadManager.publish(item)
    }

    companion object {
        suspend fun run(context: Context, item: DownloadItem, source: TorrentSource, metadata: TorrentMetadata) =
            TorrentSafMove(context, item, source, TorrentStorage.files(source, metadata)).run()
    }
}
