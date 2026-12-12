package com.jhaiian.clint.settings.browser

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.settings.common.SettingSpec
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.find.PREF_FIND_ADDRESS_BAR_SUGGESTION
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_BOOKMARK_LIMIT
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_HISTORY_LIMIT
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_ORDER
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_BOOKMARKS
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_ENGINES
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_FAVORITES
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_FILL
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_HEADERS
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_HISTORY
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_PASTE
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_SHOW_TABS
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_STYLE
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_TEXT_SIZE
import com.jhaiian.clint.browser.suggestions.PREF_SUGGESTIONS_URL_MODE
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_BOOKMARK_LIMIT_DEFAULT
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_HISTORY_LIMIT_DEFAULT
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_LIMIT_OPTIONS
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_ORDER_BOOKMARKS
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_ORDER_HISTORY
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_ORDER_MIXED
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_ORDER_WEB
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_STYLE_CARDS
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_STYLE_COMPACT
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_TEXT_DEFAULT
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_TEXT_LARGE
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_TEXT_SMALL
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_URL_DOMAIN
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_URL_FULL
import com.jhaiian.clint.browser.suggestions.SUGGESTIONS_URL_OFF
import com.jhaiian.clint.browser.suggestions.readSuggestionUrlMode
import com.jhaiian.clint.settings.common.SettingsPickerOptionBottomSpacing
import com.jhaiian.clint.settings.common.SettingsPickerOptionContentPadding
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.ui.DefaultChip
import com.jhaiian.clint.ui.SelectableCard
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintRadioButton
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.theme.LocalClintColors

private class SuggestionChoice<T>(val value: T, val label: String, val description: String? = null)

@Composable
fun SuggestionSettingsSection() {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val showHistory = rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_HISTORY, true)
    val showBookmarks = rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_BOOKMARKS, true)

    SettingsGroup(SuggestionRows.DISPLAY) {
        SuggestionChoiceRow(
            spec = SuggestionRows.STYLE,
            initial = prefs.getString(PREF_SUGGESTIONS_STYLE, SUGGESTIONS_STYLE_COMPACT) ?: SUGGESTIONS_STYLE_COMPACT,
            defaultValue = SUGGESTIONS_STYLE_COMPACT,
            choices = listOf(
                SuggestionChoice(SUGGESTIONS_STYLE_COMPACT, stringResource(R.string.suggestions_style_compact), stringResource(R.string.suggestions_style_compact_desc)),
                SuggestionChoice(SUGGESTIONS_STYLE_CARDS, stringResource(R.string.suggestions_style_cards), stringResource(R.string.suggestions_style_cards_desc))
            ),
            onSave = { prefs.edit().putString(PREF_SUGGESTIONS_STYLE, it).apply() }
        )
        SuggestionChoiceRow(
            spec = SuggestionRows.ORDER,
            initial = prefs.getString(PREF_SUGGESTIONS_ORDER, SUGGESTIONS_ORDER_BOOKMARKS) ?: SUGGESTIONS_ORDER_BOOKMARKS,
            defaultValue = SUGGESTIONS_ORDER_BOOKMARKS,
            choices = listOf(
                SuggestionChoice(SUGGESTIONS_ORDER_BOOKMARKS, stringResource(R.string.suggestions_order_bookmarks)),
                SuggestionChoice(SUGGESTIONS_ORDER_HISTORY, stringResource(R.string.suggestions_order_history)),
                SuggestionChoice(SUGGESTIONS_ORDER_WEB, stringResource(R.string.suggestions_order_web)),
                SuggestionChoice(SUGGESTIONS_ORDER_MIXED, stringResource(R.string.suggestions_order_mixed), stringResource(R.string.suggestions_order_mixed_desc))
            ),
            onSave = { prefs.edit().putString(PREF_SUGGESTIONS_ORDER, it).apply() }
        )
        SuggestionChoiceRow(
            spec = SuggestionRows.TEXT_SIZE,
            initial = prefs.getString(PREF_SUGGESTIONS_TEXT_SIZE, SUGGESTIONS_TEXT_DEFAULT) ?: SUGGESTIONS_TEXT_DEFAULT,
            defaultValue = SUGGESTIONS_TEXT_DEFAULT,
            choices = listOf(
                SuggestionChoice(SUGGESTIONS_TEXT_SMALL, stringResource(R.string.suggestions_text_size_small)),
                SuggestionChoice(SUGGESTIONS_TEXT_DEFAULT, stringResource(R.string.suggestions_text_size_default)),
                SuggestionChoice(SUGGESTIONS_TEXT_LARGE, stringResource(R.string.suggestions_text_size_large))
            ),
            onSave = { prefs.edit().putString(PREF_SUGGESTIONS_TEXT_SIZE, it).apply() }
        )
        SuggestionChoiceRow(
            spec = SuggestionRows.URL_MODE,
            initial = readSuggestionUrlMode(prefs),
            defaultValue = SUGGESTIONS_URL_DOMAIN,
            choices = listOf(
                SuggestionChoice(SUGGESTIONS_URL_DOMAIN, stringResource(R.string.suggestions_url_domain), stringResource(R.string.suggestions_url_domain_desc)),
                SuggestionChoice(SUGGESTIONS_URL_FULL, stringResource(R.string.suggestions_url_full), stringResource(R.string.suggestions_url_full_desc)),
                SuggestionChoice(SUGGESTIONS_URL_OFF, stringResource(R.string.suggestions_url_off))
            ),
            onSave = { prefs.edit().putString(PREF_SUGGESTIONS_URL_MODE, it).apply() }
        )
        SuggestionSwitchRow(SuggestionRows.SHOW_HEADERS, rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_HEADERS, true), prefs, PREF_SUGGESTIONS_SHOW_HEADERS)
        SuggestionSwitchRow(SuggestionRows.SHOW_FILL, rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_FILL, true), prefs, PREF_SUGGESTIONS_SHOW_FILL)
    }

    SettingsGroup(SuggestionRows.SOURCES) {
        SuggestionSwitchRow(SuggestionRows.SHOW_BOOKMARKS, showBookmarks, prefs, PREF_SUGGESTIONS_SHOW_BOOKMARKS)
        SuggestionLimitRow(
            spec = SuggestionRows.BOOKMARK_LIMIT,
            prefs = prefs, key = PREF_SUGGESTIONS_BOOKMARK_LIMIT, defaultValue = SUGGESTIONS_BOOKMARK_LIMIT_DEFAULT,
            enabled = showBookmarks.value
        )
        SuggestionSwitchRow(SuggestionRows.SHOW_HISTORY, showHistory, prefs, PREF_SUGGESTIONS_SHOW_HISTORY)
        SuggestionLimitRow(
            spec = SuggestionRows.HISTORY_LIMIT,
            prefs = prefs, key = PREF_SUGGESTIONS_HISTORY_LIMIT, defaultValue = SUGGESTIONS_HISTORY_LIMIT_DEFAULT,
            enabled = showHistory.value
        )
        SuggestionSwitchRow(SuggestionRows.SHOW_TABS, rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_TABS, true), prefs, PREF_SUGGESTIONS_SHOW_TABS)
        SuggestionSwitchRow(SuggestionRows.SHOW_FAVORITES, rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_FAVORITES, true), prefs, PREF_SUGGESTIONS_SHOW_FAVORITES)
        SuggestionSwitchRow(SuggestionRows.SHOW_PASTE, rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_PASTE, true), prefs, PREF_SUGGESTIONS_SHOW_PASTE)
        SuggestionSwitchRow(SuggestionRows.SHOW_FIND, rememberBooleanPref(prefs, PREF_FIND_ADDRESS_BAR_SUGGESTION, true), prefs, PREF_FIND_ADDRESS_BAR_SUGGESTION)
        SuggestionSwitchRow(SuggestionRows.SHOW_ENGINES, rememberBooleanPref(prefs, PREF_SUGGESTIONS_SHOW_ENGINES, true), prefs, PREF_SUGGESTIONS_SHOW_ENGINES)
    }
}

