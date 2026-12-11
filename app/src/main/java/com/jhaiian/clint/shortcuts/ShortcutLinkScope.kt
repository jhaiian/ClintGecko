package com.jhaiian.clint.shortcuts

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class ShortcutLinkScope private constructor(private val site: String, private val pathPrefix: String?) {

    fun contains(url: String): Boolean {
        val target = url.toHttpUrlOrNull() ?: return true
        if (siteOf(target) != site) return false
        return pathPrefix == null || target.encodedPath.startsWith(pathPrefix)
    }

    companion object {
        fun of(shortcut: WebAppShortcut): ShortcutLinkScope? =
            if (shortcut.linkScope) forShortcut(shortcut) else null

        fun forShortcut(shortcut: WebAppShortcut): ShortcutLinkScope? {
            val start = shortcut.url.toHttpUrlOrNull() ?: return null
            val site = siteOf(start)
            val pathPrefix = shortcut.scopeUrl?.toHttpUrlOrNull()
                ?.takeIf { siteOf(it) == site && start.encodedPath.startsWith(it.encodedPath) }
                ?.encodedPath
                ?.takeIf { it != "/" }
            return ShortcutLinkScope(site, pathPrefix)
        }

        fun siteOf(url: String): String? = url.toHttpUrlOrNull()?.let { siteOf(it) }

        private fun siteOf(url: HttpUrl): String = url.topPrivateDomain() ?: url.host
    }
}
