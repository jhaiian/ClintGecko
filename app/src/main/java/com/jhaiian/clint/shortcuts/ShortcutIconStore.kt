package com.jhaiian.clint.shortcuts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.jhaiian.clint.util.ignoreErrors
import java.io.File

object ShortcutIconStore {

    fun save(context: Context, shortcutId: String, bitmap: Bitmap): String {
        val file = fileFor(context, shortcutId)
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    fun load(path: String?): Bitmap? {
        if (path.isNullOrEmpty()) return null
        return runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
    }

    fun decodePicked(context: Context, uri: Uri): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= PICKED_SIZE && bounds.outHeight / (sample * 2) >= PICKED_SIZE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return@runCatching null
        val side = minOf(decoded.width, decoded.height)
        val cropped = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
        Bitmap.createScaledBitmap(cropped, PICKED_SIZE, PICKED_SIZE, true)
    }.getOrNull()

    fun delete(context: Context, shortcutId: String) {
        ignoreErrors { fileFor(context, shortcutId).delete() }
    }

    fun directory(context: Context): File =
        File(context.applicationContext.filesDir, "shortcut_icons")

    fun fileFor(context: Context, shortcutId: String): File =
        File(directory(context), "$shortcutId.png")

    private const val PICKED_SIZE = 192
}
