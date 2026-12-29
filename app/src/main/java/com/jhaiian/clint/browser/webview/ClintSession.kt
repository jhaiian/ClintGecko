package com.jhaiian.clint.browser.webview

import org.mozilla.geckoview.GeckoDisplay
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings

class ClintSession(settings: GeckoSessionSettings) : GeckoSession(settings) {

    var pageDisplay: GeckoDisplay? = null
        private set

    override fun acquireDisplay(): GeckoDisplay = super.acquireDisplay().also { pageDisplay = it }

    override fun releaseDisplay(display: GeckoDisplay) {
        pageDisplay = null
        super.releaseDisplay(display)
    }
}
