package com.jhaiian.clint.downloads

import android.content.Context
import android.widget.Toast
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.delegates.showDownloadDialogForBlob
import com.jhaiian.clint.browser.webview.ClintGecko
import org.mozilla.geckoview.WebResponse
import java.io.InputStream

object ResponseDownloads {

    fun isInline(uri: String): Boolean =
        uri.startsWith("data:", true) || uri.startsWith("blob:", true)

    fun save(context: Context, response: WebResponse, preferredName: String? = null): Boolean {
        val body = response.body ?: return false
        fun header(name: String): String? = response.headers.entries.firstOrNull { it.key.equals(name, true) }?.value
        val mime = header("Content-Type")?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() }
            ?: response.uri.takeIf { it.startsWith("data:", true) }
                ?.substringAfter(':')?.substringBefore(',')?.substringBefore(';')?.trim()?.takeIf { it.contains('/') }
        val source = if (isInline(response.uri)) "" else response.uri
        val filename = preferredName ?: DownloadFilenameResolver.resolve(source, header("Content-Disposition"), mime)
        saveStream(context, body, filename, mime)
        return true
    }

    fun saveStream(context: Context, stream: InputStream, filename: String, mime: String?) {
        val appContext = context.applicationContext
        ClintGecko.io.execute {
            val blob = runCatching { stream.use { DownloadBlobStore.fromStream(appContext, it) } }.getOrNull()
            ClintGecko.main.post {
                if (blob == null) {
                    Toast.makeText(appContext, R.string.download_response_failed, Toast.LENGTH_SHORT).show()
                } else if (context is MainActivity && !context.isFinishing && !context.isDestroyed) {
                    context.showDownloadDialogForBlob(blob, filename, mime ?: "application/octet-stream")
                } else {
                    ClintDownloadManager.enqueueBlob(context, blob, filename, mime ?: "application/octet-stream")
                }
            }
        }
    }
}
