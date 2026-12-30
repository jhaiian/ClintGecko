package com.jhaiian.clint.browser.menu

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.jhaiian.clint.R
import com.jhaiian.clint.bookmarks.BookmarkManager
import com.jhaiian.clint.bookmarks.BookmarksActivity
import com.jhaiian.clint.blocker.WebsiteBlocker
import com.jhaiian.clint.blocker.WebsiteBlockerActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.delegates.toggleDesktopMode
import com.jhaiian.clint.browser.toolbar.ToolbarPrefs
import com.jhaiian.clint.browser.delegates.navGoBack
import com.jhaiian.clint.browser.delegates.navGoForward
import com.jhaiian.clint.browser.delegates.navGoHome
import com.jhaiian.clint.browser.delegates.navRefreshOrStop
import com.jhaiian.clint.browser.delegates.exitClint
import com.jhaiian.clint.browser.delegates.navToggleBookmark
import com.jhaiian.clint.browser.delegates.openCookiesControl
import com.jhaiian.clint.browser.delegates.openCreateFavorite
import com.jhaiian.clint.browser.delegates.openDevTools
import com.jhaiian.clint.browser.delegates.openGrabber
import com.jhaiian.clint.browser.delegates.openNewTab
import com.jhaiian.clint.browser.delegates.openSiteInfo
import com.jhaiian.clint.browser.delegates.openTranslatePage
import com.jhaiian.clint.browser.delegates.openTranslationSettings
import com.jhaiian.clint.browser.delegates.reloadActiveTabWithHeaders
import com.jhaiian.clint.browser.dialogs.CreateShortcutRequest
import com.jhaiian.clint.browser.find.openFind
import com.jhaiian.clint.browser.delegates.openSavePage
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.browser.sheets.ContentPreviewRequest
import com.jhaiian.clint.devtools.DevToolsPrefs
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.extensions.ExtensionsActivity
import com.jhaiian.clint.history.HistoryActivity
import com.jhaiian.clint.profiles.ProfileRepository
import com.jhaiian.clint.profiles.ProfilesActivity
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.settings.datasaver.DataSaverExceptionActivity
import com.jhaiian.clint.settings.datasaver.DataSaverMode
import com.jhaiian.clint.settings.datasaver.DataSaverSiteException
import com.jhaiian.clint.settings.desktopmode.DesktopModeActivity
import com.jhaiian.clint.settings.menucustomization.MenuCustomizationActivity
import com.jhaiian.clint.settings.shortcutmanager.ShortcutManagerActivity
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.ui.theme.ThemeMode
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import com.jhaiian.clint.util.set
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.jhaiian.clint.mediacapture.MediaCapturePrefs

internal data class BrowserMenuPageState(
    val isBookmarked: Boolean,
    val isDataSaverExceptionForSite: Boolean,
    val openInAppEnabled: Boolean,
    val openInAppLabel: String?
)

internal data class BrowserMenuSnapshot(
    val url: String,
    val title: String,
    val isSecure: Boolean,
    val isWebPage: Boolean,
    val showNavRow: Boolean,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val page: BrowserMenuPageState,
    val isLoading: Boolean,
    val isDesktopMode: Boolean,
    val isDataSaverEnabled: Boolean,
    val pendingDownloadCount: Long,
    val isMediaCaptureEnabled: Boolean,
    val isWebsiteBlockerEnabled: Boolean,
    val canCreateShortcut: Boolean,
    val canToggleTabMute: Boolean,
    val isTabMuted: Boolean,
    val canUseCookiesControl: Boolean,
    val canTranslatePage: Boolean,
    val isPageTranslated: Boolean,
    val isDevToolsEnabled: Boolean,
    val layout: BrowserMenuLayout,
    val isIncognito: Boolean = false
)

internal class BrowserMenuActions(
    val onGoBack: () -> Unit = {},
    val onGoForward: () -> Unit = {},
    val onHome: () -> Unit = {},
    val onRefreshOrStop: () -> Unit = {},
    val onToggleBookmark: () -> Unit = {},
    val onNewTab: () -> Unit = {},
    val onIncognito: () -> Unit = {},
    val onNewProfileTab: () -> Unit = {},
    val onOpenProfiles: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onOpenInApp: () -> Unit = {},
    val onCreateShortcut: () -> Unit = {},
    val onCreateFavorite: () -> Unit = {},
    val onOpenShortcutManager: () -> Unit = {},
    val onDownloads: () -> Unit = {},
    val onOpenDownloadSettings: () -> Unit = {},
    val onMediaCapture: () -> Unit = {},
    val onGrabber: () -> Unit = {},
    val onExtensionClick: (String, Boolean) -> Unit = { _, _ -> },
    val onOpenExtensionSettings: (String) -> Unit = {},
    val onOpenExtensionsSettings: () -> Unit = {},
    val onBookmarks: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onDesktopMode: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onReaderMode: () -> Unit = {},
    val onFindInPage: () -> Unit = {},
    val onDownloadPage: () -> Unit = {},
    val onDataSaver: () -> Unit = {},
    val onOpenDataSaverSettings: () -> Unit = {},
    val onOpenDesktopModeSettings: () -> Unit = {},
    val onOpenDataSaverSiteSettings: () -> Unit = {},
    val onDisableDataSaverForSite: () -> Unit = {},
    val onToggleTabMute: () -> Unit = {},
    val onWebsiteBlocker: () -> Unit = {},
    val onOpenWebsiteBlockerSettings: () -> Unit = {},
    val onCookiesControl: () -> Unit = {},
    val onDevTools: () -> Unit = {},
    val onTranslate: () -> Unit = {},
    val onOpenTranslationSettings: () -> Unit = {},
    val onSiteInfo: () -> Unit = {},
    val onCustomize: () -> Unit = {},
    val onExit: () -> Unit = {}
)

