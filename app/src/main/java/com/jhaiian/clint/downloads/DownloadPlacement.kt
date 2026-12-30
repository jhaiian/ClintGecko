package com.jhaiian.clint.downloads

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import com.jhaiian.clint.downloads.mega.MegaPaths
import java.io.File

internal class DownloadPlacement private constructor(
    val viaTemp: Boolean,
    private val baseDir: File,
    private val item: DownloadItem
) {

    fun directoryFor(filename: String): File =
        if (viaTemp) baseDir
        else MegaPaths.localDir(DownloadCategories.resolveDir(item.categorizeEnabled, baseDir, filename), item)

    fun directoryForCategory(category: String): File =
        if (viaTemp || !item.categorizeEnabled || category.isEmpty()) baseDir else File(baseDir, category)

    fun previewName(filename: String): String {
        val dir = directoryFor(filename)
        dir.mkdirs()
        return DownloadFileHelper.previewUniqueName(dir, filename)
    }

    fun reserve(filename: String, partial: Boolean = true): File = reserveIn(directoryFor(filename), filename, partial)

    fun reserveIn(dir: File, filename: String, partial: Boolean = true): File {
        dir.mkdirs()
        return if (viaTemp || !partial) DownloadFileHelper.uniqueFile(dir, filename)
        else DownloadFileHelper.uniquePartFile(dir, filename)
    }

    fun holds(context: Context, filename: String): Boolean =
        if (viaTemp) existingDocument(context, filename) != null
        else File(directoryFor(filename), filename).exists()

    fun deleteExisting(context: Context, filename: String) {
        if (viaTemp) existingDocument(context, filename)?.delete()
        else File(directoryFor(filename), filename).delete()
    }

    private fun existingDocument(context: Context, filename: String): DocumentFile? {
        val treeUri = DownloadFileHelper.getSafTreeUri(context, item) ?: return null
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        return DownloadCategories.findExistingSafDir(item.categorizeEnabled, root, filename).findFile(filename)
    }

    companion object {
        fun of(context: Context, item: DownloadItem): DownloadPlacement {
            val direct = DownloadFileHelper.resolveDirectCustomDir(context, item)
            val viaTemp = DownloadFileHelper.isSafCustomMode(context, item) &&
                (direct == null || DownloadFileHelper.isInTempDir(context, item.file))
            val base = when {
                viaTemp -> DownloadFileHelper.tempDownloadDir(context)
                direct != null -> direct
                else -> DownloadFileHelper.resolveDownloadDir()
            }
            return DownloadPlacement(viaTemp, base, item)
        }
    }
}
