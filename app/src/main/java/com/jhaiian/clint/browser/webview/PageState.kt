package com.jhaiian.clint.browser.webview

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.shortcuts.WebAppManifest

@Stable
class PageState {
    var progress by mutableIntStateOf(0)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set
    var manifest by mutableStateOf<WebAppManifest?>(null)
        private set

    internal fun onStarted() {
        progress = 0
        isLoading = true
        manifest = null
    }

    internal fun onProgress(value: Int) {
        progress = value
        isLoading = value < 100
    }

    internal fun onFinished() {
        progress = 100
        isLoading = false
    }

    internal fun onStopped() {
        isLoading = false
    }

    internal fun onManifest(value: WebAppManifest?) {
        manifest = value
    }

    internal fun onCanGoBack(value: Boolean) {
        canGoBack = value
    }

    internal fun onCanGoForward(value: Boolean) {
        canGoForward = value
    }

    companion object {
        val NONE = PageState()
    }
}
