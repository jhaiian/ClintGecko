package com.jhaiian.clint.browser.webview

import android.app.Activity
import android.content.Context
import android.content.Intent

internal object WebShare {

    fun open(context: Context, title: String?, text: String?, url: String?): Boolean {
        val content = listOf(text, url).filterNot { it.isNullOrBlank() }.joinToString("\n").ifEmpty { title.orEmpty() }
        if (content.isBlank()) return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, content)
            if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(intent, null)
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(chooser) }.isSuccess
    }
}
