package com.jhaiian.clint.browser.delegates

import android.net.Uri
import android.util.Base64
import android.widget.Toast
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.browser.webview.ClintPopupWindow
import com.jhaiian.clint.browser.webview.ClintSession
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadBlobStore
import com.jhaiian.clint.downloads.DownloadFilenameResolver
import com.jhaiian.clint.downloads.ResponseDownloads
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.extensions.ExtensionTabHost
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.tabs.BrowserTab
import com.jhaiian.clint.util.ignoreErrors
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequest

internal fun MainActivity.setupExtensions() {
    ClintExtensions.tabHostOwner = this
    ClintExtensions.tabHost = object : ExtensionTabHost {
        override fun openUrl(url: String) {
            ignoreErrors {
                openNewTab(false, url, openerTabId = tabManager.activeTab?.id, profileId = WebProfiles.DEFAULT_ID)
            }
        }

        override fun createTab(details: WebExtension.CreateTabDetails): GeckoResult<GeckoSession>? =
            if (isFinishing || isDestroyed) null else runCatching { createExtensionTab(details) }.getOrNull()

        override fun updateTab(session: GeckoSession, details: WebExtension.UpdateTabDetails) {
            val tab = tabForSession(session) ?: return
            details.muted?.let { muted ->
                if (tab.webView.audioState.muted != muted) tab.webView.setAudioMuted(muted)
            }
            details.pinned?.let { pinned ->
                if (tab.isPinned != pinned) setTabsPinned(listOf(tab.id), pinned)
            }
            if (details.active == true) focusTabById(tab.id)
        }

        override fun closeTab(session: GeckoSession): Boolean {
            val tab = tabForSession(session) ?: return false
            ClintGecko.main.post {
                if (tabManager.find(tab.id) != null) {
                    closeTabsWithUndo(listOf(tab.id), resources.getQuantityString(R.plurals.tab_menu_closed_tabs, 1, 1))
                }
            }
            return true
        }

        override fun download(request: WebExtension.DownloadRequest): Boolean {
            if (isFinishing || isDestroyed) return false
            val web = request.request
            val url = web.uri
            val name = request.filename?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { it.isNotBlank() }
            return when {
                url.startsWith("http://", true) || url.startsWith("https://", true) -> {
                    downloadExtensionUrl(web, name)
                    true
                }
                url.startsWith("data:", true) -> {
                    downloadExtensionData(url, name)
                    true
                }
                url.startsWith("blob:", true) -> {
                    downloadExtensionBlob(web, name)
                    true
                }
                else -> false
            }
        }
    }
}

internal fun MainActivity.teardownExtensions() {
    if (ClintExtensions.tabHostOwner === this) {
        ClintExtensions.tabHost = null
        ClintExtensions.tabHostOwner = null
    }
}

private fun MainActivity.tabForSession(session: GeckoSession): BrowserTab? =
    tabManager.tabs.firstOrNull { it.webView.session === session }

private fun MainActivity.createExtensionTab(details: WebExtension.CreateTabDetails): GeckoResult<GeckoSession> {
    val url = details.url?.takeIf { it.isNotBlank() } ?: "about:blank"
    val session = ClintSession(ClintWebView.sessionSettings(false, null))
    val result = GeckoResult<GeckoSession>()
    val popup = ClintPopupWindow(
        url = url,
        session = session,
        isLoaded = false,
        skipPrompt = true,
        titleProvider = { null },
        onAccept = { result.complete(session) },
        onDecline = { result.complete(null) }
    )
    val openerId = tabManager.activeTab?.id
    if (details.active != false) {
        openNewTab(false, url, openerTabId = openerId, profileId = WebProfiles.DEFAULT_ID, popupWindow = popup)
    } else {
        openAdoptedTabInBackground(url, popup, openerId)
    }
    if (details.pinned == true) {
        tabForSession(session)?.let { setTabsPinned(listOf(it.id), true) }
    }
    return result
}

private fun MainActivity.downloadExtensionUrl(web: WebRequest, name: String?) {
    val url = web.uri
    val userAgent = web.headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value
        ?: ClintGecko.defaultUserAgent()
    val referer = web.referrer.orEmpty()
    val filename = name ?: DownloadFilenameResolver.resolve(url, null, null)
    ClintGecko.cookiesAsync(url, null) { cookies ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) showDownloadDialog(url, filename, userAgent, referer, cookies)
        }
    }
}

private fun MainActivity.downloadExtensionData(url: String, name: String?) {
    val appContext = applicationContext
    ClintGecko.io.execute {
        val decoded = decodeDataUri(url)
        val blob = decoded?.let { DownloadBlobStore.fromBytes(appContext, it.first) }
        runOnUiThread {
            if (blob == null) {
                Toast.makeText(appContext, R.string.download_response_failed, Toast.LENGTH_SHORT).show()
                return@runOnUiThread
            }
            val mime = decoded.second ?: "application/octet-stream"
            val filename = name ?: DownloadFilenameResolver.resolve("", null, mime)
            if (isFinishing || isDestroyed) {
                ClintDownloadManager.enqueueBlob(appContext, blob, filename, mime)
            } else {
                showDownloadDialogForBlob(blob, filename, mime)
            }
        }
    }
}

private fun MainActivity.downloadExtensionBlob(web: WebRequest, name: String?) {
    val fail = { Toast.makeText(applicationContext, R.string.download_response_failed, Toast.LENGTH_SHORT).show() }
    val fetch = runCatching { GeckoWebExecutor(ClintGecko.runtime).fetch(web) }.getOrNull()
    if (fetch == null) {
        fail()
        return
    }
    fetch.accept(
        { response ->
            runOnUiThread {
                if (response == null || !ResponseDownloads.save(this, response, name)) fail()
            }
        },
        { runOnUiThread { fail() } }
    )
}

private fun decodeDataUri(uri: String): Pair<ByteArray, String?>? {
    val comma = uri.indexOf(',')
    if (comma < 5) return null
    val meta = uri.substring(5, comma)
    val payload = uri.substring(comma + 1)
    val base64 = meta.split(';').any { it.trim().equals("base64", true) }
    val mime = meta.substringBefore(';').trim().takeIf { it.contains('/') }
    val bytes = runCatching {
        if (base64) Base64.decode(Uri.decode(payload), Base64.DEFAULT) else Uri.decode(payload).toByteArray()
    }.getOrNull() ?: return null
    return bytes to mime
}
