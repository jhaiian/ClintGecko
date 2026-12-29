package com.jhaiian.clint.settings.browser
import com.jhaiian.clint.browser.BuiltInSearchEngine
import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.tabs.InactiveTabsPolicy

import com.jhaiian.clint.ui.ClintSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.SameAsNormalMode
import com.jhaiian.clint.browser.customSearchEngineFor

@Composable
fun BrowserSettingsScreen(
    state: BrowserSettingsUiState,
    onHomepageRowClicked: () -> Unit,
    onSuggestionsRowClicked: () -> Unit,
    onDeleteInactiveTabsConfirmed: (String) -> Unit,
    onOpenTabsNextToCurrentRowClicked: () -> Unit,
    onSearchEngineConfirmed: (String) -> Unit,
    onSearchSuggestionsApiConfirmed: (String) -> Unit,
    onIncognitoSearchEngineConfirmed: (String) -> Unit,
    onIncognitoSearchSuggestionsApiConfirmed: (String) -> Unit,
    onJavascriptRowClicked: () -> Unit,
    onBackgroundPlaybackRowClicked: () -> Unit,
    onVideoPlayerRowClicked: () -> Unit,
    onAboutConfigRowClicked: () -> Unit,
    onShortcutManagerRowClicked: () -> Unit,
    onWebsiteBlockerRowClicked: () -> Unit,
    onIncognitoSearchHistoryRowClicked: () -> Unit,
    onRememberBrowsingModeRowClicked: () -> Unit,
    onProfilesRowClicked: () -> Unit,
    onExtensionsRowClicked: () -> Unit,
    onTranslationsRowClicked: () -> Unit,
    onFindInPageRowClicked: () -> Unit,
    onBookmarksRowClicked: () -> Unit
) {
    SettingsScreenScaffold(
        overlay = {
            if (state.deleteInactiveTabsDialogOpen) {
                InactiveTabsDialog(
                    current = state.deleteInactiveTabs,
                    onConfirm = onDeleteInactiveTabsConfirmed,
                    onDismiss = { state.deleteInactiveTabsDialogOpen = false }
                )
            }
            if (state.searchEngineDialogOpen) {
                SearchEngineDialog(
                    current = state.searchEngine,
                    onConfirm = onSearchEngineConfirmed,
                    onDismiss = { state.searchEngineDialogOpen = false }
                )
            }
            if (state.searchSuggestionsApiDialogOpen) {
                SearchSuggestionsApiDialog(
                    current = state.searchSuggestionsApi,
                    onConfirm = onSearchSuggestionsApiConfirmed,
                    onDismiss = { state.searchSuggestionsApiDialogOpen = false }
                )
            }
            if (state.incognitoSearchEngineDialogOpen) {
                SearchEngineDialog(
                    current = state.incognitoSearchEngine,
                    onConfirm = onIncognitoSearchEngineConfirmed,
                    onDismiss = { state.incognitoSearchEngineDialogOpen = false },
                    titleRes = R.string.incognito_search_engine_title,
                    showSameAsNormal = true
                )
            }
            if (state.incognitoSearchSuggestionsApiDialogOpen) {
                SearchSuggestionsApiDialog(
                    current = state.incognitoSearchSuggestionsApi,
                    onConfirm = onIncognitoSearchSuggestionsApiConfirmed,
                    onDismiss = { state.incognitoSearchSuggestionsApiDialogOpen = false },
                    titleRes = R.string.incognito_search_suggestions_api_title,
                    showSameAsNormal = true
                )
            }
        }
    ) {
        SettingsGroup(BrowserSettings.SEARCH) {
            SettingsRow(
                BrowserSettings.SEARCH_ENGINE,
                onClick = { state.searchEngineDialogOpen = true },
                summary = engineSummaryText(state.searchEngine)
            )
            SettingsRow(
                BrowserSettings.SEARCH_SUGGESTIONS_API,
                onClick = { state.searchSuggestionsApiDialogOpen = true },
                summary = if (state.searchSuggestionsApi == "off") stringResource(R.string.suggestions_api_off) else engineSummaryText(state.searchSuggestionsApi)
            )
            SettingsRow(BrowserSettings.SUGGESTIONS, onClick = onSuggestionsRowClicked)
        }

        SettingsGroup(BrowserSettings.HOMEPAGE_SECTION) {
            SettingsRow(BrowserSettings.HOMEPAGE, onClick = onHomepageRowClicked)
        }

        SettingsGroup(BrowserSettings.TABS) {
            SettingsRow(
                BrowserSettings.DELETE_INACTIVE_TABS,
                onClick = { state.deleteInactiveTabsDialogOpen = true },
                summary = deleteInactiveTabsSummaryText(state.deleteInactiveTabs)
            )
            SettingsRow(
                BrowserSettings.OPEN_TABS_NEXT_TO_CURRENT,
                onClick = onOpenTabsNextToCurrentRowClicked,
                trailing = { ClintSwitch(checked = state.openTabsNextToCurrent) }
            )
        }

        SettingsGroup(BrowserSettings.WEB_CONTENT) {
            SettingsRow(
                BrowserSettings.JAVASCRIPT,
                onClick = onJavascriptRowClicked,
                trailing = { ClintSwitch(checked = state.javascriptEnabled) }
            )
            SettingsRow(
                BrowserSettings.BACKGROUND_PLAYBACK,
                onClick = onBackgroundPlaybackRowClicked,
                trailing = { ClintSwitch(checked = state.backgroundPlayback) }
            )
            SettingsRow(BrowserSettings.VIDEO_PLAYER, onClick = onVideoPlayerRowClicked)
        }

        SettingsGroup(BrowserSettings.TOOLS) {
            SettingsRow(BrowserSettings.BOOKMARKS, onClick = onBookmarksRowClicked)
            SettingsRow(BrowserSettings.TRANSLATIONS, onClick = onTranslationsRowClicked)
            SettingsRow(BrowserSettings.FIND_IN_PAGE, onClick = onFindInPageRowClicked)
            SettingsRow(BrowserSettings.EXTENSIONS, onClick = onExtensionsRowClicked)
            SettingsRow(BrowserSettings.PROFILES, onClick = onProfilesRowClicked)
            SettingsRow(BrowserSettings.SHORTCUT_MANAGER, onClick = onShortcutManagerRowClicked)
        }

        SettingsGroup(BrowserSettings.PROTECTION) {
            SettingsRow(BrowserSettings.WEBSITE_BLOCKER, onClick = onWebsiteBlockerRowClicked)
        }

        SettingsGroup(BrowserSettings.INCOGNITO) {
            SettingsRow(
                BrowserSettings.INCOGNITO_SEARCH_ENGINE,
                onClick = { state.incognitoSearchEngineDialogOpen = true },
                summary = if (state.incognitoSearchEngine == SameAsNormalMode) {
                    stringResource(R.string.search_same_as_normal_summary, engineSummaryText(state.searchEngine))
                } else {
                    engineSummaryText(state.incognitoSearchEngine)
                }
            )
            SettingsRow(
                BrowserSettings.INCOGNITO_SEARCH_SUGGESTIONS_API,
                onClick = { state.incognitoSearchSuggestionsApiDialogOpen = true },
                summary = when (state.incognitoSearchSuggestionsApi) {
                    SameAsNormalMode -> stringResource(
                        R.string.search_same_as_normal_summary,
                        if (state.searchSuggestionsApi == "off") stringResource(R.string.suggestions_api_off) else engineSummaryText(state.searchSuggestionsApi)
                    )
                    "off" -> stringResource(R.string.suggestions_api_off)
                    else -> engineSummaryText(state.incognitoSearchSuggestionsApi)
                }
            )
            SettingsRow(
                BrowserSettings.INCOGNITO_SEARCH_HISTORY,
                onClick = onIncognitoSearchHistoryRowClicked,
                trailing = { ClintSwitch(checked = state.incognitoSearchHistory) }
            )
            SettingsRow(
                BrowserSettings.REMEMBER_BROWSING_MODE,
                onClick = onRememberBrowsingModeRowClicked,
                trailing = { ClintSwitch(checked = state.rememberBrowsingMode) }
            )
        }

        SettingsGroup(BrowserSettings.ADVANCED) {
            SettingsRow(
                BrowserSettings.ABOUT_CONFIG,
                onClick = onAboutConfigRowClicked,
                trailing = { ClintSwitch(checked = state.aboutConfigEnabled) }
            )
        }
    }
}

@Composable
private fun engineSummaryText(engine: String): String {
    val context = LocalContext.current
    BuiltInSearchEngine.of(engine)?.let { return stringResource(it.titleRes) }
    return customSearchEngineFor(PreferenceManager.getDefaultSharedPreferences(context), engine)?.name
        ?: stringResource(BuiltInSearchEngine.DEFAULT.titleRes)
}

@Composable
private fun deleteInactiveTabsSummaryText(value: String): String = when (value) {
    InactiveTabsPolicy.AFTER_1_DAY -> stringResource(R.string.delete_inactive_tabs_summary_1_day)
    InactiveTabsPolicy.AFTER_1_WEEK -> stringResource(R.string.delete_inactive_tabs_summary_1_week)
    InactiveTabsPolicy.AFTER_1_MONTH -> stringResource(R.string.delete_inactive_tabs_summary_1_month)
    else -> stringResource(R.string.delete_inactive_tabs_summary_never)
}
