package com.jhaiian.clint.browser
import com.jhaiian.clint.browser.home.ClintHomeScreen
import com.jhaiian.clint.browser.home.rememberHomeGlass
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh

import com.jhaiian.clint.browser.find.FindBar
import com.jhaiian.clint.browser.find.onSuggestionFindChosen
import com.jhaiian.clint.browser.find.openFind
import com.jhaiian.clint.browser.delegates.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.browser.toolbar.BottomBarAction
import com.jhaiian.clint.browser.toolbar.icon
import com.jhaiian.clint.browser.toolbar.titleRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jhaiian.clint.tabs.TabMenuScreen
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.viewinterop.AndroidView
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.theme.LocalClintColors
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import com.jhaiian.clint.blocker.blockedpage.WebsiteBlockedOverlay
import com.jhaiian.clint.bookmarks.SaveToFolderDialog
import com.jhaiian.clint.browser.dialogs.ColorPickerDialog
import com.jhaiian.clint.browser.dialogs.CookiesControlDialog
import com.jhaiian.clint.browser.dialogs.CookiesControlExportDialog
import com.jhaiian.clint.browser.dialogs.CookiesControlImportDialog
import com.jhaiian.clint.browser.dialogs.CreateShortcutDialog
import com.jhaiian.clint.browser.dialogs.SavePageDialog
import com.jhaiian.clint.browser.dialogs.DateTimePickerDialog
import com.jhaiian.clint.browser.dialogs.HttpAuthDialog
import com.jhaiian.clint.browser.dialogs.HttpsOnlyDialog
import com.jhaiian.clint.browser.dialogs.JsDialog
import com.jhaiian.clint.browser.dialogs.PopupAlertDialog
import com.jhaiian.clint.browser.dialogs.RefreshLinkDialog
import com.jhaiian.clint.browser.dialogs.SelectPickerDialog
import com.jhaiian.clint.browser.glass.barSurface
import com.jhaiian.clint.browser.glass.rememberActivePageGlass
import com.jhaiian.clint.browser.home.HomeSiteEditDialog
import com.jhaiian.clint.browser.menu.MenuTriggerButton
import com.jhaiian.clint.browser.menu.onMenuDownloads
import com.jhaiian.clint.browser.menu.onMenuHistory
import com.jhaiian.clint.browser.menu.onMenuShare
import com.jhaiian.clint.browser.sheets.ContentPreviewSheet
import com.jhaiian.clint.browser.sheets.ImageLongPressSheet
import com.jhaiian.clint.browser.sheets.LinkLongPressSheet
import com.jhaiian.clint.browser.siteinfo.SiteInfoSheet
import com.jhaiian.clint.devtools.DevToolsPickBanner
import com.jhaiian.clint.devtools.DevToolsSheet
import com.jhaiian.clint.browser.suggestions.readSuggestionDisplay
import com.jhaiian.clint.browser.toolbar.PROGRESS_SQUIGGLE
import com.jhaiian.clint.browser.toolbar.SquigglyProgress
import com.jhaiian.clint.browser.toolbar.searchBarShape
import com.jhaiian.clint.browser.video.VideoFloatingBar
import com.jhaiian.clint.browser.video.VideoPlayerOverlay
import com.jhaiian.clint.browser.webview.OpenInAppDialog
import com.jhaiian.clint.downloads.DownloadConflictDialog
import com.jhaiian.clint.downloads.mega.MegaDownloadFab
import com.jhaiian.clint.parental.ParentalGateHost
import com.jhaiian.clint.privacy.IncognitoKeyboard
import com.jhaiian.clint.profiles.ProfilePickerDialog
import com.jhaiian.clint.profiles.ProfileRepository
import com.jhaiian.clint.profiles.ProfilesActivity
import com.jhaiian.clint.tabs.TabBarPlacement
import com.jhaiian.clint.tabs.TabGroupBar
import com.jhaiian.clint.tabs.TabGroupColor
import com.jhaiian.clint.tabs.TabGroupEditorDialog
import com.jhaiian.clint.tabs.TabStrip
import com.jhaiian.clint.translation.TranslateBar
import com.jhaiian.clint.ui.WebPermissionDialog
import com.jhaiian.clint.ui.glass.GlassStyle
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.LocalGlassBackdrops
import com.jhaiian.clint.ui.glass.LocalGlassStyle
import com.jhaiian.clint.ui.glass.LocalInsideGlass
import com.jhaiian.clint.ui.glass.RegisterGlassOverlay
import com.jhaiian.clint.ui.glass.glassStyleFor
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost

