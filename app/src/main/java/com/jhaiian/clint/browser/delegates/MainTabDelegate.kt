package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.bookmarks.BookmarkTabsRequest
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.browser.find.closeFindForTab
import com.jhaiian.clint.browser.MainActivity

import com.jhaiian.clint.tabs.BrowserTab
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.tabs.InactiveTabsPolicy
import com.jhaiian.clint.tabs.SavedTab
import com.jhaiian.clint.tabs.TabGroupPrefs
import com.jhaiian.clint.tabs.TabSessionManager
import com.jhaiian.clint.tabs.TabThumbnailCache
import com.jhaiian.clint.browser.webview.ClintAutofill
import com.jhaiian.clint.browser.webview.ClintWebChromeClient
import com.jhaiian.clint.browser.webview.ClintWebViewClient
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.webview.ClintPopupWindow
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.profiles.ActiveProfile
import java.util.UUID

internal const val PREF_REMEMBER_BROWSING_MODE = "remember_browsing_mode"
internal const val PREF_OPEN_TABS_NEXT_TO_CURRENT = "open_tabs_next_to_current"
internal const val PREF_BACK_RETURN_HOME = "back_return_home"
internal const val PREF_LAST_BROWSING_MODE_INCOGNITO = "last_browsing_mode_incognito"

internal fun MainActivity.recordBrowsingMode() {
    if (isWebApp) return
    val tab = tabManager.activeTab ?: return
    if (!tabManager.isRegularTab(tab) || tab.shortcutId != null) return
    prefs.edit().putBoolean(PREF_LAST_BROWSING_MODE_INCOGNITO, tab.isIncognito).apply()
}

internal fun MainActivity.shouldReopenInIncognito(): Boolean =
    prefs.getBoolean(PREF_REMEMBER_BROWSING_MODE, false) &&
        prefs.getBoolean(PREF_LAST_BROWSING_MODE_INCOGNITO, false) &&
        !ParentalControls.isProtected(this, ParentalControls.AREA_INCOGNITO)

internal fun MainActivity.closeAllIncognitoTabs() {
    if (tabManager.activeTab?.isIncognito == true) {
        val target = tabManager.tabs
            .filter { !it.isIncognito && tabManager.isRegularTab(it) }
            .maxByOrNull { it.lastActiveAt }
        if (target != null) activateTab(target.id)
    }
    tabManager.tabs.filter { it.isIncognito }.map { it.id }.forEach { onTabClosed(it) }
    if (tabManager.activeTab?.isIncognito != false) switchToTabMode(false)
    onTabGroupsChanged()
    recordBrowsingMode()
    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
        tabManager.activeTab?.webView?.onBackground()
    }
}

internal fun MainActivity.saveTabs() {
    tabManager.touchActive()
    if (isWebApp) {
        webAppShortcutId?.let { persistShortcutTabsSession(it, async = false) }
        return
    }
    val activeTab = tabManager.activeTab
    val restoreActiveId = if (activeTab != null && tabManager.isGhostTab(activeTab)) {
        activeTab.previousTabId
    } else {
        null
    }
    val savedTabs = tabManager.tabs
        .filter { !it.isIncognito && tabManager.isRegularTab(it) }
        .mapIndexedNotNull { index, tab ->
            val url = tab.restorableUrl ?: return@mapIndexedNotNull null
            SavedTab(
                position = index,
                url = url,
                title = tab.title,
                isActive = if (restoreActiveId != null) tab.id == restoreActiveId else tab == tabManager.activeTab,
                tabId = tab.id,
                shortcutId = tab.shortcutId,
                lastActiveAt = tab.lastActiveAt,
                profileId = tab.profileId,
                groupId = tab.groupId,
                isPinned = tab.isPinned
            )
        }
    val savedGroupIds = savedTabs.mapNotNull { it.groupId }.toSet()
    val savedGroups = tabManager.groups.filter { !it.isIncognito && it.id in savedGroupIds }
    TabSessionManager.saveAsync(this, savedTabs, savedGroups)
    persistAllShortcutTabGroups()
}

