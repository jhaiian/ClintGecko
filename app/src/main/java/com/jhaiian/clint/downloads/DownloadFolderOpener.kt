package com.jhaiian.clint.downloads

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File

internal object DownloadFolderOpener {

    fun open(context: Context, file: File?, contentUri: String?): String? = when {
        file != null -> openLocal(context, file)
        contentUri != null -> openDocument(context, Uri.parse(contentUri))
        else -> null
    }

    private fun launch(context: Context, intent: Intent): Boolean = runCatching {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.isSuccess

    private fun viewDownloads(context: Context): Boolean =
        launch(context, Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))

    private fun viewDirectory(context: Context, docUri: Uri): Boolean =
        launch(
            context,
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(docUri, "vnd.android.document/directory")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        )

    private fun openLocal(context: Context, file: File): String? {
        val parent = file.parentFile ?: return null
        val standardDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val isStandardDownloads = runCatching { parent.canonicalPath == standardDownloads.canonicalPath }.getOrDefault(false)
        if (isStandardDownloads && viewDownloads(context)) return null
        val externalRoot = Environment.getExternalStorageDirectory().absolutePath
        val relative = parent.absolutePath.removePrefix(externalRoot).trimStart('/')
        val docUri = Uri.parse("content://com.android.externalstorage.documents/document/primary:" + Uri.encode(relative, "/"))
        return if (viewDirectory(context, docUri) || viewDownloads(context)) null else parent.absolutePath
    }

    private fun openDocument(context: Context, treeUri: Uri): String? {
        val opened = runCatching {
            viewDirectory(context, DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri)))
        }.getOrDefault(false)
        return if (opened || viewDownloads(context)) null else treeUri.path ?: treeUri.toString()
    }
}