@Composable
internal fun MainScreen(activity: MainActivity, state: MainUiState) {
    val density = LocalDensity.current
    val colors = LocalClintColors.current
    var tabSwitcherOpen by remember { mutableStateOf(false) }
    val hideStatusBar = state.hideStatusBar
    val hideSystemNavigation = state.hideSystemNavigation
    val rawStatusBarPx = WindowInsets.statusBars.getTop(density)
    val rawNavBarPx = WindowInsets.navigationBars.getBottom(density)
    val rawImePx = WindowInsets.ime.getBottom(density)
    @OptIn(ExperimentalLayoutApi::class)
    val imeTargetPx = WindowInsets.imeAnimationTarget.getBottom(density)

    LaunchedEffect(rawStatusBarPx) {
        if (rawStatusBarPx > 0) state.cachedStatusBarInsetPx = rawStatusBarPx
    }
    LaunchedEffect(imeTargetPx, state.searchOverlayOpen) {
        state.imeInsetPx = if (state.searchOverlayOpen) 0 else imeTargetPx
        activity.updateMainContentInsets()
    }
    LaunchedEffect(rawNavBarPx) {
        if (rawNavBarPx > 0) state.navBarInsetPx = rawNavBarPx
    }
    val effectiveStatusBarPx = if (hideStatusBar) {
        0
    } else {
        rawStatusBarPx.takeIf { it > 0 } ?: state.cachedStatusBarInsetPx
    }
    val effectiveNavBarPx = if (hideSystemNavigation) 0 else state.navBarInsetPx
    val systemNavPx = if (hideSystemNavigation || state.isFullscreen) 0 else rawNavBarPx
    LaunchedEffect(systemNavPx) {
        state.systemNavInsetPx = systemNavPx
        activity.updateMainContentInsets()
    }
    LaunchedEffect(effectiveStatusBarPx) {
        state.statusBarInsetPx = effectiveStatusBarPx
        activity.updateMainContentInsets()
    }

    val framelessThemeColor = state.framelessThemeColor
    val showsHome = state.isHomePage && !state.isFullscreen
    val homeGlass = rememberHomeGlass()
    val openScreen = when {
        tabSwitcherOpen -> GlassSurface.TAB_SWITCHER
        state.searchOverlayOpen -> GlassSurface.SEARCH_SCREEN
        else -> null
    }
    val pageCovered = openScreen != null || state.websiteBlockedRequest != null
    val pageGlass = rememberActivePageGlass(activity, state, pageCovered, openScreen)
    val overHome = showsHome && pageGlass != null
    val chromeGlass = if (overHome) homeGlass.backdrops else pageGlass
    val screenGlass = if (overHome) homeGlass.behindPage else pageGlass
    RegisterGlassOverlay(chromeGlass)
    Box(modifier = Modifier.fillMaxSize().background(if (framelessThemeColor != null) Color(framelessThemeColor) else colors.surface)) {

        AndroidView(
            factory = { activity.swipeRefreshView },
            modifier = Modifier.fillMaxSize(),
            update = { activity.applyWebContentLayout() }
        )

        if (showsHome) {
            ClintHomeScreen(
                activity = activity,
                state = state,
                glass = homeGlass,
                barInsets = PaddingValues(
                    top = with(density) { state.contentPaddingTopPx.toDp() },
                    bottom = with(density) { state.contentPaddingBottomPx.toDp() }
                ),
                modifier = Modifier.fillMaxSize()
            )
        }

        CompositionLocalProvider(LocalGlassBackdrops provides chromeGlass) {
            BrowserChrome(
                activity = activity,
                state = state,
                statusBarPx = effectiveStatusBarPx,
                navBarPx = effectiveNavBarPx,
                imePx = rawImePx,
                tabSwitcherOpen = tabSwitcherOpen,
                onOpenTabSwitcher = {
                    activity.captureActiveTabThumbnail()
                    tabSwitcherOpen = true
                }
            )
        }

        AnimatedVisibility(
            visible = state.searchOverlayOpen,
            enter = fadeIn(tween(200)) + expandVertically(
                animationSpec = tween(300),
                expandFrom = if (state.searchOverlayIsBottom) Alignment.Bottom else Alignment.Top
            ),
            exit = fadeOut(tween(150)) + shrinkVertically(
                animationSpec = tween(250),
                shrinkTowards = if (state.searchOverlayIsBottom) Alignment.Bottom else Alignment.Top
            ),
            modifier = Modifier.align(if (state.searchOverlayIsBottom) Alignment.BottomStart else Alignment.TopStart)
        ) {
            val currentEngine = searchEngineFor(activity.prefs, state.isIncognito)
            val customEngine = customSearchEngineName(activity.prefs, state.isIncognito)
            val engines = buildList {
                BuiltInSearchEngine.entries.forEach { add(SearchEngineOption(it.key, stringResource(it.titleRes), it.homeUrl)) }
                customSearchEngines(activity.prefs).filter { it.hasSearch }.forEach {
                    add(SearchEngineOption(it.key, it.name, searchHomeUrlFor(activity.prefs, it.key)))
                }
            }
            SearchOverlay(
                fieldShape = searchBarShape(state.toolbarLayout.searchShape),
                initialText = state.searchQuery,
                isBottom = state.searchOverlayIsBottom,
                hint = stringResource(R.string.search_bar_hint, engineDisplayName(currentEngine, customEngine)),
                suggestions = state.suggestions,
                statusBarPaddingPx = effectiveStatusBarPx,
                display = remember { readSuggestionDisplay(activity.prefs) },
                navBarPaddingPx = effectiveNavBarPx,
                onQueryChange = { activity.onSearchQueryChanged(it) },
                onSubmit = { activity.onSearchSubmitted(it) },
                onVoiceSearch = { activity.handleVoiceSearchTap() },
                onClose = { activity.closeSearchOverlay() },
                onSuggestionClick = { item ->
                    val tabId = item.tabId
                    if (item.type == SuggestionType.FIND_IN_PAGE) {
                        activity.onSuggestionFindChosen(item.query)
                    } else if (tabId != null) {
                        activity.onSuggestionTabChosen(tabId)
                    } else {
                        activity.onSuggestionChosen(item.query)
                    }
                },
                onSuggestionDelete = { activity.onSuggestionHistoryDelete(it) },
                modifier = Modifier.fillMaxSize(),
                behind = screenGlass.takeIf { glassStyleFor(GlassSurface.SEARCH_SCREEN) != null },
                incognitoKeyboard = state.isIncognito && IncognitoKeyboard.isEnabled(activity),
                engines = engines,
                currentEngine = currentEngine,
                onSearchWithEngine = { query, engine -> activity.onSearchSubmitted(query, engine) },
                canPaste = remember { activity.clipboardHasText() },
                onPasteAndGo = { activity.pasteAndGo(state.searchOverlayIsBottom) }
            )
        }

        AnimatedVisibility(
            visible = tabSwitcherOpen,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.94f, animationSpec = tween(160))
        ) {
            TabMenuScreen(
                activity = activity,
                behind = screenGlass.takeIf { glassStyleFor(GlassSurface.TAB_SWITCHER) != null },
                onDismiss = { tabSwitcherOpen = false }
            )
        }

        state.imageLongPressRequest?.let { req ->
            ImageLongPressSheet(request = req, activity = activity, onDismiss = { state.imageLongPressRequest = null })
        }
        state.linkLongPressRequest?.let { req ->
            LinkLongPressSheet(request = req, activity = activity, onDismiss = { state.linkLongPressRequest = null })
        }
        state.contentPreviewRequest?.let { req ->
            ContentPreviewSheet(request = req, activity = activity, onDismiss = { state.contentPreviewRequest = null })
        }

        ConfirmDialogHost(state.confirmDialogConfig) { state.confirmDialogConfig = null }
        state.conflictDialogRequest?.let { req ->
            DownloadConflictDialog(req) { state.conflictDialogRequest = null }
        }
        state.webPermissionDialogRequest?.let { req ->
            WebPermissionDialog(req) { state.webPermissionDialogRequest = null }
        }
        state.selectPickerRequest?.let { req ->
            SelectPickerDialog(req) {
                req.onCancel()
                if (state.selectPickerRequest === req) state.selectPickerRequest = null
            }
        }
        state.dateTimePickerRequest?.let { req ->
            key(req) { DateTimePickerDialog(req) { state.dateTimePickerRequest = null } }
        }
        state.colorPickerRequest?.let { req ->
            key(req) { ColorPickerDialog(req) { state.colorPickerRequest = null } }
        }
        state.jsDialogRequest?.let { req ->
            JsDialog(req) { state.jsDialogRequest = null }
        }
        state.httpAuthRequest?.let { req ->
            HttpAuthDialog(req) { state.httpAuthRequest = null }
        }
        state.httpsOnlyRequest?.let { req ->
            HttpsOnlyDialog(req) { state.httpsOnlyRequest = null }
        }
        if (!state.isFullscreen) {
            state.popupAlertRequest?.let { req ->
                PopupAlertDialog(req) { state.popupAlertRequest = null }
            }
        }
        state.refreshLinkDialogRequest?.let { req ->
            RefreshLinkDialog(req) { state.refreshLinkDialogRequest = null }
        }
        state.siteInfoRequest?.let { req ->
            SiteInfoSheet(
                request = req,
                onPermissionChange = { type, newState -> activity.changeSiteInfoPermission(req.host, type, newState) },
                onResetPermissions = { activity.resetSiteInfoPermissions(req.host) },
                onTrackingProtectionChange = { enabled -> activity.setSiteInfoTrackingProtection(req.host, enabled) },
                onPopupsAllowedChange = { allowed -> activity.setSiteInfoPopupsAllowed(req.host, allowed) },
                onCookiesClick = { activity.openSiteInfoCookies() },
                onSiteSettingsClick = { activity.openSiteInfoSiteSettings() },
                onDismiss = { state.siteInfoRequest = null }
            )
        }
        state.devToolsRequest?.let { req ->
            DevToolsSheet(req) { state.devToolsRequest = null }
        }
        state.devToolsPick?.let { pick -> DevToolsPickBanner(pick) }
        state.cookiesControlRequest?.let { req ->
            CookiesControlDialog(req) { state.cookiesControlRequest = null }
        }
        state.savePageRequest?.let { req ->
            SavePageDialog(req) { state.savePageRequest = null }
        }
        state.cookiesControlExportRequest?.let { req ->
            CookiesControlExportDialog(req) { state.cookiesControlExportRequest = null }
        }
        state.cookiesControlImportRequest?.let { req ->
            CookiesControlImportDialog(req) { state.cookiesControlImportRequest = null }
        }
        if (state.profilePickerOpen) {
            ProfilePickerDialog(
                profiles = remember { ProfileRepository.all(activity) },
                onPick = { id -> state.profilePickerOpen = false; activity.onSwitchProfile(id) },
                selectedId = activity.tabManager.activeProfileId,
                onManage = {
                    state.profilePickerOpen = false
                    activity.startActivity(Intent(activity, ProfilesActivity::class.java))
                },
                onDismiss = { state.profilePickerOpen = false }
            )
        }
        state.tabStripNewGroupTabId?.let { tabId ->
            TabGroupEditorDialog(
                title = stringResource(R.string.tab_group_new),
                positiveLabel = stringResource(R.string.tab_group_create),
                initialName = "",
                initialColor = remember(tabId) { TabGroupColor.next(activity.tabManager.groups.map { it.color }) },
                onDismiss = { state.tabStripNewGroupTabId = null },
                onConfirm = { name, color ->
                    state.tabStripNewGroupTabId = null
                    activity.addTabToNewGroup(tabId, name, color)
                }
            )
        }
        state.createShortcutRequest?.let { req ->
            CreateShortcutDialog(req, activity) { state.createShortcutRequest = null }
        }
        state.favoriteRequest?.let { req ->
            HomeSiteEditDialog(
                activity = activity,
                request = req,
                iconVersion = 0,
                onDismiss = { state.favoriteRequest = null }
            ) { url, title, icon, _ -> activity.saveFavorite(url, title, icon) }
        }
        state.openInAppRequest?.let { req ->
            OpenInAppDialog(req) { state.openInAppRequest = null }
        }
        ParentalGateHost(state.parentalGate) { state.parentalGate = null }
        if (state.bookmarkFolderDialogOpen) {
            SaveToFolderDialog(
                tree = state.bookmarkFolderTree,
                onDismiss = { activity.dismissBookmarkFolderDialog() },
                onSelect = { folderId -> activity.confirmPendingBookmark(folderId) },
                onCreateFolder = { activity.createPendingBookmarkFolder(it) }
            )
        }
        state.websiteBlockedRequest?.let { req ->
            WebsiteBlockedOverlay(
                request = req,
                statusBarPaddingPx = effectiveStatusBarPx,
                navBarPaddingPx = effectiveNavBarPx,
                onReturnToPrevious = { activity.dismissWebsiteBlockedOverlay() }
            )
        }

        if (LocalGlassStyle.current == null) StatusBarStrip(state, effectiveStatusBarPx, glass = null)

        ShortcutSplashOverlay(activity, state.shortcutSplash) { state.shortcutSplash = null }
    }
}