internal fun MainActivity.discardSavedTabs() {
    if (isWebApp) return
    TabSessionManager.awaitPendingWrites()
    TabSessionManager.clear(this)
    TabThumbnailCache.pruneDisk(this, emptySet())
}

internal fun MainActivity.discardSavedTabsAsync() {
    if (isWebApp) return
    TabSessionManager.clearAsync(this)
    TabThumbnailCache.pruneDisk(this, emptySet())
}

internal fun MainActivity.restoreTabs(): Boolean {
    TabSessionManager.awaitPendingWrites()
    migrateTabsFromPrefsIfNeeded()
    val savedTabs = TabSessionManager.load(this).filter { it.shortcutId == null }
    if (savedTabs.isEmpty()) return false
    val activeIndex = savedTabs.indexOfFirst { it.isActive }.coerceAtLeast(0)
    val groupsEnabled = TabGroupPrefs.isEnabled(prefs)
    val referencedGroupIds = savedTabs.mapNotNull { it.groupId }.toSet()
    if (groupsEnabled) {
        TabSessionManager.loadGroups(this)
            .filter { it.id in referencedGroupIds }
            .forEach { tabManager.restoreGroup(it) }
    }
    savedTabs.forEachIndexed { index, saved ->
        openNewTabSilent(saved.url, saved.tabId, saved.shortcutId, deferLoad = index != activeIndex, title = saved.title, profileId = saved.profileId, groupId = saved.groupId.takeIf { groupsEnabled }, isPinned = saved.isPinned)
    }
    tabManager.pruneEmptyGroups()
    val activeTabId = savedTabs[activeIndex].tabId
    tabManager.switchTo(tabManager.indexOf(activeTabId).coerceAtLeast(0))
    savedTabs.forEach { saved ->
        tabManager.find(saved.tabId)?.lastActiveAt = saved.lastActiveAt
    }
    attachActiveWebView()
    TabThumbnailCache.pruneDisk(this, savedTabs.map { it.tabId }.toSet())
    return true
}

internal fun MainActivity.closeInactiveTabs() {
    val setting = InactiveTabsPolicy.normalize(prefs.getString(InactiveTabsPolicy.PREF_DELETE_INACTIVE_TABS, null))
    if (setting == InactiveTabsPolicy.NEVER) return
    tabManager.touchActive()
    val activeId = tabManager.activeTab?.id ?: return
    val threshold = InactiveTabsPolicy.thresholdMillis(setting)
    val now = System.currentTimeMillis()
    val expired = tabManager.tabs.filter { tab ->
        tab.id != activeId &&
            tabManager.isRegularTab(tab) &&
            !tab.isPinned &&
            !tab.webView.isMediaPlaying &&
            now - tab.lastActiveAt >= threshold
    }
    if (expired.isEmpty()) return
    recordClosedTabs(expired, now)
    discardTabs(expired)
    val activeIndex = tabManager.indexOf(activeId)
    if (activeIndex != -1) tabManager.activeIndex = activeIndex
    updateTabCount()
    saveTabs()
}

internal fun MainActivity.captureActiveTabThumbnail() {
    if (uiState.isHomePage) return
    val tab = tabManager.activeTab ?: return
    TabThumbnailCache.capture(tab.id, tab.webView, tab.isIncognito)
}

private fun MainActivity.migrateTabsFromPrefsIfNeeded() {
    if (!TabSessionManager.isEmpty(this)) return
    val savedUrls = prefs.getString("saved_tab_urls", null)
        ?.split("\n")
        ?.filter { it.isNotEmpty() }
        ?: return
    if (savedUrls.isEmpty()) return
    val activeIdx = prefs.getInt("saved_tab_active", 0).coerceIn(0, savedUrls.lastIndex)
    val migratedTabs = savedUrls.mapIndexed { index, url ->
        SavedTab(
            position = index,
            url = url,
            title = "",
            isActive = index == activeIdx,
            tabId = UUID.randomUUID().toString()
        )
    }
    TabSessionManager.save(this, migratedTabs)
    prefs.edit()
        .remove("saved_tab_urls")
        .remove("saved_tab_active")
        .apply()
}

