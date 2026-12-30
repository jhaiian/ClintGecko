package com.jhaiian.clint.settings.performance

import com.jhaiian.clint.settings.common.SettingsGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.webview.PerformancePrefs
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsInfoCard
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
fun PerformanceBoostPane(activity: SettingsActivity) {
    val uiState = remember {
        PerformanceUiState(
            initialReduceBlur = PerformancePrefs.isEnabled(activity, PerformancePrefs.REDUCE_BLUR),
            initialDisableWebGl = PerformancePrefs.isEnabled(activity, PerformancePrefs.DISABLE_WEBGL),
            initialLimitFrameRate = PerformancePrefs.isEnabled(activity, PerformancePrefs.LIMIT_FRAME_RATE),
            initialReduceMotion = PerformancePrefs.isEnabled(activity, PerformancePrefs.REDUCE_MOTION),
            initialStopAnimatedImages = PerformancePrefs.isEnabled(activity, PerformancePrefs.STOP_ANIMATED_IMAGES)
        )
    }
    fun toggle(key: String, current: Boolean, apply: (Boolean) -> Unit) {
        val newValue = !current
        PerformancePrefs.setEnabled(activity, key, newValue)
        apply(newValue)
    }

    PerformanceBoostScreen(
        state = uiState,
        onReduceBlurClick = { toggle(PerformancePrefs.REDUCE_BLUR, uiState.reduceBlur) { uiState.reduceBlur = it } },
        onDisableWebGlClick = { toggle(PerformancePrefs.DISABLE_WEBGL, uiState.disableWebGl) { uiState.disableWebGl = it } },
        onLimitFrameRateClick = { toggle(PerformancePrefs.LIMIT_FRAME_RATE, uiState.limitFrameRate) { uiState.limitFrameRate = it } },
        onReduceMotionClick = { toggle(PerformancePrefs.REDUCE_MOTION, uiState.reduceMotion) { uiState.reduceMotion = it } },
        onStopAnimatedImagesClick = { toggle(PerformancePrefs.STOP_ANIMATED_IMAGES, uiState.stopAnimatedImages) { uiState.stopAnimatedImages = it } }
    )
}

@Composable
fun PerformanceBoostScreen(
    state: PerformanceUiState,
    onReduceBlurClick: () -> Unit,
    onDisableWebGlClick: () -> Unit,
    onLimitFrameRateClick: () -> Unit,
    onReduceMotionClick: () -> Unit,
    onStopAnimatedImagesClick: () -> Unit
) {
    val colors = LocalClintColors.current

    SettingsScreenScaffold {
        SettingsInfoCard(stringResource(R.string.perf_boost_intro))
        SettingsGroup(PerformanceSettings.GRAPHICS) {
            SettingsRow(
                PerformanceSettings.REDUCE_BLUR,
                onClick = onReduceBlurClick,
                trailing = { ClintSwitch(checked = state.reduceBlur) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PerformanceSettings.DISABLE_WEBGL,
                onClick = onDisableWebGlClick,
                trailing = { ClintSwitch(checked = state.disableWebGl) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PerformanceSettings.LIMIT_FRAME_RATE,
                onClick = onLimitFrameRateClick,
                trailing = { ClintSwitch(checked = state.limitFrameRate) }
            )
        }
        SettingsGroup(PerformanceSettings.MOTION) {
            SettingsRow(
                PerformanceSettings.REDUCE_MOTION,
                onClick = onReduceMotionClick,
                trailing = { ClintSwitch(checked = state.reduceMotion) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PerformanceSettings.STOP_ANIMATED_IMAGES,
                onClick = onStopAnimatedImagesClick,
                trailing = { ClintSwitch(checked = state.stopAnimatedImages) }
            )
        }
    }
}
