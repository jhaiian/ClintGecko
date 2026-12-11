package com.jhaiian.clint.browser.delegates

import android.content.pm.ActivityInfo
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.ShortcutRuntime
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.privacy.PrivacyGuard
import com.jhaiian.clint.shortcuts.ShortcutLinkScope
import com.jhaiian.clint.shortcuts.ShortcutOrientation
import com.jhaiian.clint.shortcuts.ShortcutStore
import com.jhaiian.clint.shortcuts.WebAppShortcut

internal fun MainActivity.applyShortcutOverrides(shortcut: WebAppShortcut?) {
    val previous = uiState.shortcutOverrides
    uiState.activeShortcut = shortcut
    val overrides = shortcut?.overrides
    if (previous?.orientation != overrides?.orientation && fullscreenView == null) requestedOrientation = shortcutOrientation()
    window.decorView.keepScreenOn = overrides?.keepScreenOn == true
    PrivacyGuard.setScreenGuardOverride(this, overrides?.blockScreenshots == true)
    if (previous?.fullscreen != overrides?.fullscreen) applySystemUiVisibility()
    desktopMode.forced = overrides?.desktopMode
    activateShortcutRuntime()
    requireShortcutUnlock()
}

internal fun MainActivity.syncShortcutOverrides() {
    val shortcutId = tabManager.activeTab?.let { tabManager.effectiveShortcutId(it) }
    applyShortcutOverrides(shortcutId?.let { ShortcutStore.get(this, it) })
}

internal fun MainActivity.refreshActiveShortcut() {
    if (uiState.isShortcutFrameless) uiState.activeShortcut?.let { applyShortcutFrameless(it.id) }
    val forced = desktopMode.forced
    syncShortcutOverrides()
    if (desktopMode.forced != forced) reloadForShortcutDesktopMode()
    uiState.activeShortcut?.let { applyShortcutUserAgent(it.id, it.overrides.userAgent) }
}

internal fun MainActivity.activateShortcutRuntime() {
    val shortcut = uiState.activeShortcut
    ShortcutRuntime.activate(this, shortcut?.overrides, shortcut?.let { ShortcutLinkScope.siteOf(it.url) })
}

internal fun MainActivity.requireShortcutUnlock() {
    val shortcut = uiState.activeShortcut?.takeIf { it.overrides.appLock } ?: return
    PrivacyGuard.requireShortcutUnlock(this, shortcut.name)
}

internal fun MainActivity.shortcutOrientation(): Int = when (uiState.shortcutOverrides?.orientation) {
    ShortcutOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
    ShortcutOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    ShortcutOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

internal fun MainActivity.shortcutBypassesWebsiteBlocker(): Boolean =
    uiState.shortcutOverrides?.websiteBlockerOff == true && !ParentalControls.isProtected(this, ParentalControls.AREA_BLOCKER)

private fun MainActivity.reloadForShortcutDesktopMode() {
    val webView = tabManager.activeTab?.webView ?: return
    val url = webView.url ?: return
    if (!syncDesktopModeForUrl(url)) return
    ClintGecko.syncThen {
        if (tabManager.activeTab?.webView === webView) webView.reload()
    }
}
