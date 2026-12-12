package com.jhaiian.clint.browser.delegates

import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.grabber.GrabberActivity
import com.jhaiian.clint.grabber.GrabberLinkParser

internal fun MainActivity.openGrabber() {
    val tab = tabManager.activeTab ?: return
    val webView = tab.webView
    val pageUrl = webView.url.orEmpty()
    val title = tab.title.orEmpty()
    val isIncognito = tab.isIncognito
    val userAgent = buildUserAgent()
    val cookieStoreId = webView.cookieStoreId
    webView.queryGrabberLinks { raw ->
        GrabberActivity.launch(
            context = this,
            url = pageUrl,
            title = title,
            isIncognito = isIncognito,
            userAgent = userAgent,
            cookieStoreId = cookieStoreId,
            snapshot = GrabberLinkParser.parseSnapshot(raw)
        )
    }
}