internal fun MainActivity.openNewTabSilent(
    url: String,
    id: String = UUID.randomUUID().toString(),
    shortcutId: String? = null,
    deferLoad: Boolean = false,
    title: String? = null,
    profileId: String = WebProfiles.DEFAULT_ID,
    groupId: String? = null,
    isPinned: Boolean = false,
    isIncognito: Boolean = false
) {
    val webView = createClintWebView(isIncognito, WebProfiles.resolve(this, profileId), deferLoad)
    val tab = BrowserTab(id = id, url = url, isIncognito = isIncognito, shortcutId = shortcutId, profileId = WebProfiles.profileOf(webView), groupId = groupId, isPinned = isPinned, webView = webView)
    if (!title.isNullOrBlank()) tab.title = title
    tabManager.add(tab)
    bindTab(tab)
    if (deferLoad) tab.pendingUrl = url else webView.loadUrl(url)
}

internal fun MainActivity.openNewTabInBackground(url: String, openerTabId: String? = null): BrowserTab {
    val sourceTab = tabManager.find(openerTabId) ?: tabManager.activeTab
    val isIncognito = sourceTab?.isIncognito == true
    val sourceProfile = sourceTab?.takeIf { !it.isIncognito }?.profileId ?: tabManager.activeProfileId
    val webView = createClintWebView(isIncognito, WebProfiles.resolve(this, sourceProfile))
    val tab = BrowserTab(url = url, isIncognito = isIncognito, openerTabId = openerTabId, profileId = WebProfiles.profileOf(webView), groupId = sourceTab?.groupId, webView = webView)
    tabManager.addInBackground(tab, placementAnchor(sourceTab?.id))
    bindTab(tab)
    webView.loadUrl(url)
    webView.onPause()
    trimBackgroundTabs()
    updateTabCount()
    return tab
}

internal fun MainActivity.openAdoptedTabInBackground(url: String, popupWindow: ClintPopupWindow, openerTabId: String? = null) {
    val session = popupWindow.session
    if (session == null) {
        popupWindow.decline()
        return
    }
    val opener = tabManager.find(openerTabId)
    val webView = createClintWebView(false, WebProfiles.DEFAULT_ID, adoptSession = session)
    val tab = BrowserTab(url = url, openerTabId = openerTabId, profileId = WebProfiles.profileOf(webView), groupId = opener?.takeIf { !it.isIncognito }?.groupId, webView = webView)
    tabManager.addInBackground(tab, placementAnchor(openerTabId))
    bindTab(tab)
    popupWindow.accept()
    webView.bindAdoptedSession(url, popupWindow.title, popupWindow.isLoaded)
    webView.onPause()
    trimBackgroundTabs()
    updateTabCount()
}

internal fun MainActivity.openBookmarkTabs(request: BookmarkTabsRequest.Tabs) {
    withIncognitoAccess(request.incognito) {
        captureActiveTabThumbnail()
        val profileId = if (request.incognito) WebProfiles.DEFAULT_ID else activeProfileId()
        val ids = request.bookmarks.map { bookmark ->
            UUID.randomUUID().toString().also { id ->
                openNewTabSilent(bookmark.url, id, deferLoad = true, title = bookmark.title, profileId = profileId, isIncognito = request.incognito)
            }
        }
        ids.firstOrNull()?.let { activateTab(it) }
        saveTabs()
    }
}

internal fun MainActivity.activeProfileId(): String = tabManager.activeProfileId

