package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.browser.webview.*
import com.jhaiian.clint.browser.MainActivity

import android.view.View
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jhaiian.clint.ui.SystemBars
import android.content.pm.ActivityInfo
import androidx.core.view.WindowCompat
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.OrientationController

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
    ClintGecko.runtime.orientationController.delegate = pageOrientationDelegate()
    (view as? ClintWebView)?.let { applyMetadataOrientation(it) }
    queryFullscreenOrientation(view, attempt = 0)
}

private fun MainActivity.queryFullscreenOrientation(view: View, attempt: Int) {
    val webView = tabManager.activeTab?.webView ?: return
    webView.queryVideoSize { result ->
        if (fullscreenView !== view || requestedOrientation != shortcutOrientation()) return@queryVideoSize
        val parts = result?.trim('"')?.split(",")
        val width = parts?.getOrNull(0)?.toIntOrNull() ?: 0
        val height = parts?.getOrNull(1)?.toIntOrNull() ?: 0
        if (width > 0 && height > 0) {
            applyVideoOrientation(width, height)
        } else if (attempt < ORIENTATION_QUERY_RETRIES) {
            view.postDelayed({ if (fullscreenView === view) queryFullscreenOrientation(view, attempt + 1) }, 400)
        }
    }
}

internal fun MainActivity.applyMetadataOrientation(webView: ClintWebView) {
    val video = webView.fullscreenVideo ?: return
    if (fullscreenView === webView) applyVideoOrientation(video.width.toInt(), video.height.toInt())
}

internal fun MainActivity.applyVideoOrientation(width: Int, height: Int) {
    if (width <= 0 || height <= 0 || uiState.video.inPip || requestedOrientation != shortcutOrientation()) return
    requestedOrientation = if (height > width) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
}

private const val ORIENTATION_QUERY_RETRIES = 4

private fun MainActivity.pageOrientationDelegate() = object : OrientationController.OrientationDelegate {
    override fun onOrientationLock(aOrientation: Int): GeckoResult<AllowOrDeny> {
        requestedOrientation = aOrientation
        return GeckoResult.allow()
    }

    override fun onOrientationUnlock() {
        requestedOrientation = shortcutOrientation()
    }
}

internal fun MainActivity.exitFullscreen() {
    ClintGecko.runtime.orientationController.delegate = null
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
