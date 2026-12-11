package com.jhaiian.clint.browser.webview

class ClintWebSettings(private val view: ClintWebView) {

    var javaScriptEnabled: Boolean = true
        set(value) {
            field = value
            view.session.settings.allowJavascript = value
        }

    var mediaPlaybackRequiresUserGesture: Boolean = false

    var domStorageEnabled: Boolean = true
    var cacheMode: Int = 0
    var loadsImagesAutomatically: Boolean = true
    var allowFileAccess: Boolean = false
    var allowContentAccess: Boolean = false

    var userAgentString: String = ClintGecko.defaultUserAgent()
        set(value) {
            field = value
            applyUserAgent()
        }

    var customUserAgent: String? = null
        set(value) {
            field = value
            applyUserAgent()
        }

    private fun applyUserAgent() {
        val agent = customUserAgent ?: userAgentString
        view.applyUserAgentOverride(if (agent.isEmpty() || agent == ClintGecko.nativeUserAgent()) null else agent)
    }

    var desktopMode: Boolean = false
        set(value) {
            field = value
            view.applyDesktopMode(value)
            userAgentString = ClintGecko.userAgent(value)
        }
}