internal fun MainActivity.applyActiveProfile(profileId: String) {
    val resolved = WebProfiles.resolve(this, profileId)
    tabManager.activeProfileId = resolved
    ActiveProfile.set(this, resolved)
    ClintExtensions.applyProfile(resolved)
    uiState.profileRevision++
}

internal fun MainActivity.syncProfileToActiveTab(tab: BrowserTab) {
    if (tab.isIncognito || tabManager.effectiveShortcutId(tab) != null) return
    if (tab.profileId != tabManager.activeProfileId) applyActiveProfile(tab.profileId)
}

internal fun MainActivity.switchProfile(profileId: String) {
    val resolved = WebProfiles.resolve(this, profileId)
    val active = tabManager.activeTab
    if (active != null && !active.isIncognito && active.profileId == resolved) return
    captureActiveTabThumbnail()
    val index = tabManager.lastActiveTabIndexIn(resolved)
    if (!activateTab(index)) openNewTab(isIncognito = false, profileId = resolved)
    onTabGroupsChanged()
    if (uiState.tabStrip != null) refreshTabStrip()
    saveTabs()
}

internal fun MainActivity.openNewTab(isIncognito: Boolean, url: String = getHomepageUrl(isIncognito), openerTabId: String? = null, shortcutId: String? = null, previousTabId: String? = null, profileId: String? = null, groupId: String? = null, popupWindow: ClintPopupWindow? = null, openedExternally: Boolean = false, afterTabId: String? = openerTabId) {
    if (TorrentLinks.isMagnet(url)) {
        popupWindow?.decline()
        if (tabManager.activeTab == null) openNewTab(isIncognito)
        opensAsMagnet(url)
        return
    }
    withIncognitoAccess(isIncognito) {
        captureActiveTabThumbnail()
        val opener = tabManager.find(openerTabId)
        val resolvedGroupId = groupId ?: opener?.takeIf { it.isIncognito == isIncognito && shortcutId == null }?.groupId
        val requestedProfile = when {
            isIncognito -> WebProfiles.DEFAULT_ID
            profileId != null -> profileId
            else -> opener?.takeIf { !it.isIncognito }?.profileId ?: tabManager.activeProfileId
        }
        val resolvedProfile = WebProfiles.resolve(this, requestedProfile)
        val inShortcut = shortcutId != null || opener?.let { tabManager.effectiveShortcutId(it) } != null
        if (!isIncognito && !inShortcut && resolvedProfile != tabManager.activeProfileId) applyActiveProfile(resolvedProfile)
        val adoptSession = popupWindow?.session
        val webView = createClintWebView(isIncognito, resolvedProfile, adoptSession = adoptSession)
        val tab = BrowserTab(isIncognito = isIncognito, openerTabId = openerTabId, shortcutId = shortcutId, previousTabId = previousTabId, profileId = WebProfiles.profileOf(webView), groupId = resolvedGroupId, openedExternally = openedExternally, webView = webView)
        val index = tabManager.add(tab, placementAnchor(afterTabId))
        bindTab(tab, onCloseWindow = {
            if (adoptSession != null) {
                ClintGecko.main.post {
                    if (tabManager.activeTab?.id == tab.id) closePopupTabToOpener(tab)
                }
            }
        })
        activateTab(index)
        if (popupWindow != null && adoptSession != null) {
            tab.url = url
            uiState.isHomePage = false
            updateAddressBar(url)
            popupWindow.accept()
            webView.bindAdoptedSession(url, popupWindow.title, popupWindow.isLoaded)
        } else {
            popupWindow?.decline()
            loadUrl(url)
        }
    }
}

private fun MainActivity.placementAnchor(tabId: String?): String? =
    tabId.takeIf { prefs.getBoolean(PREF_OPEN_TABS_NEXT_TO_CURRENT, true) }

internal fun MainActivity.switchToTabMode(incognito: Boolean) {
    val index = tabManager.tabs.indexOfLast {
        it.isIncognito == incognito && tabManager.isRegularTab(it)
    }
    if (index == -1) {
        openNewTab(isIncognito = incognito)
        return
    }
    captureActiveTabThumbnail()
    activateTab(index)
}