@Composable
private fun BoxScope.BrowserChrome(
    activity: MainActivity,
    state: MainUiState,
    statusBarPx: Int,
    navBarPx: Int,
    imePx: Int,
    tabSwitcherOpen: Boolean,
    onOpenTabSwitcher: () -> Unit
) {
    val density = LocalDensity.current
    val barGlass = glassStyleFor(GlassSurface.ADDRESS_BAR)
    val tabStripAtTop = resolveTabBarAtTop(state.tabStripPosition, state.addressBarPosition)
    val tabGroupBarAtTop = resolveTabBarAtTop(state.tabGroupBarPosition, state.addressBarPosition)
    val chromeVisible = !state.isFullscreen && !state.isShortcutFrameless
    val topBarShown = chromeVisible && (state.addressBarPosition != AddressBarPosition.BOTTOM || tabStripAtTop || tabGroupBarAtTop)
    val openTabGroup: (String) -> Unit = { groupId ->
        state.tabMenuFocusGroupId = groupId
        onOpenTabSwitcher()
    }

    if (!state.isFullscreen && !state.isHomePage && !state.searchOverlayOpen && !tabSwitcherOpen && state.video.floatingButton) {
        VideoFloatingBar(activity, state)
    }
    MegaDownloadFab(
        activity = activity,
        state = state,
        visible = !state.isFullscreen && !state.isHomePage && !state.searchOverlayOpen && !tabSwitcherOpen,
        modifier = Modifier.align(Alignment.BottomEnd)
    )
    if (state.isFullscreen && state.video.active && !state.video.inPip) {
        VideoPlayerOverlay(state.video, remember { activity.videoPlayerController() }, activity.glassPage)
    }

    CompositionLocalProvider(LocalInsideGlass provides (barGlass != null)) {
        if (chromeVisible && (state.addressBarPosition == AddressBarPosition.TOP || state.addressBarPosition == AddressBarPosition.SPLIT)) {
            TopToolbar(
                activity = activity,
                state = state,
                statusBarPaddingPx = statusBarPx,
                onTabCountClick = onOpenTabSwitcher,
                onOpenTabGroup = openTabGroup,
                showTabStrip = tabStripAtTop,
                showTabGroupBar = tabGroupBarAtTop,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }

        if (chromeVisible && state.addressBarPosition == AddressBarPosition.SPLIT) {
            BottomNavBar(
                activity = activity,
                state = state,
                navBarPaddingPx = navBarPx,
                onTabCountClick = onOpenTabSwitcher,
                showTabStrip = !tabStripAtTop,
                showTabGroupBar = !tabGroupBarAtTop,
                onOpenTabGroup = openTabGroup,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }

        if (chromeVisible && state.addressBarPosition == AddressBarPosition.BOTTOM) {
            BottomToolbar(
                activity = activity,
                state = state,
                bottomPaddingPx = maxOf(imePx, navBarPx),
                onTabCountClick = onOpenTabSwitcher,
                onOpenTabGroup = openTabGroup,
                showTabStrip = !tabStripAtTop,
                showTabGroupBar = !tabGroupBarAtTop,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }

        if (chromeVisible && state.addressBarPosition == AddressBarPosition.BOTTOM && (tabStripAtTop || tabGroupBarAtTop)) {
            TopTabBarsAccessory(
                activity = activity,
                state = state,
                statusBarPaddingPx = statusBarPx,
                showTabStrip = tabStripAtTop,
                showTabGroupBar = tabGroupBarAtTop,
                onOpenTabGroup = openTabGroup,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }

        if (chromeVisible && state.addressBarPosition == AddressBarPosition.TOP && (!tabStripAtTop || !tabGroupBarAtTop)) {
            BottomTabBarsAccessory(
                activity = activity,
                state = state,
                navBarPaddingPx = navBarPx,
                showTabStrip = !tabStripAtTop,
                showTabGroupBar = !tabGroupBarAtTop,
                onOpenTabGroup = openTabGroup,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }

    if (LocalGlassStyle.current != null && (barGlass == null || !topBarShown)) {
        StatusBarStrip(state, statusBarPx, barGlass.takeIf { chromeVisible })
    }

    FindBar(activity, state, tabSwitcherOpen)

    TranslateBar(
        request = state.translateBarRequest,
        visible = !state.isFullscreen && !state.searchOverlayOpen && !tabSwitcherOpen,
        activeTabId = state.activeTabId,
        onTranslate = { view, from, to -> activity.translatePage(view, from, to) },
        onRestore = { view -> activity.restoreTranslatedPage(view) },
        onOpenSettings = { activity.openTranslationSettings() },
        onDismiss = { state.translateBarRequest = null },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(
                top = with(density) { state.contentPaddingTopPx.toDp() } + 8.dp,
                start = 12.dp,
                end = 12.dp
            )
    )
}

@Composable
private fun BoxScope.StatusBarStrip(state: MainUiState, heightPx: Int, glass: GlassStyle?) {
    if (state.isFullscreen || heightPx <= 0) return
    val themeColor = state.framelessThemeColor
    val strip = Modifier
        .align(Alignment.TopStart)
        .fillMaxWidth()
        .height(with(LocalDensity.current) { heightPx.toDp() })
    Box(if (themeColor != null) strip.background(Color(themeColor)) else strip.barSurface(glass))
}

private fun Modifier.belowStatusBar(state: MainUiState, statusBarPx: Int): Modifier = drawWithContent {
    val hidden = state.topBarFraction * (state.topBarFullHeightPx - state.statusBarInsetPx)
    clipRect(top = statusBarPx + hidden) { this@drawWithContent.drawContent() }
}

@Composable
private fun TopToolbar(
    activity: MainActivity,
    state: MainUiState,
    statusBarPaddingPx: Int,
    onTabCountClick: () -> Unit,
    onOpenTabGroup: (String) -> Unit,
    showTabStrip: Boolean,
    showTabGroupBar: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = glassStyleFor(GlassSurface.ADDRESS_BAR)
    val density = LocalDensity.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val contentBarHeight = (state.topBarFullHeightPx - state.statusBarInsetPx).toFloat()
                translationY = -state.topBarFraction * contentBarHeight
            }
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (h > 0 && state.topBarFullHeightPx != h) {
                    state.topBarFullHeightPx = h
                    activity.swipeRefreshView.setProgressViewOffset(false, h + 4, h + 72)
                    activity.updateMainContentInsets()
                }
            }
            .barSurface(glass)
            .then(if (glass == null) Modifier else Modifier.belowStatusBar(state, statusBarPaddingPx))
            .padding(top = with(density) { statusBarPaddingPx.toDp() })
    ) {
        if (showTabStrip) TabStripSlot(activity, state, onOpenTabGroup)
        AddressBarRow(
            activity = activity,
            isIncognito = state.isIncognito,
            addressBarText = state.addressBarTextTop,
            isSecure = state.addressBarSecureTop,
            tabCountText = state.tabCountText,
            isMediaCaptureEnabled = state.isMediaCaptureEnabled,
            activeTabId = state.activeTabId,
            onAddressBarClick = { activity.openSearchOverlay(isBottom = false) },
            onTabCountClick = onTabCountClick,
            onMediaCaptureClick = { activity.mountMediaCaptureDialog() },
            showHomeButton = state.showHomeButton,
            stripUrlScheme = state.stripUrlScheme,
            onHomeClick = { activity.navGoHome() },
            onSwipeTabChange = { direction -> activity.onSwipeTabChange(direction) },
            onSiteInfoClick = { if (!activity.openSiteInfo()) activity.openSearchOverlay(isBottom = false) },
            openTabsSwipeDirection = 1
        )
        if (showTabGroupBar) TabGroupBarSlot(activity, state, onOpenTabGroup)
        PageLoadProgress(state)
    }
}

private fun resolveTabBarAtTop(position: String, addressBarPosition: AddressBarPosition): Boolean =
    when (TabBarPlacement.normalize(position)) {
        TabBarPlacement.TOP -> true
        TabBarPlacement.BOTTOM -> false
        else -> addressBarPosition != AddressBarPosition.BOTTOM
    }

@Composable
private fun TopTabBarsAccessory(
    activity: MainActivity,
    state: MainUiState,
    statusBarPaddingPx: Int,
    showTabStrip: Boolean,
    showTabGroupBar: Boolean,
    onOpenTabGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = glassStyleFor(GlassSurface.ADDRESS_BAR)
    val density = LocalDensity.current
    DisposableEffect(Unit) {
        onDispose {
            state.topBarFullHeightPx = 0
            activity.updateMainContentInsets()
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val contentBarHeight = (state.topBarFullHeightPx - state.statusBarInsetPx).toFloat()
                translationY = -state.topBarFraction * contentBarHeight
            }
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (state.topBarFullHeightPx != h) {
                    state.topBarFullHeightPx = h
                    activity.swipeRefreshView.setProgressViewOffset(false, h + 4, h + 72)
                    activity.updateMainContentInsets()
                }
            }
            .barSurface(glass)
            .then(if (glass == null) Modifier else Modifier.belowStatusBar(state, statusBarPaddingPx))
            .padding(top = with(density) { statusBarPaddingPx.toDp() })
    ) {
        if (showTabStrip) TabStripSlot(activity, state, onOpenTabGroup)
        if (showTabGroupBar) TabGroupBarSlot(activity, state, onOpenTabGroup)
    }
}

@Composable
private fun BottomTabBarsAccessory(
    activity: MainActivity,
    state: MainUiState,
    navBarPaddingPx: Int,
    showTabStrip: Boolean,
    showTabGroupBar: Boolean,
    onOpenTabGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    DisposableEffect(Unit) {
        onDispose {
            state.bottomBarFullHeightPx = 0
            activity.updateMainContentInsets()
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = state.bottomBarFraction * state.bottomBarFullHeightPx }
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (state.bottomBarFullHeightPx != h) {
                    state.bottomBarFullHeightPx = h
                    activity.updateMainContentInsets()
                }
            }
            .barSurface()
            .padding(bottom = with(density) { navBarPaddingPx.toDp() })
    ) {
        if (showTabGroupBar) TabGroupBarSlot(activity, state, onOpenTabGroup)
        if (showTabStrip) TabStripSlot(activity, state, onOpenTabGroup)
    }
}

@Composable
private fun TabStripSlot(activity: MainActivity, state: MainUiState, onOpenTabGroup: (String) -> Unit) {
    val strip = state.tabStrip
    AnimatedVisibility(
        visible = strip != null,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(200))
    ) {
        val lastStrip = remember { mutableStateOf(strip) }
        if (strip != null) lastStrip.value = strip
        lastStrip.value?.let { shown ->
            TabStrip(
                state = shown,
                onSelectTab = { id -> activity.focusTabById(id) },
                onCloseTab = { id -> activity.closeTabFromStrip(id) },
                onCloseOtherTabs = { id -> activity.closeOtherTabsFromStrip(id) },
                onNewTab = { activity.openNewTabFromStrip() },
                onNewTabInGroup = { groupId -> activity.openNewTabInGroup(groupId) },
                onAddToNewGroup = { id -> state.tabStripNewGroupTabId = id },
                onRemoveFromGroup = { id -> activity.removeTabFromGroup(id) },
                onToggleGroup = { groupId -> activity.toggleTabGroupCollapsed(groupId) },
                onOpenGroup = onOpenTabGroup,
                onTogglePinTab = { id ->
                    val pinned = shown.tabs.firstOrNull { it.id == id }?.isPinned == true
                    activity.setTabsPinned(listOf(id), !pinned)
                }
            )
        }
    }
}

