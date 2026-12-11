package com.jhaiian.clint.settings.update
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.settings.common.SettingsGroup

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.jhaiian.clint.ui.ClintSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
private fun BetaEnrolConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    ClintDialog(
        title = stringResource(R.string.beta_enrol_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), color = colors.secondaryText, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                ClintDialogButton(stringResource(R.string.beta_enrol_confirm), onClick = onConfirm)
            }
        }
    ) {
        Text(
            stringResource(R.string.beta_enrol_message),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun UpdateSettingsScreen(
    state: UpdateSettingsUiState,
    onCheckOnLaunchClick: () -> Unit,
    onSkipOnMeteredClick: () -> Unit,
    onCheckForUpdatesClick: () -> Unit,
    onViewChangelogClick: () -> Unit,
    onBetaChannelClick: () -> Unit,
    onBetaConfirm: () -> Unit
) {
    val colors = LocalClintColors.current

    SettingsScreenScaffold(
        overlay = {
            if (state.betaConfirmDialogOpen) {
                BetaEnrolConfirmDialog(
                    onConfirm = onBetaConfirm,
                    onDismiss = { state.betaConfirmDialogOpen = false }
                )
            }
        }
    ) {
        SettingsGroup(UpdateSettings.UPDATES) {
            SettingsRow(
                UpdateSettings.CHECK_ON_LAUNCH,
                onClick = onCheckOnLaunchClick,
                trailing = { ClintSwitch(checked = state.checkOnLaunch) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                UpdateSettings.SKIP_ON_METERED,
                onClick = onSkipOnMeteredClick,
                enabled = state.checkOnLaunch,
                trailing = { ClintSwitch(checked = state.skipOnMetered) }
            )
            RowDivider(colors.divider)
            SettingsRow(UpdateSettings.CHECK_FOR_UPDATES, onClick = onCheckForUpdatesClick)
            RowDivider(colors.divider)
            SettingsRow(UpdateSettings.VIEW_CHANGELOG, onClick = onViewChangelogClick)
        }

        SettingsGroup(UpdateSettings.CHANNEL) {
            SettingsRow(
                UpdateSettings.BETA_CHANNEL,
                onClick = onBetaChannelClick,
                trailing = { ClintSwitch(checked = state.betaChannel) }
            )
        }
    }
}
