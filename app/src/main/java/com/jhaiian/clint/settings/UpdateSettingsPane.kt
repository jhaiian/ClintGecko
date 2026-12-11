package com.jhaiian.clint.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.update.UpdateSettingsScreen
import com.jhaiian.clint.settings.update.UpdateSettingsUiState
import com.jhaiian.clint.ui.DocumentViewer
import com.jhaiian.clint.update.UpdateChecker

private const val PREF_CHECK_UPDATE_ON_LAUNCH = "check_update_on_launch"
private const val PREF_SKIP_UPDATE_ON_METERED = "skip_update_on_metered"
private const val PREF_BETA_CHANNEL = "beta_channel"
private const val DEFAULT_CHECK_UPDATE_ON_LAUNCH = true
private const val DEFAULT_SKIP_UPDATE_ON_METERED = true
private const val DEFAULT_BETA_CHANNEL = false

@Composable
fun UpdateSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val uiState = remember {
        UpdateSettingsUiState(
            initialCheckOnLaunch = prefs.getBoolean(PREF_CHECK_UPDATE_ON_LAUNCH, DEFAULT_CHECK_UPDATE_ON_LAUNCH),
            initialSkipOnMetered = prefs.getBoolean(PREF_SKIP_UPDATE_ON_METERED, DEFAULT_SKIP_UPDATE_ON_METERED),
            initialBetaChannel = prefs.getBoolean(PREF_BETA_CHANNEL, DEFAULT_BETA_CHANNEL)
        )
    }

    fun toggle(prefKey: String, current: Boolean, apply: (Boolean) -> Unit) {
        val newValue = !current
        prefs.edit().putBoolean(prefKey, newValue).apply()
        apply(newValue)
    }

    UpdateSettingsScreen(
        state = uiState,
        onCheckOnLaunchClick = { toggle(PREF_CHECK_UPDATE_ON_LAUNCH, uiState.checkOnLaunch) { uiState.checkOnLaunch = it } },
        onSkipOnMeteredClick = {
            if (uiState.checkOnLaunch) toggle(PREF_SKIP_UPDATE_ON_METERED, uiState.skipOnMetered) { uiState.skipOnMetered = it }
        },
        onCheckForUpdatesClick = { UpdateChecker.check(activity, uiState.betaChannel, silent = false) },
        onViewChangelogClick = {
            DocumentViewer.show(activity, activity.getString(R.string.document_viewer_changelog_title), DocumentViewer.CHANGELOG_URL)
        },
        onBetaChannelClick = {
            if (uiState.betaChannel) {
                toggle(PREF_BETA_CHANNEL, true) { uiState.betaChannel = it }
            } else {
                uiState.betaConfirmDialogOpen = true
            }
        },
        onBetaConfirm = {
            prefs.edit().putBoolean(PREF_BETA_CHANNEL, true).apply()
            uiState.betaChannel = true
            uiState.betaConfirmDialogOpen = false
        }
    )
}
