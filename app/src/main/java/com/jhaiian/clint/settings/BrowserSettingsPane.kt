package com.jhaiian.clint.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.browser.BrowserSettingsScreen
import com.jhaiian.clint.settings.browser.BrowserSettingsUiState
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import kotlinx.coroutines.launch
import com.jhaiian.clint.blocker.WebsiteBlockerActivity
import com.jhaiian.clint.bookmarks.BookmarksActivity
import com.jhaiian.clint.browser.IncognitoSearchEngineKey
import com.jhaiian.clint.browser.IncognitoSearchSuggestionsApiKey
import com.jhaiian.clint.browser.delegates.PREF_OPEN_TABS_NEXT_TO_CURRENT
import com.jhaiian.clint.browser.delegates.PREF_REMEMBER_BROWSING_MODE
import com.jhaiian.clint.browser.incognitoSearchEngineSetting
import com.jhaiian.clint.browser.incognitoSearchSuggestionsApiSetting
import com.jhaiian.clint.browser.migrateLegacyCustomEngines
import com.jhaiian.clint.extensions.ExtensionsActivity
import com.jhaiian.clint.media.MediaPlaybackSettings
import com.jhaiian.clint.profiles.ProfilesActivity
import com.jhaiian.clint.settings.shortcutmanager.ShortcutManagerActivity
import com.jhaiian.clint.tabs.InactiveTabsPolicy
import com.jhaiian.clint.browser.SearchEngineKey
import com.jhaiian.clint.browser.SearchSuggestionsApiKey
import com.jhaiian.clint.browser.searchEngineSetting
import com.jhaiian.clint.browser.searchSuggestionsApiSetting

