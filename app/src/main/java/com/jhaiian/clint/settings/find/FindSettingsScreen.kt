package com.jhaiian.clint.settings.find

import com.jhaiian.clint.settings.common.SettingsGroup
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.find.PREF_FIND_ADDRESS_BAR_SUGGESTION
import com.jhaiian.clint.browser.find.PREF_FIND_BAR_TOP
import com.jhaiian.clint.browser.find.PREF_FIND_DIM_PAGE
import com.jhaiian.clint.browser.find.PREF_FIND_RECENT
import com.jhaiian.clint.browser.find.PREF_FIND_REMEMBER_OPTIONS
import com.jhaiian.clint.browser.find.PREF_FIND_SAVE_RECENT
import com.jhaiian.clint.browser.find.PREF_FIND_SCROLL_MARKERS
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
fun FindSettingsPane(activity: SettingsActivity) {
    val colors = LocalClintColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var barTop by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_BAR_TOP, false)) }
    var dimPage by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_DIM_PAGE, false)) }
    var scrollMarkers by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_SCROLL_MARKERS, true)) }
    var rememberOptions by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_REMEMBER_OPTIONS, true)) }
    var addressBarSuggestion by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_ADDRESS_BAR_SUGGESTION, true)) }
    var saveRecent by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_SAVE_RECENT, true)) }
    val clearedMessage = stringResource(R.string.find_recent_cleared)

    SettingsScreenScaffold {
        SettingsGroup(FindSettings.BAR) {
            SettingsRow(
                FindSettings.BAR_TOP,
                onClick = {
                    barTop = !barTop
                    prefs.edit().putBoolean(PREF_FIND_BAR_TOP, barTop).apply()
                },
                trailing = { ClintSwitch(checked = barTop) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                FindSettings.DIM_PAGE,
                onClick = {
                    dimPage = !dimPage
                    prefs.edit().putBoolean(PREF_FIND_DIM_PAGE, dimPage).apply()
                },
                trailing = { ClintSwitch(checked = dimPage) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                FindSettings.SCROLL_MARKERS,
                onClick = {
                    scrollMarkers = !scrollMarkers
                    prefs.edit().putBoolean(PREF_FIND_SCROLL_MARKERS, scrollMarkers).apply()
                },
                trailing = { ClintSwitch(checked = scrollMarkers) }
            )
        }

        SettingsGroup(FindSettings.SEARCH) {
            SettingsRow(
                FindSettings.REMEMBER_OPTIONS,
                onClick = {
                    rememberOptions = !rememberOptions
                    prefs.edit().putBoolean(PREF_FIND_REMEMBER_OPTIONS, rememberOptions).apply()
                },
                trailing = { ClintSwitch(checked = rememberOptions) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                FindSettings.ADDRESS_BAR,
                onClick = {
                    addressBarSuggestion = !addressBarSuggestion
                    prefs.edit().putBoolean(PREF_FIND_ADDRESS_BAR_SUGGESTION, addressBarSuggestion).apply()
                },
                trailing = { ClintSwitch(checked = addressBarSuggestion) }
            )
        }

        SettingsGroup(FindSettings.HISTORY) {
            SettingsRow(
                FindSettings.SAVE_RECENT,
                onClick = {
                    saveRecent = !saveRecent
                    prefs.edit().putBoolean(PREF_FIND_SAVE_RECENT, saveRecent).apply()
                },
                trailing = { ClintSwitch(checked = saveRecent) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                FindSettings.CLEAR_RECENT,
                onClick = {
                    prefs.edit().remove(PREF_FIND_RECENT).apply()
                    Toast.makeText(activity, clearedMessage, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
