package com.jhaiian.clint.shortcuts

import android.net.Uri
import android.util.Patterns

object ShortcutShare {
    const val TEXT = "{text}"
    const val TITLE = "{title}"
    const val URL = "{url}"

    fun findUrl(text: String): String? {
        val matcher = Patterns.WEB_URL.matcher(text)
        while (matcher.find()) {
            val match = matcher.group()
            if (match.startsWith("http://", ignoreCase = true) || match.startsWith("https://", ignoreCase = true)) return match
        }
        return null
    }

    fun isValidTemplate(template: String): Boolean {
        val trimmed = template.trim()
        if (trimmed.isEmpty()) return true
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) return false
        return listOf(TEXT, TITLE, URL).any { it in trimmed }
    }

    fun fill(template: String, subject: String?, text: String): String {
        val link = findUrl(text)?.takeIf { URL in template }
        val body = link?.let { text.replace(it, "").trim() } ?: text
        return template
            .replace(TEXT, Uri.encode(body))
            .replace(TITLE, Uri.encode(subject.orEmpty()))
            .replace(URL, Uri.encode(link.orEmpty()))
    }
}
