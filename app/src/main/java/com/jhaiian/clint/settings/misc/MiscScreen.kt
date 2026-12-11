package com.jhaiian.clint.settings.misc
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.settings.common.SettingsGroup

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
private fun RerunSetupConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    ClintDialog(
        title = stringResource(R.string.rerun_setup_confirm_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), color = colors.secondaryText, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                ClintDialogButton(stringResource(R.string.action_rerun), onClick = onConfirm)
            }
        }
    ) {
        Text(
            stringResource(R.string.rerun_setup_confirm_message),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun MiscScreen(
    state: MiscUiState,
    onDefaultBrowserClick: () -> Unit,
    onRerunSetupClick: () -> Unit,
    onRerunSetupConfirm: () -> Unit
) {
    SettingsScreenScaffold(
        overlay = {
            if (state.rerunSetupConfirmDialogOpen) {
                RerunSetupConfirmDialog(
                    onConfirm = onRerunSetupConfirm,
                    onDismiss = { state.rerunSetupConfirmDialogOpen = false }
                )
            }
        }
    ) {
        SettingsGroup(MiscSettings.APP) {
            SettingsRow(
                MiscSettings.DEFAULT_BROWSER,
                onClick = onDefaultBrowserClick,
                summary = state.defaultBrowserSummary
            )
        }

        SettingsGroup(MiscSettings.SETUP) {
            SettingsRow(MiscSettings.RERUN_SETUP, onClick = onRerunSetupClick)
        }
    }
}
