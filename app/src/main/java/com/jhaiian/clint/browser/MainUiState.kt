package com.jhaiian.clint.browser

import com.jhaiian.clint.shortcuts.ShortcutLinkScope
import com.jhaiian.clint.shortcuts.ShortcutOverrides
import com.jhaiian.clint.shortcuts.WebAppShortcut
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import com.jhaiian.clint.blocker.blockedpage.WebsiteBlockedRequest
import com.jhaiian.clint.bookmarks.FolderTreeEntry
import com.jhaiian.clint.browser.dialogs.SavePageRequest
import com.jhaiian.clint.browser.dialogs.ColorPickerRequest
import com.jhaiian.clint.browser.dialogs.CookiesControlExportRequest
import com.jhaiian.clint.devtools.DevToolsPick
import com.jhaiian.clint.devtools.DevToolsRequest
import com.jhaiian.clint.browser.dialogs.CookiesControlImportRequest
import com.jhaiian.clint.browser.dialogs.CookiesControlRequest
import com.jhaiian.clint.browser.dialogs.CreateShortcutRequest
import com.jhaiian.clint.browser.dialogs.DateTimePickerRequest
import com.jhaiian.clint.browser.dialogs.HttpAuthRequest
import com.jhaiian.clint.browser.dialogs.HttpsOnlyRequest
import com.jhaiian.clint.browser.dialogs.JsDialogRequest
import com.jhaiian.clint.browser.dialogs.PopupAlertRequest
import com.jhaiian.clint.browser.dialogs.RefreshLinkDialogRequest
import com.jhaiian.clint.browser.dialogs.SelectPickerRequest
import com.jhaiian.clint.browser.find.FindUiState
import com.jhaiian.clint.browser.home.HomeEditRequest
import com.jhaiian.clint.browser.sheets.ContentPreviewRequest
import com.jhaiian.clint.browser.sheets.ImageLongPressRequest
import com.jhaiian.clint.browser.sheets.LinkLongPressRequest
import com.jhaiian.clint.browser.siteinfo.SiteInfoRequest
import com.jhaiian.clint.browser.toolbar.ToolbarLayout
import com.jhaiian.clint.browser.webview.PageState
import com.jhaiian.clint.browser.desktop.DesktopMode
import com.jhaiian.clint.browser.video.VideoUiState
import com.jhaiian.clint.browser.webview.OpenInAppRequest
import com.jhaiian.clint.downloads.DownloadConflictDialogRequest
import com.jhaiian.clint.downloads.mega.MegaLink
import com.jhaiian.clint.parental.ParentalGateRequest
import com.jhaiian.clint.tabs.TabBarPlacement
import com.jhaiian.clint.tabs.TabGroupBarState
import com.jhaiian.clint.tabs.TabStripState
import com.jhaiian.clint.translation.TranslateBarRequest
import com.jhaiian.clint.ui.WebPermissionDialogRequest
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig

internal data class MegaOffer(val link: MegaLink, val userAgent: String)

internal enum class AddressBarPosition { TOP, BOTTOM, SPLIT }

internal enum class SuggestionType { FIND_IN_PAGE, CLINT_PAGE, TAB, BOOKMARK, HISTORY, SUGGESTION }

internal data class SuggestionItem(
    val query: String,
    val displayText: String,
    val type: SuggestionType,
    val tabId: String? = null
)

internal class MainUiState(private val desktopMode: DesktopMode) {

    var addressBarPosition by mutableStateOf(AddressBarPosition.TOP)

    var addressBarTextTop by mutableStateOf("")
    var addressBarTextBottom by mutableStateOf("")
    var addressBarSecureTop by mutableStateOf(true)
    var addressBarSecureBottom by mutableStateOf(true)

    var searchOverlayOpen by mutableStateOf(false)
    var searchOverlayIsBottom by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var suggestions by mutableStateOf<List<SuggestionItem>>(emptyList())


    var activePage by mutableStateOf(PageState.NONE)
    val pageLoadProgress: Int get() = activePage.progress
    val isPageLoading: Boolean get() = activePage.isLoading

    val canGoBack: Boolean get() = activePage.canGoBack
    val canGoForward: Boolean get() = activePage.canGoForward
    var isBookmarked by mutableStateOf(false)
    var hasActiveUrl by mutableStateOf(false)
    var isHomePage by mutableStateOf(false)
    val isDesktopMode: Boolean get() = desktopMode.enabled
    var homepageRefresh by mutableIntStateOf(0)

    var bookmarkFolderDialogOpen by mutableStateOf(false)
    var bookmarkFolderTree by mutableStateOf<List<FolderTreeEntry>>(emptyList())
    var pendingBookmarkUrl by mutableStateOf("")
    var pendingBookmarkTitle by mutableStateOf("")

