package com.jhaiian.clint.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast

fun Context.copyToClipboard(label: String, text: CharSequence, confirmation: String) =
    copyToClipboard(ClipData.newPlainText(label, text), confirmation)

fun Context.copyToClipboard(clip: ClipData, confirmation: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(this, confirmation, Toast.LENGTH_SHORT).show()
    }
}
