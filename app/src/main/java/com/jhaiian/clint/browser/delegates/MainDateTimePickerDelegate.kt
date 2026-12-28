package com.jhaiian.clint.browser.delegates

import android.webkit.JavascriptInterface
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.dialogs.DateTimePickerRequest
import com.jhaiian.clint.browser.dialogs.DateTimePickerType
import org.json.JSONObject

class DateTimePickerBridge(private val activity: MainActivity, private val webView: ClintWebView) {

    @JavascriptInterface
    fun onDateTimeOpen(id: String, type: String, value: String) {
        activity.runOnUiThread {
            val pickerType = DateTimePickerType.fromInputType(type) ?: return@runOnUiThread
            activity.showDateTimePicker(webView, DateTimePickerRequest(pickerType, value) { picked ->
                if (picked != null) webView.applyPickedValue("__clintApplyDateTime", id, picked)
            })
        }
    }
}

internal fun MainActivity.showDateTimePicker(webView: ClintWebView, request: DateTimePickerRequest) {
    if (tabManager.activeTab?.webView !== webView) {
        request.finish(null)
        return
    }
    uiState.dateTimePickerRequest?.finish(null)
    uiState.dateTimePickerRequest = request
}

internal fun ClintWebView.applyPickedValue(function: String, id: String, value: String) {
    val safeId = id.replace("'", "")
    evaluateJavascript("window.$function && window.$function('$safeId', ${JSONObject.quote(value)})", null)
}