@Composable
private fun TabGroupBarSlot(activity: MainActivity, state: MainUiState, onOpenTabGroup: (String) -> Unit) {
    val bar = state.tabGroupBar
    AnimatedVisibility(
        visible = bar != null,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(200))
    ) {
        val lastBar = remember { mutableStateOf(bar) }
        if (bar != null) lastBar.value = bar
        lastBar.value?.let { shown ->
            TabGroupBar(
                state = shown,
                onSelectTab = { id -> activity.focusTabById(id) },
                onNewTab = { activity.openNewTabInGroup(shown.group.id) },
                onOpenGroup = { onOpenTabGroup(shown.group.id) }
            )
        }
    }
}

@Composable
private fun PageLoadProgress(state: MainUiState) {
    val colors = LocalClintColors.current
    val trackColor = if (LocalInsideGlass.current) Color.Transparent else colors.surface
    Box(modifier = Modifier.fillMaxWidth().height(4.dp)) {
        if (state.isPageLoading) {
            val shownProgress by animateFloatAsState(
                targetValue = maxOf(state.pageLoadProgress, 20) / 100f,
                animationSpec = tween(250),
                label = "pageLoadProgress"
            )
            if (state.toolbarLayout.progressStyle == PROGRESS_SQUIGGLE) {
                SquigglyProgress(
                    progress = shownProgress,
                    color = colors.primary,
                    trackColor = trackColor,
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                )
            } else {
                LinearProgressIndicator(
                    progress = { shownProgress },
                    color = colors.primary,
                    trackColor = trackColor,
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomToolbar(
    activity: MainActivity,
    state: MainUiState,
    bottomPaddingPx: Int,
    onTabCountClick: () -> Unit,
    onOpenTabGroup: (String) -> Unit,
    showTabStrip: Boolean,
    showTabGroupBar: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = state.bottomBarFraction * state.bottomBarFullHeightPx }
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (h > 0 && state.bottomBarFullHeightPx != h) {
                    state.bottomBarFullHeightPx = h
                    activity.updateMainContentInsets()
                }
            }
            .barSurface()
            .padding(bottom = with(density) { bottomPaddingPx.toDp() })
    ) {
        PageLoadProgress(state)
        if (showTabGroupBar) TabGroupBarSlot(activity, state, onOpenTabGroup)
        if (showTabStrip) TabStripSlot(activity, state, onOpenTabGroup)
        AddressBarRow(
            activity = activity,
            isIncognito = state.isIncognito,
            addressBarText = state.addressBarTextBottom,
            isSecure = state.addressBarSecureBottom,
            tabCountText = state.tabCountText,
            isMediaCaptureEnabled = state.isMediaCaptureEnabled,
            activeTabId = state.activeTabId,
            onAddressBarClick = { activity.openSearchOverlay(isBottom = true) },
            onTabCountClick = onTabCountClick,
            onMediaCaptureClick = { activity.mountMediaCaptureDialog() },
            showHomeButton = state.showHomeButton,
            homeButtonOnRight = state.homeButtonOnRight,
            stripUrlScheme = state.stripUrlScheme,
            onHomeClick = { activity.navGoHome() },
            onSwipeTabChange = { direction -> activity.onSwipeTabChange(direction) },
            onSiteInfoClick = { if (!activity.openSiteInfo()) activity.openSearchOverlay(isBottom = true) },
            openTabsSwipeDirection = -1,
            isBottomBar = true
        )
        if (state.toolbarLayout.showInBottomPosition) BottomNavButtons(activity, state, 0, onTabCountClick)
    }
}

@Composable
private fun BottomNavBar(
    activity: MainActivity,
    state: MainUiState,
    navBarPaddingPx: Int,
    onTabCountClick: () -> Unit,
    showTabStrip: Boolean,
    showTabGroupBar: Boolean,
    onOpenTabGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = state.bottomBarFraction * state.bottomBarFullHeightPx }
            .onGloballyPositioned { coordinates ->
                val h = coordinates.size.height
                if (h > 0 && state.bottomBarFullHeightPx != h) {
                    state.bottomBarFullHeightPx = h
                    activity.updateMainContentInsets()
                }
            }
            .barSurface()
    ) {
        if (showTabGroupBar) TabGroupBarSlot(activity, state, onOpenTabGroup)
        if (showTabStrip) TabStripSlot(activity, state, onOpenTabGroup)
        BottomNavButtons(activity, state, navBarPaddingPx, onTabCountClick)
    }
}

