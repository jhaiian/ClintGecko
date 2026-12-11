package com.jhaiian.clint.browser.delegates

import android.widget.Toast
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.dialogs.RefreshLinkDialogRequest
import com.jhaiian.clint.browser.refreshlink.RefreshLinkSession
import com.jhaiian.clint.browser.refreshlink.RefreshLinkTarget

internal fun MainActivity.startRefreshLinkSession(target: RefreshLinkTarget) {
    if (refreshLinkSession != null) discardRefreshLinkTabs()
    refreshLinkSession = RefreshLinkSession(target, tabManager.activeIndex)
    openRefreshLinkTab(target.startUrl(getHomepageUrl(false)))
}

internal fun MainActivity.endRefreshLinkSession() {
    if (refreshLinkSession == null) return
    discardRefreshLinkTabs()
    refreshLinkSession = null
}

internal fun MainActivity.refreshLinkTargetFor(downloadUrl: String, pageUrl: String): RefreshLinkTarget? {
    if (tabManager.activeTab?.isRefreshLinkTab != true) return null
    return refreshLinkSession?.target?.takeIf { it.isRelated(downloadUrl, pageUrl) }
}

internal fun MainActivity.offerRefreshLinkUpdate(target: RefreshLinkTarget, onUpdate: () -> Unit, onAddNew: () -> Unit) {
    uiState.refreshLinkDialogRequest = RefreshLinkDialogRequest(
        existingFilename = target.filename,
        onUpdateExisting = {
            onUpdate()
            Toast.makeText(this, getString(R.string.refresh_link_updated_toast, target.filename), Toast.LENGTH_SHORT).show()
            refreshLinkSession = null
        },
        onAddNew = onAddNew
    )
}

private fun MainActivity.discardRefreshLinkTabs() {
    val previousIndex = refreshLinkSession?.previousTabIndex ?: -1
    discardTabs(tabManager.tabs.filter { it.isRefreshLinkTab })
    if (tabManager.tabs.isEmpty()) {
        openNewTab(isIncognito = false, url = getHomepageUrl(false))
        return
    }
    activateTab(if (previousIndex in tabManager.tabs.indices) previousIndex else tabManager.tabs.lastIndex)
}
