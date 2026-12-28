package com.jhaiian.clint.browser.delegates

import android.webkit.JavascriptInterface
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.dialogs.ColorPickerRequest

class ColorPickerBridge(private val activity: MainActivity, private val webView: ClintWebView) {

    @JavascriptInterface
    fun onColorOpen(id: String, value: String) {
        activity.runOnUiThread {
            activity.showColorPicker(webView, ColorPickerRequest(value) { picked ->
                if (picked != null) webView.applyPickedValue("__clintApplyColor", id, picked)
            })
        }
    }
}

internal fun MainActivity.showColorPicker(webView: ClintWebView, request: ColorPickerRequest) {
    if (tabManager.activeTab?.webView !== webView) {
        request.finish(null)
        return
    }
    uiState.colorPickerRequest?.finish(null)
    uiState.colorPickerRequest = request
}
