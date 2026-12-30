package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.browser.MainActivity
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.webkit.ValueCallback
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.webview.FileChooserParams

internal fun MainActivity.onShowFileChooser(
    callback: ValueCallback<Array<Uri>>,
    params: FileChooserParams
): Boolean {
    filePathCallback?.onReceiveValue(null)
    filePathCallback = null

    if (isSystemPermissionGranted(Manifest.permission.CAMERA)) return launchFileChooser(callback, params)
    val rationale = PermissionRationale(
        R.string.camera_permission_title,
        R.string.camera_permission_message,
        R.string.action_not_now,
        cancelable = false
    )
    ensureSystemPermission(arrayOf(Manifest.permission.CAMERA), rationale) {
        if (!launchFileChooser(callback, params)) callback.onReceiveValue(null)
    }
    return true
}

internal fun MainActivity.launchFileChooser(
    callback: ValueCallback<Array<Uri>>,
    params: FileChooserParams
): Boolean {
    filePathCallback = callback

    val extraIntents = mutableListOf<Intent>()

    val canUseCamera = isSystemPermissionGranted(Manifest.permission.CAMERA)

    if (params.accepts("image") && canUseCamera) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.TITLE, "clint_capture_${System.currentTimeMillis()}")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                cameraImageUri = uri
                extraIntents.add(Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    putExtra(MediaStore.EXTRA_OUTPUT, uri)
                })
            }
        } catch (_: Exception) {}
    }

    if (params.accepts("audio")) {
        try { extraIntents.add(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)) } catch (_: Exception) {}
    }
    if (params.accepts("video") && canUseCamera) extraIntents.add(Intent(MediaStore.ACTION_VIDEO_CAPTURE))

    val chooser = Intent.createChooser(params.contentIntent(), null).apply {
        if (extraIntents.isNotEmpty()) putExtra(Intent.EXTRA_INITIAL_INTENTS, extraIntents.toTypedArray())
    }

    try {
        fileChooserLauncher.launch(chooser)
    } catch (_: ActivityNotFoundException) {
        filePathCallback = null
        cameraImageUri = null
        return false
    }
    return true
}