    var tabCountText by mutableStateOf("1")
    var isIncognito by mutableStateOf(false)
    var isMediaCaptureEnabled by mutableStateOf(true)
    var showHomeButton by mutableStateOf(true)
    var homeButtonOnRight by mutableStateOf(false)
    var stripUrlScheme by mutableStateOf(true)
    var toolbarLayout by mutableStateOf(ToolbarLayout.DEFAULT)
    var activeTabId by mutableStateOf<String?>(null)
    val megaOffers = mutableStateMapOf<String, MegaOffer>()

    var topBarFraction by mutableFloatStateOf(0f)
    var bottomBarFraction by mutableFloatStateOf(0f)

    var topBarAnimating: Boolean = false
    var bottomBarAnimating: Boolean = false
    var barsTargetHidden: Boolean = false

    var topBarFullHeightPx by mutableIntStateOf(0)
    var bottomBarFullHeightPx by mutableIntStateOf(0)
    var statusBarInsetPx by mutableIntStateOf(0)
    var cachedStatusBarInsetPx by mutableIntStateOf(0)
    var navBarInsetPx by mutableIntStateOf(0)
    var systemNavInsetPx by mutableIntStateOf(0)
    var hideStatusBar by mutableStateOf(false)
    var hideSystemNavigation by mutableStateOf(false)

    var contentPaddingTopPx by mutableIntStateOf(0)
    var contentPaddingBottomPx by mutableIntStateOf(0)
    var imeInsetPx by mutableIntStateOf(0)

    var isFullscreen by mutableStateOf(false)
    val video = VideoUiState()
    val find = FindUiState()
    var isShortcutFrameless by mutableStateOf(false)
    var framelessThemeColor by mutableStateOf<Int?>(null)
    var framelessLinkScope: ShortcutLinkScope? = null
    var activeShortcut: WebAppShortcut? = null
    val shortcutOverrides: ShortcutOverrides? get() = activeShortcut?.overrides
    var shortcutSplash by mutableStateOf<ShortcutSplash?>(null)

    var imageLongPressRequest by mutableStateOf<ImageLongPressRequest?>(null)
    var linkLongPressRequest by mutableStateOf<LinkLongPressRequest?>(null)
    var contentPreviewRequest by mutableStateOf<ContentPreviewRequest?>(null)
    var selectPickerRequest by mutableStateOf<SelectPickerRequest?>(null)
    var jsDialogRequest by mutableStateOf<JsDialogRequest?>(null)
    var dateTimePickerRequest by mutableStateOf<DateTimePickerRequest?>(null)
    var colorPickerRequest by mutableStateOf<ColorPickerRequest?>(null)
    var httpAuthRequest by mutableStateOf<HttpAuthRequest?>(null)
    var httpsOnlyRequest by mutableStateOf<HttpsOnlyRequest?>(null)

    var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)
    var conflictDialogRequest by mutableStateOf<DownloadConflictDialogRequest?>(null)
    var webPermissionDialogRequest by mutableStateOf<WebPermissionDialogRequest?>(null)
    var popupAlertRequest by mutableStateOf<PopupAlertRequest?>(null)
    var refreshLinkDialogRequest by mutableStateOf<RefreshLinkDialogRequest?>(null)
    var cookiesControlRequest by mutableStateOf<CookiesControlRequest?>(null)
    var devToolsRequest by mutableStateOf<DevToolsRequest?>(null)
    var devToolsPick by mutableStateOf<DevToolsPick?>(null)
    var siteInfoRequest by mutableStateOf<SiteInfoRequest?>(null)
    var cookiesControlExportRequest by mutableStateOf<CookiesControlExportRequest?>(null)
    var cookiesControlImportRequest by mutableStateOf<CookiesControlImportRequest?>(null)
    var translateBarRequest by mutableStateOf<TranslateBarRequest?>(null)
    var showTranslateButton by mutableStateOf(true)
    var profilePickerOpen by mutableStateOf(false)
    var profileRevision by mutableIntStateOf(0)
    var tabGroupBar by mutableStateOf<TabGroupBarState?>(null)
    var tabMenuFocusGroupId by mutableStateOf<String?>(null)
    var tabsRevision by mutableIntStateOf(0)
    var tabStrip by mutableStateOf<TabStripState?>(null)
    var tabStripNewGroupTabId by mutableStateOf<String?>(null)
    var tabStripPosition by mutableStateOf(TabBarPlacement.FOLLOW)
    var tabGroupBarPosition by mutableStateOf(TabBarPlacement.FOLLOW)
    var createShortcutRequest by mutableStateOf<CreateShortcutRequest?>(null)
    var savePageRequest by mutableStateOf<SavePageRequest?>(null)
    var favoriteRequest by mutableStateOf<HomeEditRequest?>(null)
    var openInAppRequest by mutableStateOf<OpenInAppRequest?>(null)
    var websiteBlockedRequest by mutableStateOf<WebsiteBlockedRequest?>(null)
    var parentalGate by mutableStateOf<ParentalGateRequest?>(null)
}
