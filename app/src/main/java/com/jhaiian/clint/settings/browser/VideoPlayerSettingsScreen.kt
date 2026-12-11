package com.jhaiian.clint.settings.browser

import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.settings.common.SettingSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.video.VideoPlayerSettings
import com.jhaiian.clint.browser.video.VideoSeekStyle
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.ClintSwitch

private const val DIALOG_SKIP = "skip"
private const val DIALOG_SEEK = "seek"
private const val DIALOG_HIDE = "hide"
private const val DIALOG_BUTTONS = "buttons"

@Composable
fun VideoPlayerSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var enabled by remember { mutableStateOf(VideoPlayerSettings.isEnabled(activity)) }
    var siteFullscreen by remember { mutableStateOf(VideoPlayerSettings.isSiteFullscreen(activity)) }
    var floatingButton by remember { mutableStateOf(VideoPlayerSettings.isFloatingButton(activity)) }
    var autoPip by remember { mutableStateOf(VideoPlayerSettings.isAutoPip(activity)) }
    var rememberLevels by remember { mutableStateOf(VideoPlayerSettings.isRememberLevels(activity)) }
    var gestures by remember { mutableStateOf(VideoPlayerSettings.isGestures(activity)) }
    var doubleTap by remember { mutableStateOf(VideoPlayerSettings.isDoubleTap(activity)) }
    var holdBoost by remember { mutableStateOf(VideoPlayerSettings.isHoldBoost(activity)) }
    var accentIcons by remember { mutableStateOf(VideoPlayerSettings.isAccentIcons(activity)) }
    var skipSeconds by remember { mutableStateOf(VideoPlayerSettings.skipSeconds(activity)) }
    var hideDelay by remember { mutableStateOf(VideoPlayerSettings.hideDelaySeconds(activity)) }
    var seekStyle by remember { mutableStateOf(VideoPlayerSettings.seekStyle(activity).key) }
    var hiddenButtons by remember { mutableStateOf(VideoPlayerSettings.hiddenButtons(activity)) }
    var dialog by remember { mutableStateOf<String?>(null) }

    fun flip(key: String, current: Boolean, apply: (Boolean) -> Unit) {
        val next = !current
        prefs.edit().putBoolean(key, next).apply()
        apply(next)
    }

    SettingsScreenScaffold(
        overlay = {
            when (dialog) {
                DIALOG_SKIP -> VideoSkipDialog(
                    current = skipSeconds,
                    onConfirm = {
                        prefs.edit().putInt(VideoPlayerSettings.PREF_SKIP_SECONDS, it).apply()
                        skipSeconds = it
                        dialog = null
                    },
                    onDismiss = { dialog = null }
                )
                DIALOG_SEEK -> VideoChoiceDialog(
                    title = stringResource(R.string.video_player_seek_style_title),
                    options = VideoSeekStyle.entries.map { it.key to stringResource(it.label) },
                    defaultKey = VideoSeekStyle.SLIDER.key,
                    current = seekStyle,
                    onConfirm = {
                        prefs.edit().putString(VideoPlayerSettings.PREF_SEEK_STYLE, it).apply()
                        seekStyle = it
                        dialog = null
                    },
                    onDismiss = { dialog = null }
                )
                DIALOG_HIDE -> VideoChoiceDialog(
                    title = stringResource(R.string.video_player_hide_delay_title),
                    options = VideoPlayerSettings.HIDE_DELAY_OPTIONS.map { it.toString() to stringResource(R.string.video_player_skip_value, it) },
                    defaultKey = VideoPlayerSettings.DEFAULT_HIDE_DELAY.toString(),
                    current = hideDelay.toString(),
                    onConfirm = {
                        val seconds = it.toIntOrNull() ?: VideoPlayerSettings.DEFAULT_HIDE_DELAY
                        prefs.edit().putInt(VideoPlayerSettings.PREF_HIDE_DELAY, seconds).apply()
                        hideDelay = seconds
                        dialog = null
                    },
                    onDismiss = { dialog = null }
                )
                DIALOG_BUTTONS -> VideoButtonsDialog(
                    current = hiddenButtons,
                    onConfirm = {
                        prefs.edit().putStringSet(VideoPlayerSettings.PREF_HIDDEN_BUTTONS, it).apply()
                        hiddenButtons = it
                        dialog = null
                    },
                    onDismiss = { dialog = null }
                )
                else -> Unit
            }
        }
    ) {
        SettingsGroup(VideoPlayerRows.PLAYER) {
            VideoToggleRow(VideoPlayerRows.ENABLED, enabled) {
                flip(VideoPlayerSettings.PREF_ENABLED, enabled) { enabled = it }
            }
            if (enabled) {
                VideoToggleRow(VideoPlayerRows.SITE_FULLSCREEN, siteFullscreen) {
                    flip(VideoPlayerSettings.PREF_SITE_FULLSCREEN, siteFullscreen) { siteFullscreen = it }
                }
                VideoToggleRow(VideoPlayerRows.FLOATING_BUTTON, floatingButton) {
                    flip(VideoPlayerSettings.PREF_FLOATING_BUTTON, floatingButton) { floatingButton = it }
                }
                VideoToggleRow(VideoPlayerRows.AUTO_PIP, autoPip) {
                    flip(VideoPlayerSettings.PREF_AUTO_PIP, autoPip) { autoPip = it }
                }
            }
        }
        if (enabled) {
            SettingsGroup(VideoPlayerRows.TOUCH) {
                VideoToggleRow(VideoPlayerRows.GESTURES, gestures) {
                    flip(VideoPlayerSettings.PREF_GESTURES, gestures) { gestures = it }
                }
                VideoToggleRow(VideoPlayerRows.REMEMBER_LEVELS, rememberLevels) {
                    flip(VideoPlayerSettings.PREF_REMEMBER_LEVELS, rememberLevels) { rememberLevels = it }
                }
                VideoToggleRow(VideoPlayerRows.DOUBLE_TAP, doubleTap) {
                    flip(VideoPlayerSettings.PREF_DOUBLE_TAP, doubleTap) { doubleTap = it }
                }
                VideoToggleRow(VideoPlayerRows.HOLD_BOOST, holdBoost) {
                    flip(VideoPlayerSettings.PREF_HOLD_BOOST, holdBoost) { holdBoost = it }
                }
            }
            SettingsGroup(VideoPlayerRows.CONTROLS) {
                SettingsRow(
                    VideoPlayerRows.SEEK_STYLE,
                    onClick = { dialog = DIALOG_SEEK },
                    summary = stringResource(VideoSeekStyle.entries.firstOrNull { it.key == seekStyle }?.label ?: R.string.video_player_seek_slider)
                )
                SettingsRow(VideoPlayerRows.BUTTONS, onClick = { dialog = DIALOG_BUTTONS })
                SettingsRow(
                    VideoPlayerRows.SKIP,
                    onClick = { dialog = DIALOG_SKIP },
                    summary = stringResource(R.string.video_player_skip_value, skipSeconds)
                )
                SettingsRow(
                    VideoPlayerRows.HIDE_DELAY,
                    onClick = { dialog = DIALOG_HIDE },
                    summary = stringResource(R.string.video_player_skip_value, hideDelay)
                )
                VideoToggleRow(VideoPlayerRows.ACCENT_ICONS, accentIcons) {
                    flip(VideoPlayerSettings.PREF_ACCENT_ICONS, accentIcons) { accentIcons = it }
                }
            }
        }
    }
}

@Composable
private fun VideoToggleRow(spec: SettingSpec, checked: Boolean, onClick: () -> Unit) {
    SettingsRow(spec, onClick = onClick, trailing = { ClintSwitch(checked = checked) })
}
