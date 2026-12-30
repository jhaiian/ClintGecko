package com.jhaiian.clint.browser.webview

import android.net.Uri
import android.app.Activity
import android.content.Intent
import android.webkit.MimeTypeMap

fun interface CustomViewCallback {
    fun onCustomViewHidden()
}

fun interface GeolocationCallback {
    fun invoke(origin: String, allow: Boolean, retain: Boolean)
}

class FileChooserParams(
    val acceptTypes: Array<String>?,
    val mode: Int,
    val isCaptureEnabled: Boolean
) {
    private val mimeTypes by lazy { pickerMimeTypes(acceptTypes) }

    fun accepts(family: String): Boolean = mimeTypes.any { it == "*/*" || it.startsWith("$family/") }

    fun contentIntent(): Intent = Intent(Intent.ACTION_GET_CONTENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = mimeTypes.singleOrNull()
            ?: mimeTypes.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" }
            ?: "*/*"
        if (mimeTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
        if (mode == MODE_OPEN_MULTIPLE) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
    }

    companion object {
        const val MODE_OPEN = 0
        const val MODE_OPEN_MULTIPLE = 1

        fun parseResult(resultCode: Int, data: Intent?): Array<Uri>? {
            if (resultCode != Activity.RESULT_OK || data == null) return null
            val clip = data.clipData
            if (clip != null && clip.itemCount > 0) {
                return Array(clip.itemCount) { clip.getItemAt(it).uri }
            }
            val single = data.data ?: return null
            return arrayOf(single)
        }

        fun pickerMimeTypes(acceptTypes: Array<String>?): Array<String> {
            val types = acceptTypes.orEmpty().mapNotNull { token ->
                val value = token.trim().lowercase()
                when {
                    value.isEmpty() -> null
                    value.startsWith(".") -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(value.removePrefix(".")) ?: "*/*"
                    value.contains('/') -> value
                    else -> "*/*"
                }
            }.distinct()
            return if (types.isEmpty() || "*/*" in types) arrayOf("*/*") else types.toTypedArray()
        }
    }
}

class ClintPermissionRequest(
    val origin: Uri,
    val resources: Array<String>,
    private val onGrant: (Array<String>) -> Unit,
    private val onDeny: () -> Unit
) {
    private var done = false

    fun grant(granted: Array<String>) {
        if (done) return
        done = true
        onGrant(granted)
    }

    fun deny() {
        if (done) return
        done = true
        onDeny()
    }

    companion object {
        const val RESOURCE_VIDEO_CAPTURE = "android.webkit.resource.VIDEO_CAPTURE"
        const val RESOURCE_AUDIO_CAPTURE = "android.webkit.resource.AUDIO_CAPTURE"
    }
}

class ContextMenuInfo(
    val type: Int,
    val linkUrl: String?,
    val srcUrl: String?,
    val title: String?,
    val altText: String?
) {
    companion object {
        const val TYPE_NONE = 0
        const val TYPE_IMAGE = 1
        const val TYPE_VIDEO = 2
        const val TYPE_AUDIO = 3
    }
}