internal fun MainActivity.buildMenuSnapshot(previous: BrowserMenuSnapshot?): BrowserMenuSnapshot {
    val position = prefs[ToolbarPrefs.ADDRESS_BAR_POSITION]
    val tab = tabManager.activeTab
    val wv = tab?.webView
    val currentUrl = wv?.url ?: ""
    val cachedPage = previous?.takeIf { it.url == currentUrl }?.page
    val page = BrowserMenuPageState(
        isBookmarked = currentUrl.isNotEmpty() && uiState.hasActiveUrl && uiState.isBookmarked,
        isDataSaverExceptionForSite = cachedPage?.isDataSaverExceptionForSite ?: false,
        openInAppEnabled = cachedPage?.openInAppEnabled ?: false,
        openInAppLabel = cachedPage?.openInAppLabel
    )
    val isHttp = currentUrl.startsWith("http://") || currentUrl.startsWith("https://")

    return BrowserMenuSnapshot(
        url = currentUrl,
        isIncognito = tab?.isIncognito == true,
        title = tab?.title.orEmpty(),
        isSecure = currentUrl.startsWith("https://"),
        isWebPage = isHttp && !isClintHomeUrl(currentUrl),
        showNavRow = position != "split",
        canGoBack = wv?.canGoBack() == true,
        canGoForward = wv?.canGoForward() == true,
        page = page,
        isLoading = uiState.isPageLoading,
        isDesktopMode = desktopMode.enabled,
        isDataSaverEnabled = prefs[DataSaverMode.ENABLED],
        pendingDownloadCount = ClintDownloadManager.downloadsFlow.value
            .count { it.status in DownloadStatus.RUNNING_OR_QUEUED }.toLong(),
        isMediaCaptureEnabled = prefs[MediaCapturePrefs.ENABLED],
        isWebsiteBlockerEnabled = prefs[WebsiteBlocker.ENABLED],
        canCreateShortcut = currentUrl.isNotEmpty(),
        canToggleTabMute = wv != null && (wv.audioState.audible || wv.audioState.muted),
        isTabMuted = wv?.audioState?.muted == true,
        canUseCookiesControl = tab?.isIncognito == false && isHttp,
        canTranslatePage = isHttp,
        isPageTranslated = wv != null && wv.translator.state.value.isRequested,
        isDevToolsEnabled = prefs[DevToolsPrefs.ENABLED],
        layout = BrowserMenuCustomizationStore.readLayout(prefs)
    )
}