internal fun bottomNavHeight(compact: Boolean, labelHeight: Dp, bottomInset: Dp): Dp {
    val buttonHeight = if (compact) 48.dp else 52.dp
    return buttonHeight + labelHeight + bottomInset
}

@Composable
private fun BottomNavButtons(activity: MainActivity, state: MainUiState, navBarPaddingPx: Int, onTabCountClick: () -> Unit) {
    val density = LocalDensity.current
    val colors = LocalClintColors.current
    val layout = state.toolbarLayout
    val bottomInset = with(density) { navBarPaddingPx.toDp() }
    val labelHeight = if (layout.showLabels) with(density) { 12.sp.toDp() } else 0.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(bottomNavHeight(layout.compact, labelHeight, bottomInset))
            .padding(bottom = bottomInset),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        layout.bottomActions.forEach { action ->
            val label = stringResource(action.titleRes())
            if (action == BottomBarAction.MENU) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    MenuTriggerButton(activity)
                }
            } else {
                val longPressTarget = layout.longPress[action]
                NavButton(
                    label = label,
                    enabled = bottomActionEnabled(action, state),
                    showLabel = layout.showLabels,
                    onLongClick = longPressTarget?.let { target -> { performBottomAction(activity, state, target, onTabCountClick) } },
                    onClick = { performBottomAction(activity, state, action, onTabCountClick) }
                ) {
                    if (action == BottomBarAction.TABS) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 26.dp, minHeight = 24.dp)
                                .border(2.dp, colors.primary, RoundedCornerShape(5.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.tabCountText,
                                color = colors.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Icon(
                            imageVector = bottomActionIcon(action, state),
                            contentDescription = label,
                            tint = colors.iconTint
                        )
                    }
                }
            }
        }
    }
}

