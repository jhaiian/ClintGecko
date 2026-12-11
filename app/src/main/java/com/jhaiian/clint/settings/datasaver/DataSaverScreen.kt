package com.jhaiian.clint.settings.datasaver
import com.jhaiian.clint.settings.common.SettingsGroup

import com.jhaiian.clint.ui.ClintSwitch
import androidx.compose.runtime.Composable
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.BoolPref

@Composable
fun DataSaverScreen(
    state: DataSaverUiState,
    onToggle: (BoolPref) -> Unit
) {
    val colors = LocalClintColors.current

    SettingsScreenScaffold {
        SettingsGroup(DataSaverSettings.DATA_SAVER) {
            SettingsRow(
                DataSaverSettings.ENABLED,
                onClick = { onToggle(DataSaverMode.ENABLED) },
                trailing = { ClintSwitch(checked = state[DataSaverMode.ENABLED]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.METERED_ONLY,
                onClick = { onToggle(DataSaverMode.METERED_ONLY) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.METERED_ONLY]) }
            )
        }
        SettingsGroup(DataSaverSettings.MEDIA) {
            SettingsRow(
                DataSaverSettings.DISABLE_IMAGES,
                onClick = { onToggle(DataSaverMode.DISABLE_IMAGES) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.DISABLE_IMAGES]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.BLOCK_VIDEO,
                onClick = { onToggle(DataSaverMode.BLOCK_VIDEO) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.BLOCK_VIDEO]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.DISABLE_AUTOPLAY,
                onClick = { onToggle(DataSaverMode.DISABLE_AUTOPLAY) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.DISABLE_AUTOPLAY]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.BLOCK_PRELOAD,
                onClick = { onToggle(DataSaverMode.BLOCK_PRELOAD) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.BLOCK_PRELOAD]) }
            )
        }
        SettingsGroup(DataSaverSettings.LOADING) {
            SettingsRow(
                DataSaverSettings.BLOCK_FONTS,
                onClick = { onToggle(DataSaverMode.BLOCK_FONTS) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.BLOCK_FONTS]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.BLOCK_FRAMES,
                onClick = { onToggle(DataSaverMode.BLOCK_FRAMES) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.BLOCK_FRAMES]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.BLOCK_SCRIPTS,
                onClick = { onToggle(DataSaverMode.BLOCK_SCRIPTS) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.BLOCK_SCRIPTS]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.BLOCK_CSS,
                onClick = { onToggle(DataSaverMode.BLOCK_CSS) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.BLOCK_CSS]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.CACHE_FIRST,
                onClick = { onToggle(DataSaverMode.CACHE_FIRST) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.CACHE_FIRST]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.SEND_HEADER,
                onClick = { onToggle(DataSaverMode.SEND_HEADER) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.SEND_HEADER]) }
            )
        }
        SettingsGroup(DataSaverSettings.BROWSER) {
            SettingsRow(
                DataSaverSettings.DISABLE_SUGGESTIONS,
                onClick = { onToggle(DataSaverMode.DISABLE_SUGGESTIONS) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.DISABLE_SUGGESTIONS]) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                DataSaverSettings.DISABLE_FAVICONS,
                onClick = { onToggle(DataSaverMode.DISABLE_FAVICONS) },
                enabled = state[DataSaverMode.ENABLED],
                trailing = { ClintSwitch(checked = state[DataSaverMode.DISABLE_FAVICONS]) }
            )
        }
    }
}