internal suspend fun MainActivity.loadMenuPageState(url: String): BrowserMenuPageState {
    val webClient = tabManager.activeTab?.webView?.webViewClient
    val appContext = applicationContext
    return withContext(Dispatchers.IO) {
        val uri = url.takeIf { it.isNotEmpty() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val appMatches = if (uri != null && webClient != null && (uri.scheme == "http" || uri.scheme == "https")) {
            runCatching { webClient.resolveAppMatches(uri, appContext) }.getOrDefault(emptyList())
        } else emptyList()
        val openInAppLabel = if (appMatches.size == 1) {
            val appLabel = runCatching { appMatches[0].loadLabel(appContext.packageManager).toString() }.getOrNull()
            appLabel?.let { getString(R.string.menu_open_in_named_app, it) }
        } else null
        BrowserMenuPageState(
            isBookmarked = url.isNotEmpty() && runCatching { BookmarkManager.isBookmarked(appContext, url) }.getOrDefault(false),
            isDataSaverExceptionForSite = runCatching { DataSaverSiteException.isExceptedUrl(appContext, url) }.getOrDefault(false),
            openInAppEnabled = appMatches.isNotEmpty(),
            openInAppLabel = openInAppLabel
        )
    }
}

internal fun MainActivity.buildMenuActions(dismiss: () -> Unit): BrowserMenuActions = BrowserMenuActions(
    onGoBack = { dismiss(); navGoBack() },
    onGoForward = { dismiss(); navGoForward() },
    onHome = { dismiss(); navGoHome() },
    onRefreshOrStop = { dismiss(); navRefreshOrStop() },
    onToggleBookmark = { dismiss(); navToggleBookmark() },
    onNewTab = { dismiss(); openNewTab(false) },
    onIncognito = { dismiss(); openNewTab(true) },
    onNewProfileTab = { dismiss(); openNewProfileTab() },
    onOpenProfiles = { dismiss(); onMenuOpenProfiles() },
    onShare = { dismiss(); onMenuShare() },
    onOpenInApp = { dismiss(); openCurrentPageInApp() },
    onCreateShortcut = { dismiss(); requestShortcutForCurrentPage() },
    onCreateFavorite = { dismiss(); openCreateFavorite() },
    onOpenShortcutManager = { dismiss(); startActivity(Intent(this, ShortcutManagerActivity::class.java)) },
    onDownloads = { dismiss(); onMenuDownloads() },
    onOpenDownloadSettings = { dismiss(); openSettingsPage("download_settings") },
    onMediaCapture = { dismiss(); prefs[MediaCapturePrefs.ENABLED] = !prefs[MediaCapturePrefs.ENABLED] },
    onGrabber = { dismiss(); openGrabber() },
    onExtensionClick = { id, actionable -> dismiss(); onMenuExtensionClick(id, actionable) },
    onOpenExtensionSettings = { id -> dismiss(); onMenuOpenExtensionSettings(id) },
    onOpenExtensionsSettings = { dismiss(); onMenuOpenExtensionsSettings() },
    onBookmarks = { dismiss(); onMenuBookmarks() },
    onHistory = { dismiss(); onMenuHistory() },
    onDesktopMode = { dismiss(); toggleDesktopMode() },
    onSettings = { dismiss(); onMenuSettings() },
    onReaderMode = { dismiss(); openReaderMode() },
    onFindInPage = { dismiss(); openFind() },
    onDownloadPage = { dismiss(); openSavePage() },
    onDataSaver = { dismiss(); prefs[DataSaverMode.ENABLED] = !prefs[DataSaverMode.ENABLED] },
    onOpenDataSaverSettings = { dismiss(); openSettingsPage("data_saver") },
    onOpenDesktopModeSettings = { dismiss(); startActivity(Intent(this, DesktopModeActivity::class.java)) },
    onOpenDataSaverSiteSettings = { dismiss(); startActivity(Intent(this, DataSaverExceptionActivity::class.java)) },
    onDisableDataSaverForSite = { dismiss(); toggleDataSaverForCurrentSite() },
    onToggleTabMute = { dismiss(); tabManager.activeTab?.let { it.webView.setAudioMuted(!it.webView.audioState.muted) } },
    onWebsiteBlocker = { dismiss(); toggleWebsiteBlocker() },
    onOpenWebsiteBlockerSettings = { dismiss(); startActivity(Intent(this, WebsiteBlockerActivity::class.java)) },
    onCookiesControl = { dismiss(); openCookiesControl() },
    onDevTools = { dismiss(); openDevTools() },
    onTranslate = { dismiss(); openTranslatePage() },
    onOpenTranslationSettings = { dismiss(); openTranslationSettings() },
    onSiteInfo = { dismiss(); openSiteInfo() },
    onCustomize = { dismiss(); startActivity(Intent(this, MenuCustomizationActivity::class.java)) },
    onExit = { dismiss(); exitClint() }
)

internal fun MainActivity.onMenuOpenProfiles() { startActivity(Intent(this, ProfilesActivity::class.java)) }
internal fun MainActivity.onMenuDownloads() { startActivity(Intent(this, DownloadsActivity::class.java)) }
internal fun MainActivity.onMenuBookmarks() { startActivity(Intent(this, BookmarksActivity::class.java)) }
internal fun MainActivity.onMenuHistory() { startActivity(Intent(this, HistoryActivity::class.java)) }
internal fun MainActivity.onMenuSettings() { startActivity(Intent(this, SettingsActivity::class.java)) }
internal fun MainActivity.onMenuOpenExtensionSettings(id: String) { ExtensionsActivity.launch(this, id) }
internal fun MainActivity.onMenuOpenExtensionsSettings() { ExtensionsActivity.launch(this) }

internal fun MainActivity.onMenuExtensionClick(id: String, actionable: Boolean) {
    if (actionable) ClintExtensions.clickAction(id)
    else ExtensionsActivity.launch(this, id)
}

internal fun MainActivity.onMenuShare() {
    val shareUrl = tabManager.activeTab?.webView?.url
    if (isClintHomeUrl(shareUrl)) return
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareUrl)
    }
    startActivity(Intent.createChooser(i, getString(R.string.share_url)))
}

