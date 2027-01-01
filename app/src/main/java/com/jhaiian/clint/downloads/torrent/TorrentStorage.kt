package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.DocumentsContract
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadPlacement
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadWorker
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.ignoreErrors
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

internal class TorrentStoredFile(val index: Int, val path: String, val size: Long, val file: File)

internal object TorrentStorage {

    private const val TEMP_PREFIX = "torrent_"

    fun tempDir(context: Context, id: Int): File = File(DownloadFileHelper.tempDownloadDir(context), "$TEMP_PREFIX$id")

    fun sweepTempDirs(context: Context, ids: Set<Int>, before: Long) {
        val kept = ids.mapTo(HashSet()) { "$TEMP_PREFIX$it" }
        DownloadFileHelper.tempDownloadDir(context).listFiles()
            ?.filter { it.isDirectory && it.name.startsWith(TEMP_PREFIX) && it.name !in kept && it.lastModified() < before }
            ?.forEach { it.deleteRecursively() }
    }

    fun files(source: TorrentSource, metadata: TorrentMetadata): List<TorrentStoredFile> =
        locate(source, metadata, metadata.selected(source.selection))

    fun allFiles(source: TorrentSource, metadata: TorrentMetadata): List<TorrentStoredFile> = locate(source, metadata, metadata.files)

    private fun locate(source: TorrentSource, metadata: TorrentMetadata, files: List<TorrentFile>): List<TorrentStoredFile> {
        val paths = TorrentPaths.relativePaths(metadata, source.rootName)
        return files.map {
            val path = paths.getValue(it.index)
            TorrentStoredFile(it.index, path, it.size, File(source.savePath, path))
        }
    }

    fun place(context: Context, item: DownloadItem, source: TorrentSource, metadata: TorrentMetadata): TorrentSource {
        val placement = DownloadPlacement.of(context, item)
        val directory = if (placement.viaTemp) tempDir(context, item.id) else placement.directoryForCategory(source.category)
        if (placement.viaTemp) directory.deleteRecursively()
        directory.mkdirs()
        val name = TorrentPaths.rootName(metadata)
        val existing = File(directory, name)
        val reuse = source.reuseExisting && if (metadata.multiFile) existing.isDirectory else existing.isFile
        return source.copy(
            rootName = if (reuse) name else reserve(context, directory, name, metadata.multiFile),
            savePath = directory.absolutePath,
            reuseExisting = reuse
        )
    }

    fun reserve(context: Context, directory: File, name: String, isFolder: Boolean): String =
        generateSequence(0) { it + 1 }
            .map { TorrentPaths.numbered(name, it, isFolder) }
            .first { claim(context, File(directory, it), isFolder) }

    private fun claim(context: Context, target: File, isFolder: Boolean): Boolean {
        val claimed = if (isFolder) target.mkdir() else target.createNewFile()
        if (!claimed && !target.exists()) throw TorrentException(context, R.string.torrent_error_storage)
        return claimed
    }

    fun requireWritable(context: Context, files: List<TorrentStoredFile>) {
        if (!canWrite(files)) throw TorrentException(context, R.string.torrent_error_existing_files)
    }

    fun canWrite(files: List<TorrentStoredFile>): Boolean = try {
        files.filter { it.file.exists() }.forEach { RandomAccessFile(it.file, "rw").close() }
        true
    } catch (_: IOException) {
        false
    }

    fun requireSpace(context: Context, source: TorrentSource, needed: Long) = requireSpace(context, File(source.savePath), needed)

    fun requireSpace(context: Context, directory: File, needed: Long) {
        val free = runCatching { StatFs(directory.path).availableBytes }.getOrNull() ?: return
        if (needed <= 0L || free >= needed + DownloadWorker.SPACE_MARGIN_BYTES) return
        throw TorrentException(
            context.getString(R.string.download_error_not_enough_space, formatFileSize(needed), formatFileSize(free))
        )
    }

    fun missingBytes(files: List<TorrentStoredFile>): Long = files.sumOf { (it.size - it.file.length()).coerceAtLeast(0L) }

