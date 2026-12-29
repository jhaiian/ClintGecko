package com.jhaiian.clint.tabs

import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.profiles.WebProfiles
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    var title: String = "New Tab",
    var url: String = "",
    val isIncognito: Boolean = false,
    val isRefreshLinkTab: Boolean = false,
    val openerTabId: String? = null,
    val shortcutId: String? = null,
    val previousTabId: String? = null,
    var pendingUrl: String? = null,
    val profileId: String = WebProfiles.DEFAULT_ID,
    var groupId: String? = null,
    var isPinned: Boolean = false,
    val openedExternally: Boolean = false,
    val webView: ClintWebView
) {
    var lastActiveAt: Long = System.currentTimeMillis()
    var returnedHomeOnBack: Boolean = false
    var placedAfterTabId: String? = null

    val restorableUrl: String?
        get() = sequenceOf(pendingUrl, webView.url, url).firstOrNull { !it.isNullOrEmpty() && it != "about:blank" }

    init {
        WebProfiles.registerTab(id, profileId)
    }
}