internal fun MainActivity.attachActiveWebView() {
    val tab = tabManager.activeTab ?: return
    if (tab.isIncognito && isIncognitoLocked()) {
        switchToTabMode(false)
        return
    }
    closeFindForTab(tab.webView)
    val fullscreenWebView = fullscreenView as? ClintWebView
    if (fullscreenWebView != null && fullscreenWebView !== tab.webView) {
        fullscreenWebView.broadcastVideo("release")
        exitFullscreen()
    }
    tab.lastActiveAt = System.currentTimeMillis()
    syncShortcutOverrides()
    ClintAutofill.cancel(this)
    webContainer.removeAllViews()
    (tab.webView.parent as? ViewGroup)?.removeView(tab.webView)
    webContainer.addView(tab.webView, ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    ))
    desktopMode.cancelReload()
    syncDesktopModeForUrl(tab.pendingUrl ?: tab.webView.url ?: tab.url)
    tab.pendingUrl?.let { pending ->
        tab.pendingUrl = null
        tab.webView.loadUrl(pending)
    }
    updateIncognitoState(tab.isIncognito)
    uiState.activeTabId = tab.id
    ClintExtensions.setActiveSession(tab.webView.session)
    updateSwipeRefreshColors(tab.isIncognito)
    syncProfileToActiveTab(tab)
    updateTabCount()
    updateAddressBar(tab.webView.url ?: tab.url)
    uiState.activePage = tab.webView.pageState
    updateBookmarkIcon()
    resetBars()
    attachScrollListener(tab.webView)
    injectScrollTracker(tab.webView)
    syncTabPlayback()
    refreshVideoCandidates(tab.webView)
}

internal fun MainActivity.syncTabPlayback() {
    val activeId = tabManager.activeTab?.id
    tabManager.tabs.forEach { tab ->
        if (tab.id == activeId) {
            tab.webView.onResume()
        } else if (tab.pendingUrl == null) {
            tab.webView.onPause()
        }
    }
    trimBackgroundTabs()
}

internal fun MainActivity.focusTabById(tabId: String) {
    val index = tabManager.indexOf(tabId)
    if (index < 0 || index == tabManager.activeIndex) return
    onTabSelected(index)
}

internal fun MainActivity.toggleTabMute(tabId: String) {
    val tab = tabManager.find(tabId) ?: return
    tab.webView.setAudioMuted(!tab.webView.audioState.muted)
}

internal fun MainActivity.openRefreshLinkTab(url: String) {
    captureActiveTabThumbnail()
    val webView = createClintWebView(false)
    val tab = BrowserTab(url = url, isRefreshLinkTab = true, webView = webView)
    val index = tabManager.add(tab)
    bindTab(tab)
    activateTab(index)
    loadUrl(url)
}

