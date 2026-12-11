package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.browser.MainActivity

import com.jhaiian.clint.browser.ShortcutSplash
import com.jhaiian.clint.customtab.CustomTabActivity
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.shortcuts.ShortcutCreator
import com.jhaiian.clint.shortcuts.ShortcutDraft
import com.jhaiian.clint.shortcuts.ShortcutLinkScope
import com.jhaiian.clint.shortcuts.ShortcutSavedTab
import com.jhaiian.clint.shortcuts.ShortcutStore
import com.jhaiian.clint.shortcuts.ShortcutTabSessionManager
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.util.ignoreErrors

internal fun MainActivity.syncFramelessShortcuts() {
    if (isWebApp) return
    releaseSeparateAppTabs()
    val ids = ShortcutStore.framelessIds(this)
    if (ids == tabManager.framelessShortcutIds) return
    tabManager.framelessShortcutIds = ids
    val active = tabManager.activeTab
    if (active != null && tabManager.isGhostTab(active) && !uiState.isShortcutFrameless) {
        val previous = tabManager.find(active.previousTabId)?.takeIf { !tabManager.isGhostTab(it) }
        val target = previous?.let { tabManager.indexOf(it.id) } ?: tabManager.tabs.indexOfFirst { !tabManager.isGhostTab(it) }
        if (!activateTab(target)) openNewTab(isIncognito = false, url = getHomepageUrl(false))
    }
    updateTabCount()
}

private fun MainActivity.releaseSeparateAppTabs() {
    val appIds = ShortcutStore.separateAppIds(this)
    if (appIds.isEmpty()) return
    val released = tabManager.tabs.filter { tabManager.effectiveShortcutId(it) in appIds }
    if (released.isEmpty()) return
    val activeReleased = tabManager.activeTab in released
    discardTabs(released)
    if (!activeReleased) return
    applyShortcutFrameless(null)
    if (!activateTab(tabManager.tabs.indexOfLast { !tabManager.isGhostTab(it) })) {
        openNewTab(isIncognito = false, url = getHomepageUrl(false))
    }
}

internal fun MainActivity.applyShortcutFrameless(shortcutId: String?) {
    val shortcut = shortcutId?.let { ShortcutStore.get(this, it) }?.takeIf { it.frameless }
    uiState.framelessLinkScope = shortcut?.let { ShortcutLinkScope.of(it) }
    if (uiState.framelessThemeColor != shortcut?.themeColor) {
        uiState.framelessThemeColor = shortcut?.themeColor
        refreshWindowChrome()
    }
    val enabled = shortcut != null
    if (uiState.isShortcutFrameless == enabled) return
    uiState.isShortcutFrameless = enabled
    remeasureBars()
}

internal fun MainActivity.openOutsideLinkScope(url: String, profileId: String?): Boolean {
    val scope = uiState.framelessLinkScope ?: return false
    if (scope.contains(url)) return false
    ignoreErrors { startActivity(CustomTabActivity.intent(this, url, profileId)) }
    return true
}

internal fun MainActivity.createHomeScreenShortcut(draft: ShortcutDraft) {
    ShortcutCreator.create(this, draft) ?: return
    syncFramelessShortcuts()
}

private enum class ShortcutTabsShown { RESUMED, RESTORED, OPENED }

internal fun MainActivity.openOrResumeShortcutTab(shortcutId: String, fallbackUrl: String?, targetUrl: String? = null, launched: Boolean = true) {
    val record = ShortcutStore.get(this, shortcutId)
    applyShortcutOverrides(record)
    val target = targetUrl ?: record?.url?.takeIf { launched && record.overrides.openAtStart }
    val shown = showShortcutTabs(shortcutId, fallbackUrl, record, target)
    applyShortcutUserAgent(shortcutId, record?.overrides?.userAgent)
    if (shown != ShortcutTabsShown.OPENED && target != null) {
        tabManager.activeTab?.webView?.takeIf { it.url != target }?.loadUrl(target)
    }
    if (launched && record != null && record.overrides.splash && shown != ShortcutTabsShown.RESUMED) {
        uiState.shortcutSplash = ShortcutSplash(record)
    }
}

