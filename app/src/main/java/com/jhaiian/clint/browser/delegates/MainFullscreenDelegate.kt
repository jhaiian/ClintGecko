package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.browser.webview.*
import com.jhaiian.clint.browser.MainActivity

import android.view.View
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jhaiian.clint.ui.SystemBars
import android.content.pm.ActivityInfo
import androidx.core.view.WindowCompat

internal fun MainActivity.onShowCustomView(view: View, callback: CustomViewCallback) {
    val current = fullscreenView
    if (current != null && current !== view) { callback.onCustomViewHidden(); return }
    fullscreenCallback = callback
    if (current === view) return
    fullscreenView = view
    uiState.isFullscreen = true
    updateMainContentInsets()
    val ctrl = WindowCompat.getInsetsController(window, window.decorView)
    ctrl.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
    ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    applyFullscreenOrientation(view, retry = true)
}

private fun MainActivity.applyFullscreenOrientation(view: View, retry: Boolean) {
    val webView = tabManager.activeTab?.webView ?: return
    webView.queryVideoSize { result ->
        if (fullscreenView !== view) return@queryVideoSize
        val parts = result?.trim('"')?.split(",")
        val vw = parts?.getOrNull(0)?.toIntOrNull() ?: 0
        val vh = parts?.getOrNull(1)?.toIntOrNull() ?: 0
        if ((vw <= 0 || vh <= 0) && retry) {
            view.postDelayed({ if (fullscreenView === view) applyFullscreenOrientation(view, retry = false) }, 400)
            return@queryVideoSize
        }
        requestedOrientation = when {
            vw > 0 && vh > 0 && vh > vw -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}

internal fun MainActivity.exitFullscreen() {
    fullscreenCallback?.onCustomViewHidden()
    fullscreenCallback = null
    fullscreenView = null
    uiState.isFullscreen = false
    onVideoTakeoverEnded()
    resetBars()
    val ctrl = WindowCompat.getInsetsController(window, window.decorView)
    ctrl.show(WindowInsetsCompat.Type.navigationBars())
    applySystemUiVisibility()
    window.decorView.post {
        requestedOrientation = shortcutOrientation()
        uiState.topBarFullHeightPx = 0
        uiState.bottomBarFullHeightPx = 0
    }
}

internal fun MainActivity.applySystemUiVisibility() {
    val systemBars = if (uiState.shortcutOverrides?.fullscreen == true) SystemBars(hideStatusBar = true, hideSystemNavigation = true) else SystemBars.read(this)
    uiState.hideStatusBar = systemBars.hideStatusBar
    uiState.hideSystemNavigation = systemBars.hideSystemNavigation
    systemBars.applyTo(window)
}
