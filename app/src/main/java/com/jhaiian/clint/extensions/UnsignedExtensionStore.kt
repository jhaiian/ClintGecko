package com.jhaiian.clint.extensions

import android.content.Context
import android.net.Uri
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.util.ignoreErrors
import java.io.File
import java.util.zip.ZipFile
import okhttp3.Request
import org.json.JSONObject

internal object UnsignedExtensionStore {

    private const val PREFS = "clint_unsigned_extensions"
    private const val MAX_BYTES = 256L * 1024L * 1024L

    private fun dir(context: Context): File =
        File(context.filesDir, "unsigned-extensions").apply { mkdirs() }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun stage(context: Context, uri: String): File? {
        val target = File(dir(context), "${java.util.UUID.randomUUID()}.xpi")
        val parsed = Uri.parse(uri)
        val copied = runCatching {
            when (parsed.scheme?.lowercase()) {
                "file" -> File(parsed.path ?: return null).inputStream().use { input ->
                    target.outputStream().use { out -> input.copyTo(out) }
                }
                "content" -> context.contentResolver.openInputStream(parsed)!!.use { input ->
                    target.outputStream().use { out -> input.copyTo(out) }
                }
                "http", "https" -> {
                    val request = Request.Builder().url(uri).build()
                    ClintDownloadManager.httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@runCatching false
                        val body = response.body
                        val length = body.contentLength()
                        if (length > MAX_BYTES) return@runCatching false
                        body.byteStream().use { input ->
                            target.outputStream().use { out ->
                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                var total = 0L
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    if (total > MAX_BYTES) return@runCatching false
                                    out.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                }
                else -> return@runCatching false
            }
            true
        }.getOrDefault(false)
        val valid = copied && runCatching {
            ZipFile(target).use { it.getEntry("manifest.json") != null }
        }.getOrDefault(false)
        if (!valid) {
            target.delete()
            return null
        }
        return target
    }

    fun installedId(res: JSONObject?): String? =
        res?.takeIf { !it.has("error") }?.optString("id")?.takeIf { it.isNotBlank() }

    fun remember(context: Context, id: String, file: File) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        prefs.all.forEach { (key, value) ->
            if (key == id || value == file.name) {
                if (value != file.name) File(dir(context), value.toString()).delete()
                editor.remove(key)
            }
        }
        editor.putString(id, file.name).apply()
    }

    fun forget(context: Context, id: String) {
        val prefs = prefs(context)
        val name = prefs.getString(id, null) ?: return
        ignoreErrors { File(dir(context), name).delete() }
        prefs.edit().remove(id).apply()
    }

    fun restorable(context: Context): List<Pair<String, File>> {
        val dir = dir(context)
        val prefs = prefs(context)
        val entries = prefs.all.mapNotNull { (id, value) -> (value as? String)?.let { id to it } }
        val known = entries.map { it.second }.toSet()
        dir.listFiles().orEmpty().filter { it.isFile && it.name !in known }.forEach { it.delete() }
        return entries.mapNotNull { (id, name) ->
            val file = File(dir, name)
            if (file.isFile) {
                id to file
            } else {
                prefs.edit().remove(id).apply()
                null
            }
        }
    }
}
