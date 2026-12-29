package com.jhaiian.clint.browser.delegates

import com.jhaiian.clint.parental.ParentalGateRequest
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.BrowserHosts
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.mediacapture.MediaCaptureStore
import com.jhaiian.clint.profiles.ProfileRepository
import com.jhaiian.clint.profiles.ProfileWiper
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.tabs.BrowserTab
import com.jhaiian.clint.tabs.TabThumbnailCache
import com.jhaiian.clint.ui.FaviconCache

internal fun MainActivity.isIncognitoLocked(): Boolean =
    !uiState.isIncognito && ParentalControls.isProtected(this, ParentalControls.AREA_INCOGNITO)

internal fun MainActivity.withIncognitoAccess(incognito: Boolean, action: () -> Unit) {
    if (!incognito || !isIncognitoLocked()) {
        action()
        return
    }
    if (tabManager.activeTab?.webView?.parent !== webContainer) switchToTabMode(false)
    uiState.parentalGate = ParentalGateRequest(
        title = getString(R.string.parental_incognito_title),
        message = getString(R.string.parental_incognito_message),
        positiveLabel = getString(R.string.restore_action_continue),
        onConfirm = {
            updateIncognitoState(true)
            action()
        }
    )
}

internal fun MainActivity.activateTab(index: Int): Boolean {
    val tab = tabManager.tabs.getOrNull(index) ?: return false
    withIncognitoAccess(tab.isIncognito) {
        tabManager.switchTo(tabManager.indexOf(tab.id))
        attachActiveWebView()
    }
    return true
}

internal fun MainActivity.activateTab(tabId: String): Boolean = activateTab(tabManager.indexOf(tabId))

internal fun MainActivity.discardTab(tab: BrowserTab) = discardTabs(listOf(tab))

internal fun MainActivity.discardTabs(tabs: List<BrowserTab>) {
    val releasedProfiles = LinkedHashSet<String>()
    tabs.forEach { tab ->
        val index = tabManager.indexOf(tab.id)
        if (index == -1) return@forEach
        uiState.megaOffers.remove(tab.id)
        MediaCaptureStore.removeTab(tab.id)
        TabThumbnailCache.evict(this, tab.id)
        if (!tab.isIncognito) {
            FaviconCache.evict(this, tab.url)
            releasedProfiles.add(tab.profileId)
        }
        tabManager.closeTab(index)
    }
    releasedProfiles.forEach { wipeTemporaryIfUnused(it) }
}

private fun MainActivity.wipeTemporaryIfUnused(profileId: String) {
    if (profileId == WebProfiles.DEFAULT_ID) return
    if (BrowserHosts.usesProfile(profileId)) return
    if (ProfileRepository.get(this, profileId)?.temporary != true) return
    ProfileWiper.eraseData(this, profileId, keepDownloads = false)
}