@Composable
fun BrowserSettingsPane(activity: SettingsActivity, onTranslationsClick: () -> Unit, onFindInPageClick: () -> Unit, onHomepageClick: () -> Unit, onSuggestionsClick: () -> Unit, onVideoPlayerClick: () -> Unit) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity).also { migrateLegacyCustomEngines(it) } }
    val uiState = remember {
        BrowserSettingsUiState(
            initialDeleteInactiveTabs = InactiveTabsPolicy.normalize(prefs.getString(InactiveTabsPolicy.PREF_DELETE_INACTIVE_TABS, null)),
            initialSearchEngine = searchEngineSetting(prefs),
            initialSearchSuggestionsApi = searchSuggestionsApiSetting(prefs),
            initialIncognitoSearchEngine = incognitoSearchEngineSetting(prefs),
            initialIncognitoSearchSuggestionsApi = incognitoSearchSuggestionsApiSetting(prefs),
            initialJavascriptEnabled = prefs.getBoolean("javascript_enabled", true),
            initialIncognitoSearchHistory = prefs.getBoolean("incognito_search_history_enabled", false),
            initialRememberBrowsingMode = prefs.getBoolean(PREF_REMEMBER_BROWSING_MODE, false),
            initialBackgroundPlayback = MediaPlaybackSettings.isBackgroundPlaybackEnabled(activity),
            initialAboutConfigEnabled = prefs.getBoolean("about_config_enabled", false),
            initialOpenTabsNextToCurrent = prefs.getBoolean(PREF_OPEN_TABS_NEXT_TO_CURRENT, false)
        )
    }
    var confirmDialog by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

    OnResume {
        uiState.searchEngine = searchEngineSetting(prefs)
        uiState.searchSuggestionsApi = searchSuggestionsApiSetting(prefs)
        uiState.incognitoSearchEngine = incognitoSearchEngineSetting(prefs)
        uiState.incognitoSearchSuggestionsApi = incognitoSearchSuggestionsApiSetting(prefs)
        uiState.javascriptEnabled = prefs.getBoolean("javascript_enabled", true)
        uiState.incognitoSearchHistory = prefs.getBoolean("incognito_search_history_enabled", false)
        uiState.rememberBrowsingMode = prefs.getBoolean(PREF_REMEMBER_BROWSING_MODE, false)
        uiState.backgroundPlayback = MediaPlaybackSettings.isBackgroundPlaybackEnabled(activity)
        uiState.aboutConfigEnabled = prefs.getBoolean("about_config_enabled", false)
        uiState.openTabsNextToCurrent = prefs.getBoolean(PREF_OPEN_TABS_NEXT_TO_CURRENT, false)
    }

    fun onDeleteInactiveTabsConfirmed(selected: String) {
        prefs.edit().putString(InactiveTabsPolicy.PREF_DELETE_INACTIVE_TABS, selected).apply()
        uiState.deleteInactiveTabs = selected
        uiState.deleteInactiveTabsDialogOpen = false
    }

    fun confirmEngine(engine: String) {
        prefs.edit().putString(SearchEngineKey, engine).apply()
        uiState.searchEngine = engine
    }

    fun onSearchEngineConfirmed(selected: String) {
        val current = uiState.searchEngine
        uiState.searchEngineDialogOpen = false
        if (selected == "google" && current != "google") {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.google_warning_title),
                message = activity.getString(R.string.google_warning_message),
                positiveLabel = activity.getString(R.string.use_google_anyway),
                onPositive = { confirmEngine("google") },
                negativeLabel = activity.getString(R.string.choose_another)
            )
        } else {
            confirmEngine(selected)
        }
    }

    fun confirmSuggestionsApi(api: String) {
        prefs.edit().putString(SearchSuggestionsApiKey, api).apply()
        uiState.searchSuggestionsApi = api
    }

    fun onSearchSuggestionsApiConfirmed(selected: String) {
        val current = uiState.searchSuggestionsApi
        uiState.searchSuggestionsApiDialogOpen = false
        if (selected == "google" && current != "google") {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.google_warning_title),
                message = activity.getString(R.string.suggestions_google_warning_message),
                positiveLabel = activity.getString(R.string.use_google_anyway),
                onPositive = { confirmSuggestionsApi("google") },
                negativeLabel = activity.getString(R.string.choose_another)
            )
        } else {
            confirmSuggestionsApi(selected)
        }
    }

    fun confirmIncognitoEngine(engine: String) {
        prefs.edit().putString(IncognitoSearchEngineKey, engine).apply()
        uiState.incognitoSearchEngine = engine
    }

    fun onIncognitoSearchEngineConfirmed(selected: String) {
        val current = uiState.incognitoSearchEngine
        uiState.incognitoSearchEngineDialogOpen = false
        if (selected == "google" && current != "google") {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.google_warning_title),
                message = activity.getString(R.string.google_warning_message),
                positiveLabel = activity.getString(R.string.use_google_anyway),
                onPositive = { confirmIncognitoEngine("google") },
                negativeLabel = activity.getString(R.string.choose_another)
            )
        } else {
            confirmIncognitoEngine(selected)
        }
    }

    fun confirmIncognitoSuggestionsApi(api: String) {
        prefs.edit().putString(IncognitoSearchSuggestionsApiKey, api).apply()
        uiState.incognitoSearchSuggestionsApi = api
    }

    fun onIncognitoSearchSuggestionsApiConfirmed(selected: String) {
        val current = uiState.incognitoSearchSuggestionsApi
        uiState.incognitoSearchSuggestionsApiDialogOpen = false
        if (selected == "google" && current != "google") {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.google_warning_title),
                message = activity.getString(R.string.suggestions_google_warning_message),
                positiveLabel = activity.getString(R.string.use_google_anyway),
                onPositive = { confirmIncognitoSuggestionsApi("google") },
                negativeLabel = activity.getString(R.string.choose_another)
            )
        } else {
            confirmIncognitoSuggestionsApi(selected)
        }
    }

    fun onJavascriptRowClicked() {
        val current = prefs.getBoolean("javascript_enabled", true)
        if (current) {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.js_warning_title),
                message = activity.getString(R.string.js_warning_message),
                positiveLabel = activity.getString(R.string.action_turn_off_anyway),
                onPositive = {
                    prefs.edit().putBoolean("javascript_enabled", false).apply()
                    uiState.javascriptEnabled = false
                },
                negativeLabel = activity.getString(R.string.action_cancel)
            )
        } else {
            prefs.edit().putBoolean("javascript_enabled", true).apply()
            uiState.javascriptEnabled = true
        }
    }

    fun onBackgroundPlaybackRowClicked() {
        val newValue = !uiState.backgroundPlayback
        prefs.edit().putBoolean(MediaPlaybackSettings.PREF_BACKGROUND_PLAYBACK, newValue).apply()
        uiState.backgroundPlayback = newValue
    }

    fun applyAboutConfig(newValue: Boolean) {
        val previous = !newValue
        prefs.edit().putBoolean("about_config_enabled", newValue).commit()
        uiState.aboutConfigEnabled = newValue
        confirmDialog = ConfirmDialogConfig(
            title = activity.getString(R.string.restart_required_title),
            message = activity.getString(R.string.restart_required_message),
            cancelable = false,
            positiveLabel = activity.getString(R.string.action_later),
            negativeLabel = activity.getString(R.string.action_cancel),
            onNegative = {
                prefs.edit().putBoolean("about_config_enabled", previous).commit()
                uiState.aboutConfigEnabled = previous
            },
            neutralLabel = activity.getString(R.string.restart_required_confirm),
            onNeutral = { activity.restartAppAfterRestore() }
        )
    }

    fun onAboutConfigRowClicked() {
        if (uiState.aboutConfigEnabled) {
            applyAboutConfig(false)
        } else {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.about_config_warning_title),
                message = activity.getString(R.string.about_config_warning_message),
                positiveLabel = activity.getString(R.string.action_enable_anyway),
                onPositive = { applyAboutConfig(true) },
                negativeLabel = activity.getString(R.string.action_cancel)
            )
        }
    }

    fun onIncognitoSearchHistoryRowClicked() {
        val newValue = !uiState.incognitoSearchHistory
        prefs.edit().putBoolean("incognito_search_history_enabled", newValue).apply()
        uiState.incognitoSearchHistory = newValue
    }

    fun onRememberBrowsingModeRowClicked() {
        val newValue = !uiState.rememberBrowsingMode
        prefs.edit().putBoolean(PREF_REMEMBER_BROWSING_MODE, newValue).apply()
        uiState.rememberBrowsingMode = newValue
    }

    fun onOpenTabsNextToCurrentRowClicked() {
        val newValue = !uiState.openTabsNextToCurrent
        prefs.edit().putBoolean(PREF_OPEN_TABS_NEXT_TO_CURRENT, newValue).apply()
        uiState.openTabsNextToCurrent = newValue
    }

    BrowserSettingsScreen(
        state = uiState,
        onHomepageRowClicked = onHomepageClick,
        onSuggestionsRowClicked = onSuggestionsClick,
        onDeleteInactiveTabsConfirmed = ::onDeleteInactiveTabsConfirmed,
        onOpenTabsNextToCurrentRowClicked = ::onOpenTabsNextToCurrentRowClicked,
        onSearchEngineConfirmed = ::onSearchEngineConfirmed,
        onSearchSuggestionsApiConfirmed = ::onSearchSuggestionsApiConfirmed,
        onIncognitoSearchEngineConfirmed = ::onIncognitoSearchEngineConfirmed,
        onIncognitoSearchSuggestionsApiConfirmed = ::onIncognitoSearchSuggestionsApiConfirmed,
        onJavascriptRowClicked = ::onJavascriptRowClicked,
        onBackgroundPlaybackRowClicked = ::onBackgroundPlaybackRowClicked,
        onVideoPlayerRowClicked = onVideoPlayerClick,
        onAboutConfigRowClicked = ::onAboutConfigRowClicked,
        onShortcutManagerRowClicked = {
            activity.startActivity(Intent(activity, ShortcutManagerActivity::class.java))
        },
        onWebsiteBlockerRowClicked = {
            activity.startActivity(Intent(activity, WebsiteBlockerActivity::class.java))
        },
        onIncognitoSearchHistoryRowClicked = ::onIncognitoSearchHistoryRowClicked,
        onRememberBrowsingModeRowClicked = ::onRememberBrowsingModeRowClicked,
        onProfilesRowClicked = {
            activity.startActivity(Intent(activity, ProfilesActivity::class.java))
        },
        onExtensionsRowClicked = {
            ExtensionsActivity.launch(activity)
        },
        onTranslationsRowClicked = onTranslationsClick,
        onFindInPageRowClicked = onFindInPageClick,
        onBookmarksRowClicked = {
            activity.startActivity(Intent(activity, BookmarksActivity::class.java))
        }
    )
    ConfirmDialogHost(confirmDialog) { confirmDialog = null }
}
