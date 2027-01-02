package com.jhaiian.clint.browser

import androidx.lifecycle.Lifecycle
import com.jhaiian.clint.browser.delegates.applyDataSaverSettings
import com.jhaiian.clint.browser.delegates.buildRequestConfig
import com.jhaiian.clint.browser.delegates.focusTabById
import com.jhaiian.clint.browser.delegates.openNewTab
import com.jhaiian.clint.browser.delegates.onTranslationOffered
import com.jhaiian.clint.browser.delegates.onVideoPlaybackChanged
import com.jhaiian.clint.browser.delegates.pauseVideoTakeover
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.browser.webview.ClintPopupWindow
import com.jhaiian.clint.browser.webview.ClintSession
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.media.MediaPlaybackController
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.settings.datasaver.DataSaverMode
import com.jhaiian.clint.tabs.BrowserTab
import com.jhaiian.clint.translation.ClintTranslations
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import java.util.concurrent.CopyOnWriteArrayList

internal object BrowserHosts {

    private val hosts = CopyOnWriteArrayList<MainActivity>()

    fun register(host: MainActivity) {
        hosts.remove(host)
        hosts.add(host)
        if (hosts.size == 1) attachHooks()
    }

    fun bringToFront(host: MainActivity) {
        if (hosts.remove(host)) hosts.add(host)
    }

    fun unregister(host: MainActivity) {
        if (hosts.remove(host) && hosts.isEmpty()) detachHooks()
    }

    fun usesProfile(profileId: String): Boolean =
        hosts.any { host -> host.tabManager.tabs.any { !it.isIncognito && it.profileId == profileId } }

    fun openWindow(url: String, profileId: String): GeckoResult<GeckoSession> {
        val host = hosts.lastOrNull { !it.isWebApp } ?: return GeckoResult.fromValue(null)
        val result = GeckoResult<GeckoSession>()
        val session = ClintSession(ClintWebView.sessionSettings(false, profileId.takeIf { it != WebProfiles.DEFAULT_ID }))
        val window = ClintPopupWindow(
            url = url,
            session = session,
            isLoaded = false,
            skipPrompt = true,
            titleProvider = { null },
            onAccept = { result.complete(session) },
            onDecline = { result.complete(null) }
        )
        host.openNewTab(isIncognito = false, url = url, profileId = profileId, popupWindow = window)
        return result
    }

    fun focus(view: ClintWebView) {
        tabOf(view)?.let { (host, tab) -> host.focusTabById(tab.id) }
    }

    private fun tabOf(view: ClintWebView): Pair<MainActivity, BrowserTab>? {
        hosts.forEach { host ->
            host.tabManager.tabs.firstOrNull { it.webView === view }?.let { return host to it }
        }
        return null
    }

    private fun attachHooks() {
        MediaPlaybackController.contentIntentResolver = { view -> tabOf(view)?.let { (host, tab) -> host.tabIntent(tab.id) } }
        MediaPlaybackController.onPlaybackChanged = { hosts.forEach { it.onVideoPlaybackChanged() } }
        MediaPlaybackController.pauseHandler = { view -> tabOf(view)?.first?.pauseVideoTakeover(view) == true }
        DataSaverMode.onActiveChanged = { hosts.forEach { it.applyDataSaverSettings() } }
        ClintGecko.configProvider = { hosts.last().buildRequestConfig() }
        ClintDownloadManager.incognitoSource = {
            hosts.any { it.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && it.tabManager.activeTab?.isIncognito == true }
        }
        ClintTranslations.offerHandler = { view ->
            tabOf(view)?.first?.let { host -> host.runOnUiThread { host.onTranslationOffered(view) } }
        }
    }

    private fun detachHooks() {
        MediaPlaybackController.contentIntentResolver = null
        MediaPlaybackController.onPlaybackChanged = null
        MediaPlaybackController.pauseHandler = null
        DataSaverMode.onActiveChanged = null
        ClintGecko.configProvider = null
        ClintDownloadManager.incognitoSource = null
        ClintTranslations.offerHandler = null
    }
}
