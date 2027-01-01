package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadFileHelper
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale

internal class TorrentEntry(val path: String, val size: Long, val uri: Uri)

internal class TorrentFiles private constructor(
    val name: String,
    val isFolder: Boolean,
    val entries: List<TorrentEntry>,
    localRoot: File?
) {
    val totalBytes: Long = entries.sumOf { it.size }

    val root: File? = localRoot?.takeIf { root -> entries.all { isReadable(locate(root, it), it.size) } }

    fun locate(root: File, entry: TorrentEntry): File = if (isFolder) File(root, entry.path) else root

    fun open(context: Context, entry: TorrentEntry): InputStream =
        if (root != null) locate(root, entry).inputStream()
        else context.contentResolver.openInputStream(entry.uri) ?: throw IOException("Cannot open ${entry.uri}")

    private fun isReadable(file: File, size: Long): Boolean =
        file.isFile && file.length() == size && runCatching { file.inputStream().close() }.isSuccess

    companion object {
        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
        private const val DOWNLOADS_AUTHORITY = "com.android.providers.downloads.documents"
        private const val RAW_PATH_PREFIX = "raw:"
        private const val HIDDEN_PREFIX = "."

        suspend fun ofFiles(context: Context, uris: List<Uri>): TorrentFiles {
            val taken = HashSet<String>()
            val entries = uris.distinct().map { uri ->
                currentCoroutineContext().ensureActive()
                val (name, size) = describe(context, uri)
                TorrentEntry(freeName(name, taken, isFolder = false), sizeOf(context, uri, size), uri)
            }
            requireContent(context, entries)
            val first = entries.first()
            return if (entries.size == 1) TorrentFiles(first.path, isFolder = false, entries, localFile(first.uri))
            else TorrentFiles(first.path.substringBeforeLast('.'), isFolder = true, entries, localRoot = null)
        }

        suspend fun ofFolder(context: Context, tree: Uri): TorrentFiles {
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
            val entries = ArrayList<TorrentEntry>()
            val waiting = ArrayDeque(listOf("" to rootId))
            while (waiting.isNotEmpty()) {
                currentCoroutineContext().ensureActive()
                val (folder, id) = waiting.removeFirst()
                listFolder(context, tree, folder, id, onFolder = { path, childId -> waiting.add(path to childId) }, onFile = { entries.add(it) })
            }
            requireContent(context, entries)
            val (name, _) = describe(context, root)
            return TorrentFiles(TorrentPaths.torrentName(name), isFolder = true, entries.sortedBy { it.path }, localFile(root))
        }

        private fun listFolder(
            context: Context,
            tree: Uri,
            folder: String,
            folderId: String,
            onFolder: (path: String, id: String) -> Unit,
            onFile: (TorrentEntry) -> Unit
        ) {
            val taken = HashSet<String>()
            val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
            val listing = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
            val cursor = context.contentResolver.query(listing, columns, null, null, null) ?: throw IOException("Cannot list $listing")
            cursor.use {
                while (it.moveToNext()) {
                    val id = it.getString(0)
                    val name = it.getString(1) ?: continue
                    if (name.startsWith(HIDDEN_PREFIX)) continue
                    val isFolder = it.getString(2) == Document.MIME_TYPE_DIR
                    val path = folder + freeName(name, taken, isFolder)
                    if (isFolder) {
                        onFolder("$path/", id)
                        continue
                    }
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    onFile(TorrentEntry(path, sizeOf(context, uri, it.getLong(3)), uri))
                }
            }
        }

        private fun describe(context: Context, uri: Uri): Pair<String, Long> {
            val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            val cursor = context.contentResolver.query(uri, columns, null, null, null) ?: throw IOException("Cannot read $uri")
            return cursor.use {
                if (!it.moveToFirst()) throw IOException("Cannot read $uri")
                it.getString(0).orEmpty() to it.getLong(1)
            }
        }

        private fun sizeOf(context: Context, uri: Uri, listedSize: Long): Long {
            if (listedSize > 0L) return listedSize
            val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
            if (size < 0L) throw IOException("Unknown size of $uri")
            return size
        }

        private fun freeName(name: String, taken: MutableSet<String>, isFolder: Boolean): String {
            val cleaned = TorrentPaths.torrentName(name)
            return generateSequence(0) { it + 1 }
                .map { TorrentPaths.numbered(cleaned, it, isFolder) }
                .first { taken.add(it.lowercase(Locale.ROOT)) }
        }

        private fun requireContent(context: Context, entries: List<TorrentEntry>) {
            if (entries.sumOf { it.size } == 0L) throw TorrentException(context, R.string.torrent_create_error_empty)
        }

        private fun localFile(document: Uri): File? {
            val path = document.lastPathSegment ?: return null
            return when (document.authority) {
                EXTERNAL_STORAGE_AUTHORITY -> DownloadFileHelper.safTreeUriToFile(document)
                DOWNLOADS_AUTHORITY -> path.takeIf { it.startsWith(RAW_PATH_PREFIX) }?.let { File(it.removePrefix(RAW_PATH_PREFIX)) }
                else -> null
            }
        }
    }
}