private fun MainActivity.showShortcutTabs(shortcutId: String, fallbackUrl: String?, record: WebAppShortcut?, initialUrl: String?): ShortcutTabsShown {
    val shortcutProfile = WebProfiles.resolve(this, record?.profileId)
    val staleTabIds = tabManager.tabs
        .filter { tabManager.effectiveShortcutId(it) == shortcutId && !it.isIncognito && it.profileId != shortcutProfile }
        .map { it.id }
    if (staleTabIds.isNotEmpty()) {
        persistShortcutTabsSession(shortcutId, async = false)
        releaseShortcutGroupTabs(staleTabIds)
    }
    val urlChanged = ShortcutStore.consumeUrlChanged(shortcutId)
    val groupInMemory = tabManager.tabs.any { tabManager.effectiveShortcutId(it) == shortcutId }
    if (groupInMemory) {
        val persistedActiveId = ShortcutTabSessionManager.load(this, shortcutId).firstOrNull { it.isActive }?.tabId
        val persisted = tabManager.find(persistedActiveId)?.takeIf { tabManager.effectiveShortcutId(it) == shortcutId }
        val targetIndex = persisted?.let { tabManager.indexOf(it.id) }
            ?: tabManager.tabs.indexOfFirst { tabManager.effectiveShortcutId(it) == shortcutId }
        val alreadyShown = targetIndex == tabManager.activeIndex && tabManager.activeTab?.webView?.parent === webContainer
        if (!alreadyShown) activateTab(targetIndex)
        if (urlChanged) {
            ShortcutStore.get(this, shortcutId)?.url?.let { newUrl -> tabManager.activeTab?.webView?.loadUrl(newUrl) }
        }
        return ShortcutTabsShown.RESUMED
    }
    val persistedTabs = ShortcutTabSessionManager.load(this, shortcutId)
    if (persistedTabs.isNotEmpty()) {
        val activeId = persistedTabs.firstOrNull { it.isActive }?.tabId ?: persistedTabs.first().tabId
        persistedTabs.forEach { saved ->
            openNewTabSilent(saved.url, saved.tabId, shortcutId, deferLoad = saved.tabId != activeId, title = saved.title, profileId = shortcutProfile)
        }
        if (!activateTab(activeId)) activateTab(tabManager.tabs.lastIndex)
        return ShortcutTabsShown.RESTORED
    }
    val url = initialUrl ?: record?.url ?: fallbackUrl ?: getHomepageUrl(false)
    val previousTabId = tabManager.activeTab?.id
    openNewTab(isIncognito = false, url = url, shortcutId = shortcutId, previousTabId = previousTabId, profileId = shortcutProfile)
    val name = record?.name
    if (!name.isNullOrEmpty()) tabManager.activeTab?.title = name
    tabManager.activeTab?.let { ShortcutStore.updateTabId(this, shortcutId, it.id) }
    return ShortcutTabsShown.OPENED
}

internal fun MainActivity.applyShortcutUserAgent(shortcutId: String, userAgent: String?) {
    tabManager.tabs
        .filter { tabManager.effectiveShortcutId(it) == shortcutId }
        .forEach { tab ->
            if (tab.webView.settings.customUserAgent != userAgent) {
                tab.webView.settings.customUserAgent = userAgent
                if (tab === tabManager.activeTab) tab.webView.reload()
            }
        }
}

internal fun MainActivity.exitShortcutFramelessToNormal() {
    val activeTab = tabManager.activeTab ?: return
    val activeShortcutId = tabManager.effectiveShortcutId(activeTab) ?: return
    persistShortcutTabsSession(activeShortcutId)
    captureActiveTabThumbnail()
    val previous = tabManager.find(activeTab.previousTabId)?.takeIf { !tabManager.isGhostTab(it) }
    val targetIndex = previous?.let { tabManager.indexOf(it.id) } ?: tabManager.tabs.indexOfLast { !tabManager.isGhostTab(it) }
    if (!activateTab(targetIndex)) openNewTab(isIncognito = false, url = getHomepageUrl(false))
}

internal fun MainActivity.persistShortcutTabsSession(shortcutId: String, async: Boolean = true) {
    val record = ShortcutStore.get(this, shortcutId) ?: return
    if (record.opensAsApp != isWebApp) return
    val groupTabs = tabManager.tabs.filter { !it.isIncognito && tabManager.effectiveShortcutId(it) == shortcutId }
    if (groupTabs.isEmpty()) return
    val previousActiveId = ShortcutTabSessionManager.load(this, shortcutId).firstOrNull { it.isActive }?.tabId
    val currentActiveId = tabManager.activeTab?.id
    val activeId = when {
        groupTabs.any { it.id == currentActiveId } -> currentActiveId
        groupTabs.any { it.id == previousActiveId } -> previousActiveId
        else -> groupTabs.first().id
    }
    val saved = groupTabs.mapIndexedNotNull { index, tab ->
        val url = tab.restorableUrl ?: return@mapIndexedNotNull null
        ShortcutSavedTab(position = index, url = url, title = tab.title, isActive = tab.id == activeId, tabId = tab.id)
    }
    if (saved.isEmpty()) return
    if (async) ShortcutTabSessionManager.saveAsync(this, shortcutId, saved)
    else ShortcutTabSessionManager.save(this, shortcutId, saved)
}

internal fun MainActivity.persistAllShortcutTabGroups() {
    val shortcutIds = tabManager.tabs.mapNotNull { tabManager.effectiveShortcutId(it) }.distinct()
    shortcutIds.forEach { persistShortcutTabsSession(it) }
}
