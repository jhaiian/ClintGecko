package com.jhaiian.clint.extensions

import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

interface ExtensionTabHost {
    fun openUrl(url: String)
    fun createTab(details: WebExtension.CreateTabDetails): GeckoResult<GeckoSession>?
    fun updateTab(session: GeckoSession, details: WebExtension.UpdateTabDetails)
    fun closeTab(session: GeckoSession): Boolean
    fun download(request: WebExtension.DownloadRequest): Boolean
}