private fun MainActivity.bindTab(tab: BrowserTab, onCloseWindow: () -> Unit = {}) {
    val isActive = { tabManager.activeTab?.id == tab.id }
    tab.webView.webViewClient = ClintWebViewClient(
        prefs = prefs,
        isActive = isActive,
        onPageStartedCallback = { url -> if (isActive()) onPageStarted(url) },
        onPageFinishedCallback = { url -> if (isActive()) onPageFinished(url) },
        onTabUrlUpdatedCallback = { wv, url -> onTabUrlUpdated(wv, url) },
        onWebsiteBlockedCallback = { blockedUrl -> onWebsiteBlocked(blockedUrl, tab.url, tab.id) },
        getTabId = { tab.id },
        isIncognito = { tab.isIncognito },
        onHttpAuthRequest = { request -> onHttpAuthRequest(request) },
        onHttpsOnlyBlocked = { request -> onHttpsOnlyBlockedRequest(request) },
        onLeaveLinkScope = { url -> isActive() && openOutsideLinkScope(url, tab.webView.profileId) },
        bypassWebsiteBlocker = { isActive() && shortcutBypassesWebsiteBlocker() },
        onMagnetLink = { link -> openMagnet(link) }
    )
    tab.webView.webChromeClient = ClintWebChromeClient(
        isActive = isActive,
        onTitleChanged = { title ->
            tab.title = title
            if (isActive()) updateTabCount() else if (uiState.tabStrip != null) refreshTabStrip()
        },
        onUrlChanged = { url -> if (isActive()) updateAddressBar(url) },
        onFullscreenShow = { view, cb -> onShowCustomView(view, cb) },
        onFullscreenHide = { onPageFullscreenHidden() },
        onFullscreenVideoChanged = { webView -> applyMetadataOrientation(webView) },
        onFileChooser = { callback, params -> onShowFileChooser(callback, params) },
        onWebPermissionRequest = { request -> onWebPermissionRequest(request, tab.isIncognito) },
        onGeolocationRequest = { origin, callback -> onWebGeolocationRequest(origin, tab.isIncognito, callback) },
        onNotificationRequest = { origin, callback -> onWebNotificationRequest(origin, tab.isIncognito, callback) },
        onJsDialog = { request -> onJsDialogRequest(request) },
        isFullscreenActive = { uiState.isFullscreen },
        onPopupWindowRequest = { popup -> showPopupAlertDialog(popup, tab.isIncognito, tab.id) },
        onCloseWindowRequest = onCloseWindow
    )
}

internal fun MainActivity.closePopupTabToOpener(tab: BrowserTab): Boolean {
    val openerId = tab.openerTabId ?: return false
    return closeTabAndSwitchTo(tab, openerId)
}

internal fun MainActivity.closeTabOnBack(tab: BrowserTab): Boolean =
    when (prefs.getString("back_close_tab", "opener") ?: "opener") {
        "never" -> false
        "any" -> closePopupTabToOpener(tab) || closeTabToLastUsed(tab)
        else -> closePopupTabToOpener(tab)
    }

internal fun MainActivity.returnHomeOnBack(tab: BrowserTab): Boolean {
    if (!prefs.getBoolean(PREF_BACK_RETURN_HOME, false)) return false
    if (tab.returnedHomeOnBack || tab.openedExternally || tab.isRefreshLinkTab || tabManager.effectiveShortcutId(tab) != null) return false
    val webView = tab.webView
    val current = webView.url
    if (current.isNullOrEmpty() || isClintHomeUrl(current)) return false
    val home = getHomepageUrl(tab.isIncognito)
    if (homepageKey(current) == homepageKey(home)) return false
    tab.url = home
    if (tabManager.activeTab?.id == tab.id) uiState.isHomePage = isClintHomeUrl(home)
    tab.returnedHomeOnBack = true
    webView.loadUrlReplacingHistory(home)
    return true
}

private fun homepageKey(url: String): String =
    url.substringBefore('#').substringAfter("://").removePrefix("www.").trimEnd('/').lowercase()

private fun MainActivity.closeTabToLastUsed(tab: BrowserTab): Boolean {
    if (tab.isPinned || tab.isRefreshLinkTab) return false
    val shortcutId = tabManager.effectiveShortcutId(tab)
    val target = tabManager.tabs
        .filter {
            it.id != tab.id && !it.isRefreshLinkTab &&
                it.isIncognito == tab.isIncognito &&
                (tab.isIncognito || it.profileId == tab.profileId) &&
                tabManager.effectiveShortcutId(it) == shortcutId
        }
        .maxByOrNull { it.lastActiveAt } ?: return false
    return closeTabAndSwitchTo(tab, target.id)
}

private fun MainActivity.closeTabAndSwitchTo(tab: BrowserTab, targetId: String): Boolean {
    if (tabManager.find(targetId) == null || tabManager.find(tab.id) == null) return false
    discardTab(tab)
    return activateTab(targetId)
}