@Composable
private fun rememberBooleanPref(prefs: SharedPreferences, key: String, defaultValue: Boolean): MutableState<Boolean> =
    remember(key) { mutableStateOf(prefs.getBoolean(key, defaultValue)) }

@Composable
private fun SuggestionSwitchRow(
    spec: SettingSpec,
    state: MutableState<Boolean>,
    prefs: SharedPreferences,
    key: String
) {
    SettingsRow(
        spec,
        onClick = {
            state.value = !state.value
            prefs.edit().putBoolean(key, state.value).apply()
        },
        trailing = { ClintSwitch(checked = state.value) }
    )
}

@Composable
private fun SuggestionLimitRow(
    spec: SettingSpec,
    prefs: SharedPreferences,
    key: String,
    defaultValue: Int,
    enabled: Boolean
) {
    val choices = SUGGESTIONS_LIMIT_OPTIONS.map { SuggestionChoice(it, stringResource(R.string.suggestions_limit_value, it)) }
    SuggestionChoiceRow(
        spec = spec,
        initial = prefs.getInt(key, defaultValue),
        defaultValue = defaultValue,
        choices = choices,
        enabled = enabled,
        onSave = { prefs.edit().putInt(key, it).apply() }
    )
}

@Composable
private fun <T> SuggestionChoiceRow(
    spec: SettingSpec,
    initial: T,
    defaultValue: T,
    choices: List<SuggestionChoice<T>>,
    onSave: (T) -> Unit,
    enabled: Boolean = true
) {
    val colors = LocalClintColors.current
    val title = stringResource(spec.title)
    var current by remember { mutableStateOf(initial) }
    var dialogOpen by remember { mutableStateOf(false) }

    SettingsRow(
        spec,
        onClick = { if (enabled) dialogOpen = true },
        summary = choices.firstOrNull { it.value == current }?.label ?: "",
        enabled = enabled
    )

    if (dialogOpen) {
        var selected by remember { mutableStateOf(current) }
        ClintDialog(
            title = title,
            onDismiss = { dialogOpen = false },
            footer = {
                ClintDialogFooter {
                    ClintDialogButton(stringResource(R.string.action_cancel)) { dialogOpen = false }
                    ClintDialogButton(stringResource(R.string.action_ok)) {
                        current = selected
                        onSave(selected)
                        dialogOpen = false
                    }
                }
            }
        ) {
            choices.forEach { choice ->
                val sel = selected == choice.value
                SelectableCard(
                    selected = sel, onClick = { selected = choice.value },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
                ) {
                    ClintRadioButton(selected = sel)
                    Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        Text(choice.label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        if (choice.description != null) {
                            Text(choice.description, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    if (choice.value == defaultValue) DefaultChip(stringResource(R.string.default_label), colors.primary)
                }
            }
        }
    }
}