private fun bottomActionEnabled(action: BottomBarAction, state: MainUiState): Boolean = when (action) {
    BottomBarAction.BACK -> state.canGoBack
    BottomBarAction.FORWARD -> state.canGoForward
    BottomBarAction.BOOKMARK -> state.hasActiveUrl
    BottomBarAction.SHARE, BottomBarAction.FIND_IN_PAGE -> state.hasActiveUrl && !state.isHomePage
    else -> true
}

private fun bottomActionIcon(action: BottomBarAction, state: MainUiState): ImageVector = when (action) {
    BottomBarAction.RELOAD -> if (state.isPageLoading) Icons.Filled.Close else Icons.Filled.Refresh
    BottomBarAction.BOOKMARK -> if (state.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder
    else -> action.icon()
}

private fun performBottomAction(activity: MainActivity, state: MainUiState, action: BottomBarAction, onTabCountClick: () -> Unit) {
    when (action) {
        BottomBarAction.BACK -> activity.navGoBack()
        BottomBarAction.FORWARD -> activity.navGoForward()
        BottomBarAction.HOME -> activity.navGoHome()
        BottomBarAction.RELOAD -> activity.navRefreshOrStop()
        BottomBarAction.BOOKMARK -> activity.navToggleBookmark()
        BottomBarAction.SHARE -> activity.onMenuShare()
        BottomBarAction.NEW_TAB -> if (state.isIncognito) activity.onNewIncognitoTab() else activity.onNewTab()
        BottomBarAction.TABS -> onTabCountClick()
        BottomBarAction.DOWNLOADS -> activity.onMenuDownloads()
        BottomBarAction.HISTORY -> activity.onMenuHistory()
        BottomBarAction.FIND_IN_PAGE -> activity.openFind()
        BottomBarAction.MENU -> Unit
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.NavButton(
    label: String,
    enabled: Boolean,
    showLabel: Boolean,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
    glyph: @Composable () -> Unit
) {
    val colors = LocalClintColors.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
                onLongClick = onLongClick?.let { action ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(if (enabled) 1.0f else 0.38f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) { glyph() }
            if (showLabel) {
                Text(
                    text = label,
                    color = colors.iconTint,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun engineDisplayName(engine: String, customName: String): String = when {
    isCustomEngineKey(engine) -> customName.ifBlank { stringResource(R.string.engine_custom) }
    else -> stringResource((BuiltInSearchEngine.of(engine) ?: BuiltInSearchEngine.DEFAULT).titleRes)
}