    fun settle(context: Context, id: Int, source: TorrentSource, metadata: TorrentMetadata?) {
        when {
            metadata == null -> Unit
            source.reuseExisting -> files(source, metadata).forEach(::trim)
            source.selectedCount < source.fileCount -> deleteSkipped(context, id, source, metadata)
        }
        forgetProgress(context, id, source)
    }

    fun forgetProgress(context: Context, id: Int, source: TorrentSource) {
        partsFile(source).delete()
        TorrentStore.deleteResume(context, id)
    }

    fun hasAllFiles(source: TorrentSource, metadata: TorrentMetadata): Boolean =
        files(source, metadata).all { it.file.length() == it.size }

    private fun deleteSkipped(context: Context, id: Int, source: TorrentSource, metadata: TorrentMetadata) {
        val saved = TorrentStore.readResume(context, id)?.let { metadata.savedProgress(it) } ?: return
        val chosen = files(source, metadata).mapTo(HashSet()) { it.index }
        val skipped = allFiles(source, metadata).filter { it.index !in chosen && (saved[it.index] ?: 0L) < it.size }
        skipped.forEach { it.file.delete() }
        folders(skipped).forEach { File(source.savePath, it).delete() }
    }

    private fun trim(stored: TorrentStoredFile) {
        if (stored.file.length() > stored.size) RandomAccessFile(stored.file, "rw").use { it.setLength(stored.size) }
    }

    private fun partsFile(source: TorrentSource): File = File(source.savePath, ".${source.infoHash}.parts")

    fun remove(context: Context, item: DownloadItem, deleteFiles: Boolean) {
        val source = item.torrent ?: return
        if (deleteFiles) {
            val metadata = TorrentStore.readMetadata(context, source.infoHash)
            deleteLocal(source, metadata) { true }
            ignoreErrors { deleteDocuments(context, item, source, metadata) }
        } else {
            deleteUnfinished(context, item)
        }
        if (source.isPlaced) partsFile(source).delete()
        tempDir(context, item.id).deleteRecursively()
        TorrentStore.deleteResume(context, item.id)
    }

    fun deleteUnfinished(context: Context, item: DownloadItem) {
        val source = item.torrent ?: return
        if (item.status == DownloadStatus.COMPLETE || source.downloaded || source.reuseExisting) return
        val metadata = TorrentStore.readMetadata(context, source.infoHash)
        val saved = TorrentStore.readResume(context, item.id)?.let { metadata?.savedProgress(it) }.orEmpty()
        deleteLocal(source, metadata) { it.size == 0L || (saved[it.index] ?: 0L) < it.size }
    }

    private fun deleteLocal(source: TorrentSource, metadata: TorrentMetadata?, isDoomed: (TorrentStoredFile) -> Boolean) {
        val root = source.root ?: return
        if (metadata == null) {
            if (!source.multiFile) root.delete()
            return
        }
        val files = if (source.reuseExisting) files(source, metadata) else allFiles(source, metadata)
        files.filter(isDoomed).forEach { it.file.delete() }
        if (source.multiFile) folders(files).forEach { File(source.savePath, it).delete() }
    }

    private fun deleteDocuments(context: Context, item: DownloadItem, source: TorrentSource, metadata: TorrentMetadata?) {
        val root = Uri.parse(item.contentUri ?: source.moveTarget.ifEmpty { null } ?: return)
        if (!source.multiFile) {
            ignoreErrors { DocumentsContract.deleteDocument(context.contentResolver, root) }
            return
        }
        val folder = SafFolder(context, root)
        val files = files(source, metadata ?: return)
        files.forEach { folder.delete(insideRoot(it.path)) }
        folders(files).forEach { folder.deleteIfEmpty(insideRoot(it)) }
    }

    fun insideRoot(path: String): String = path.substringAfter('/', "")

    private fun folders(files: List<TorrentStoredFile>): List<String> =
        files.flatMapTo(HashSet()) { stored ->
            generateSequence(stored.path.substringBeforeLast('/', "")) { it.substringBeforeLast('/', "") }.takeWhile { it.isNotEmpty() }
        }.sortedByDescending { it.length }
}
