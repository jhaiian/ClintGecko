package com.jhaiian.clint.browser.delegates

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.sheets.ContentPreviewRequest
import com.jhaiian.clint.browser.sheets.ImageLongPressRequest
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadBlobStore
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.DataUri
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.copyToClipboard

private const val DEFAULT_IMAGE_MIME = "image/jpeg"

private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "avif")

private val SHAREABLE_IMAGE_MIME_TYPES = mapOf(
    "jpg" to "image/jpeg",
    "jpeg" to "image/jpeg",
    "png" to "image/png",
    "gif" to "image/gif",
    "webp" to "image/webp",
    "bmp" to "image/bmp",
)

private val EMBEDDED_IMAGE_URL_PARAMS = listOf("u", "url", "src", "img", "imgurl")

private val imageClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

private class CachedImage(val uri: Uri, val mimeType: String)

internal fun isStandaloneImagePage(url: String): Boolean {
    val lower = url.lowercase().substringBefore("?").substringBefore("#")
    return IMAGE_EXTENSIONS.any { lower.endsWith(".$it") }
}

internal fun MainActivity.showImageLongPressSheet(imageUrl: String, pageTitle: String, isStandalone: Boolean, referer: String = "") {
    if (uiState.imageLongPressRequest != null) return
    uiState.imageLongPressRequest = ImageLongPressRequest(imageUrl, pageTitle, isStandalone, referer)
}

internal fun MainActivity.handleImagePreview(imageUrl: String) {
    if (uiState.contentPreviewRequest != null) return
    uiState.contentPreviewRequest = ContentPreviewRequest.forImage(imageUrl)
}

internal fun MainActivity.handleImageDownload(imageUrl: String, altText: String) {
    val quickImages = prefs[DownloadSettingsKeys.QUICK_DOWNLOAD_IMAGES]
    val filename = resolveImageFilename(imageUrl, altText)
    if (imageUrl.startsWith("data:")) {
        val dataUri = DataUri.parse(imageUrl) ?: return
        val mimeType = dataUri.mimeType ?: DEFAULT_IMAGE_MIME
        val appContext = applicationContext
        ClintGecko.io.execute {
            val blob = if (dataUri.isBase64) {
                DownloadBlobStore.fromBase64(appContext, dataUri.payload)
            } else {
                dataUri.bytes()?.let { DownloadBlobStore.fromBytes(appContext, it) }
            }
            runOnUiThread {
                when {
                    blob == null -> Toast.makeText(appContext, R.string.download_response_failed, Toast.LENGTH_SHORT).show()
                    isFinishing || isDestroyed -> ClintDownloadManager.enqueueBlob(appContext, blob, filename, mimeType)
                    else -> showDownloadDialogForBlob(blob, filename, mimeType, quickImages)
                }
            }
        }
        return
    }
    val activeView = tabManager.activeTab?.webView
    val userAgent = activeView?.settings?.userAgentString ?: buildUserAgent()
    val referer = activeView?.url ?: ""
    if (activeView == null) {
        showDownloadDialog(imageUrl, filename, userAgent, referer, "", quickImages)
    } else {
        WebProfiles.cookieForAsync(activeView, imageUrl) { cookies ->
            showDownloadDialog(imageUrl, filename, userAgent, referer, cookies, quickImages)
        }
    }
}

private fun imageExtensionFromUrl(url: String): String {
    val ext = url.substringBefore("?").substringAfterLast(".").lowercase().substringBefore("/")
    return if (ext in IMAGE_EXTENSIONS) ext else "jpg"
}

private fun imageFilenameFromUrl(url: String): String? {
    val path = url.substringBefore("?").substringAfterLast("/")
    return path.takeIf { it.substringAfterLast(".").lowercase() in IMAGE_EXTENSIONS }
}

private fun embeddedImageFilename(url: String): String? = try {
    val uri = Uri.parse(url)
    EMBEDDED_IMAGE_URL_PARAMS.firstNotNullOfOrNull { key ->
        uri.getQueryParameter(key)?.let { imageFilenameFromUrl(URLDecoder.decode(it, "UTF-8")) }
    }
} catch (_: Exception) {
    null
}

private fun sanitizeImageName(name: String) = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(100)

private fun resolveImageFilename(imageUrl: String, altText: String): String {
    if (imageUrl.startsWith("data:")) {
        val mimeType = DataUri.parse(imageUrl)?.mimeType ?: DEFAULT_IMAGE_MIME
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
        return if (altText.isNotEmpty()) "${sanitizeImageName(altText)}.$ext" else "image_${System.currentTimeMillis()}.$ext"
    }
    val urlFilename = imageFilenameFromUrl(imageUrl) ?: embeddedImageFilename(imageUrl)
    if (altText.isNotEmpty()) {
        val ext = urlFilename?.substringAfterLast(".") ?: imageExtensionFromUrl(imageUrl)
        return "${sanitizeImageName(altText)}.$ext"
    }
    return urlFilename ?: "image_${System.currentTimeMillis()}.${imageExtensionFromUrl(imageUrl)}"
}

private fun MainActivity.cacheImage(imageUrl: String, baseName: String): CachedImage? {
    val bytes: ByteArray
    val mimeType: String
    val ext: String
    if (imageUrl.startsWith("data:")) {
        val dataUri = DataUri.parse(imageUrl) ?: return null
        bytes = dataUri.bytes() ?: return null
        mimeType = dataUri.mimeType ?: DEFAULT_IMAGE_MIME
        ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
    } else {
        bytes = imageClient.newCall(Request.Builder().url(imageUrl).build()).execute().use { it.body.bytes() }
        ext = imageUrl.substringAfterLast(".").substringBefore("?").lowercase().takeIf { it in SHAREABLE_IMAGE_MIME_TYPES } ?: "jpg"
        mimeType = SHAREABLE_IMAGE_MIME_TYPES.getValue(ext)
    }
    val file = File(File(cacheDir, "image_cache").apply { mkdirs() }, "$baseName.$ext")
    file.writeBytes(bytes)
    return CachedImage(FileProvider.getUriForFile(this, "$packageName.fileprovider", file), mimeType)
}

private fun MainActivity.cacheImageAsync(imageUrl: String, baseName: String, onResult: (CachedImage?) -> Unit) {
    Thread {
        val image = try { cacheImage(imageUrl, baseName) } catch (_: Exception) { null }
        runOnUiThread { onResult(image) }
    }.start()
}

internal fun MainActivity.handleImageCopy(imageUrl: String) {
    cacheImageAsync(imageUrl, "copied_image") { image ->
        if (image == null) {
            Toast.makeText(this, getString(R.string.image_copy_failed), Toast.LENGTH_SHORT).show()
            return@cacheImageAsync
        }
        copyToClipboard(ClipData.newUri(contentResolver, getString(R.string.image_copy), image.uri), getString(R.string.image_copied))
    }
}

internal fun MainActivity.handleImageShare(imageUrl: String) {
    cacheImageAsync(imageUrl, "shared_image") { image ->
        val intent = Intent(Intent.ACTION_SEND).apply {
            if (image == null) {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, imageUrl)
            } else {
                type = image.mimeType
                putExtra(Intent.EXTRA_STREAM, image.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        startActivity(Intent.createChooser(intent, getString(R.string.image_share)))
    }
}