private fun MainActivity.openSettingsPage(page: String) {
    startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, page))
}

private fun MainActivity.openNewProfileTab() {
    if (ProfileRepository.all(this).isEmpty()) {
        startActivity(Intent(this, ProfilesActivity::class.java))
    } else {
        uiState.profilePickerOpen = true
    }
}

private fun MainActivity.openCurrentPageInApp() {
    val currentUrl = tabManager.activeTab?.webView?.url?.takeUnless { isClintHomeUrl(it) } ?: return
    val currentUri = runCatching { Uri.parse(currentUrl) }.getOrNull() ?: return
    val webClient = tabManager.activeTab?.webView?.webViewClient ?: return
    val appMatches = webClient.resolveAppMatches(currentUri, this)
    if (appMatches.size == 1) {
        val intent = Intent(Intent.ACTION_VIEW, currentUri)
            .setPackage(appMatches[0].activityInfo.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ignoreErrors { startActivity(intent) }
    } else {
        webClient.tryOpenInApp(tabManager.activeTab?.webView ?: return, currentUri, force = true)
    }
}

internal fun MainActivity.requestShortcutForCurrentPage() {
    val tab = tabManager.activeTab ?: return
    val url = tab.webView.url
    if (url.isNullOrEmpty() || isClintHomeUrl(url)) return
    val manifest = tab.webView.pageState.manifest
    uiState.createShortcutRequest = CreateShortcutRequest(
        pageUrl = url,
        initialName = manifest?.label ?: tab.title.ifBlank { url },
        manifest = manifest
    )
}

private fun MainActivity.toggleDataSaverForCurrentSite() {
    val tab = tabManager.activeTab ?: return
    val currentUrl = tab.webView.url ?: return
    if (!currentUrl.startsWith("http://") && !currentUrl.startsWith("https://")) return
    val host = runCatching { Uri.parse(currentUrl).host }.getOrNull() ?: return
    if (tab.isIncognito) return
    if (DataSaverSiteException.isExcepted(this, host)) {
        DataSaverSiteException.remove(this, host)
    } else {
        DataSaverSiteException.add(this, host)
    }
    reloadActiveTabWithHeaders()
}

private fun MainActivity.toggleWebsiteBlocker() {
    if (prefs[WebsiteBlocker.ENABLED]) {
        startActivity(
            Intent(this, WebsiteBlockerActivity::class.java)
                .putExtra(WebsiteBlockerActivity.EXTRA_REQUEST_DISABLE, true)
        )
    } else {
        prefs[WebsiteBlocker.ENABLED] = true
    }
}

private fun MainActivity.openReaderMode() {
    val wv = tabManager.activeTab?.webView ?: return
    val pageUrl = wv.url ?: return
    wv.extractReaderContent { raw ->
        if (isFinishing) return@extractReaderContent
        val json = runCatching { JSONObject(raw ?: "") }.getOrNull()
        val content = json?.optString("content", "").orEmpty()
        if (json == null || content.isBlank()) {
            runOnUiThread { Toast.makeText(this, R.string.reader_mode_unavailable, Toast.LENGTH_SHORT).show() }
            return@extractReaderContent
        }
        val title = json.optString("title", "")
        val isDark = !ThemeMode.isLight(prefs[AppearancePrefs.THEME])
        val html = readerModeHtml(content, isDark)
        runOnUiThread {
            uiState.contentPreviewRequest = ContentPreviewRequest.forReaderMode(pageUrl, title, html)
        }
    }
}

private fun readerModeHtml(content: String, isDark: Boolean): String {
    val bgColor = if (isDark) "#121212" else "#ffffff"
    val textColor = if (isDark) "#e0e0e0" else "#1a1a1a"
    val secondaryColor = if (isDark) "#aaaaaa" else "#555555"
    val linkColor = if (isDark) "#90caf9" else "#1a73e8"
    return """<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>
body{font-family:Georgia,'Times New Roman',serif;font-size:18px;line-height:1.75;max-width:700px;margin:0 auto;padding:16px 20px 32px;background-color:$bgColor;color:$textColor;}
h1,h2,h3,h4,h5,h6{font-family:-apple-system,sans-serif;line-height:1.3;color:$textColor;}
a{color:$linkColor;}
img{max-width:100%;height:auto;display:block;margin:12px auto;}
pre,code{overflow-x:auto;font-size:14px;}
blockquote{border-left:3px solid $secondaryColor;margin:0;padding:4px 16px;color:$secondaryColor;}
figure{margin:12px 0;}
figcaption{font-size:13px;color:$secondaryColor;text-align:center;margin-top:4px;}
table{border-collapse:collapse;width:100%;}
td,th{border:1px solid $secondaryColor;padding:6px 8px;}
</style>
</head>
<body>$content</body>
</html>"""
}
