package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadWorker
import com.jhaiian.clint.util.ignoreErrors
import java.util.Locale

internal class SafFolder(private val context: Context, root: Uri) {

    private val resolver = context.contentResolver
    private val folders = hashMapOf("" to root)
    private val listings = HashMap<Uri, Map<String, Uri>>()

    fun find(path: String): Uri? = existingFolder(parentOf(path))?.let { children(it)[key(nameOf(path))] }

    fun createFile(path: String): Uri = create(folder(parentOf(path)), "application/octet-stream", nameOf(path))

    fun createFolder(path: String): Uri =
        create(folder(parentOf(path)), Document.MIME_TYPE_DIR, nameOf(path)).also { folders[path] = it }

    fun delete(path: String) {
        find(path)?.let { delete(it) }
    }

    fun deleteIfEmpty(path: String) {
        val folder = existingFolder(path) ?: return
        listings.remove(folder)
        if (children(folder).isEmpty()) delete(folder)
    }

    private fun delete(document: Uri) = ignoreErrors { DocumentsContract.deleteDocument(resolver, document) }

    private fun folder(path: String): Uri = existingFolder(path) ?: createFolder(path)

    private fun existingFolder(path: String): Uri? {
        folders[path]?.let { return it }
        val parent = existingFolder(parentOf(path)) ?: return null
        return children(parent)[key(nameOf(path))]?.also { folders[path] = it }
    }

    private fun create(parent: Uri, mimeType: String, name: String): Uri {
        listings.remove(parent)
        return DocumentsContract.createDocument(resolver, parent, mimeType, name)
            ?: throw DownloadWorker.SafAccessException(context.getString(R.string.download_error_saf_create_failed))
    }

    private fun children(folder: Uri): Map<String, Uri> = listings.getOrPut(folder) {
        val found = HashMap<String, Uri>()
        val listing = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getDocumentId(folder))
        resolver.query(listing, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                found[key(cursor.getString(1))] = DocumentsContract.buildDocumentUriUsingTree(folder, cursor.getString(0))
            }
        }
        found
    }

    private fun parentOf(path: String): String = path.substringBeforeLast('/', "")

    private fun nameOf(path: String): String = path.substringAfterLast('/')

    private fun key(name: String): String = name.lowercase(Locale.ROOT)
}
