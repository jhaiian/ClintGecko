package com.jhaiian.clint.browser.delegates

import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.webview.loadJsAsset
import com.jhaiian.clint.devtools.DevToolsDom
import com.jhaiian.clint.devtools.DevToolsEval
import com.jhaiian.clint.devtools.DevToolsPick
import com.jhaiian.clint.devtools.DevToolsPrefs
import com.jhaiian.clint.devtools.DevToolsRequest
import com.jhaiian.clint.devtools.DevToolsSession
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

private const val EVAL_TIMEOUT_MS = 1500L

internal fun MainActivity.syncDevToolsScript() {
    ClintGecko.setScript("devtools_console", if (prefs[DevToolsPrefs.ENABLED]) loadJsAsset("devtools_console.js") else null)
}

internal fun MainActivity.openDevTools(initialPick: List<Int>? = null) {
    val webView = tabManager.activeTab?.webView ?: return
    webView.evaluateJavascript(loadJsAsset("devtools_console.js"), null)
    uiState.devToolsRequest = DevToolsRequest(
        session = webView.devTools,
        preserveLog = prefs[DevToolsPrefs.PRESERVE_LOG],
        onPreserveLogChange = { prefs[DevToolsPrefs.PRESERVE_LOG] = it },
        onRun = { expression -> runDevToolsExpression(webView, webView.devTools, expression) },
        onLoadSource = { callback -> webView.querySource(callback) },
        onStorage = { payload, callback -> webView.queryDevTools("storage", payload, callback) },
        onDom = { payload, callback -> webView.queryDevTools("dom", payload, callback) },
        initialPick = initialPick,
        onPick = { startElementPick(webView) }
    )
}

private fun MainActivity.startElementPick(webView: ClintWebView) {
    val session = webView.devTools
    val stop = { webView.queryDevTools("dom", DevToolsDom.request("pickStop", emptyList())) {} }
    uiState.devToolsRequest = null
    uiState.devToolsPick = DevToolsPick(onCancel = {
        session.onPicked = null
        uiState.devToolsPick = null
        stop()
        openDevTools()
    })
    session.onPicked = { path ->
        session.onPicked = null
        uiState.devToolsPick = null
        openDevTools(path)
    }
    webView.queryDevTools("dom", DevToolsDom.request("pickStart", emptyList())) {}
}

private fun MainActivity.runDevToolsExpression(webView: ClintWebView, session: DevToolsSession, expression: String) {
    val id = session.beginEval(expression)
    val blockedMessage = getString(R.string.devtools_eval_blocked)
    webView.evaluateJavascript(DevToolsEval.script(id, expression), null)
    ClintGecko.main.postDelayed({ session.expireEval(id, blockedMessage) }, EVAL_TIMEOUT_MS)
}
