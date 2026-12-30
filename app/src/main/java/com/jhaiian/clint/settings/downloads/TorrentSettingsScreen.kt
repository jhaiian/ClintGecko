package com.jhaiian.clint.settings.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.SPEED_LIMIT_UNIT_MB
import com.jhaiian.clint.settings.OnResume
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.settings.browser.HomepageChoiceDialog
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.settings.common.SettingsInfoCard
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.theme.LocalClintColors

private const val MAX_CONCURRENT = 10
private const val NO_SEED_LIMIT = 0
private val SEED_LIMIT_CHOICES = listOf(50, 100, 150, 200, 300, NO_SEED_LIMIT)

@Composable
fun TorrentSettingsPane(activity: SettingsActivity) {
    val state = remember { TorrentSettingsUiState(activity) }
    val colors = LocalClintColors.current
    OnResume { state.refreshSystemAccess() }

    SettingsScreenScaffold(overlay = { TorrentSettingsDialogs(state) }) {
        SettingsInfoCard(stringResource(R.string.torrent_privacy_ip) + "\n\n" + stringResource(R.string.torrent_privacy_dns))

        SettingsGroup(TorrentSettings.GENERAL) {
            SettingsRow(
                TorrentSettings.OPEN_IN_CLINT,
                onClick = { state.openInClint = !state.openInClint },
                trailing = { ClintSwitch(checked = state.openInClint) }
            )
        }

        SettingsGroup(TorrentSettings.NETWORK) {
            SettingsRow(
                TorrentSettings.UNMETERED_ONLY,
                onClick = { state.unmeteredOnly = !state.unmeteredOnly },
                trailing = { ClintSwitch(checked = state.unmeteredOnly) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.VPN_ONLY,
                onClick = { state.vpnOnly = !state.vpnOnly },
                trailing = { ClintSwitch(checked = state.vpnOnly) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.LOCAL_DISCOVERY,
                onClick = state::toggleLocalDiscovery,
                trailing = { ClintSwitch(checked = state.localDiscovery) }
            )
        }

        SettingsGroup(TorrentSettings.CONCURRENT_SECTION) {
            SliderSettingsCard(
                TorrentSettings.CONCURRENT,
                value = state.concurrentTorrents,
                valueRange = 1..MAX_CONCURRENT,
                summary = pluralStringResource(R.plurals.torrent_concurrent_value, state.concurrentTorrents, state.concurrentTorrents),
                colors = colors,
                onValueChange = { state.concurrentTorrents = it }
            )
        }

        SettingsGroup(TorrentSettings.UPLOADING) { UploadRows(state) }
    }
}

@Composable
private fun UploadRows(state: TorrentSettingsUiState) {
    val colors = LocalClintColors.current
    SettingsRow(
        TorrentSettings.KEEP_SEEDING,
        onClick = { state.keepSeeding = !state.keepSeeding },
        trailing = { ClintSwitch(checked = state.keepSeeding) }
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.SEED_LIMIT,
        onClick = { if (state.keepSeeding) state.openDialog = TorrentSettingsDialog.SEED_LIMIT },
        summary = seedLimitLabel(state.seedLimitPercent),
        enabled = state.keepSeeding
    )
    RowDivider(colors.divider)
    val unit = stringResource(if (state.uploadLimitUnit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
    SettingsRow(
        TorrentSettings.UPLOAD_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.UPLOAD_LIMIT },
        summary = if (state.uploadLimitAmount <= 0) {
            stringResource(R.string.download_speed_limit_unlimited)
        } else {
            stringResource(R.string.download_speed_limit_value, state.uploadLimitAmount, unit)
        }
    )
}

@Composable
private fun seedLimitLabel(percent: Int): String =
    if (percent <= NO_SEED_LIMIT) stringResource(R.string.torrent_seed_limit_none)
    else stringResource(R.string.torrent_seed_limit_value, percent)

@Composable
private fun TorrentSettingsDialogs(state: TorrentSettingsUiState) {
    ConfirmDialogHost(state.permissionDialog, onDismiss = { state.permissionDialog = null })
    when (state.openDialog) {
        TorrentSettingsDialog.SEED_LIMIT -> HomepageChoiceDialog(
            title = stringResource(R.string.torrent_seed_limit_title),
            options = SEED_LIMIT_CHOICES.map { it.toString() to seedLimitLabel(it) },
            current = state.seedLimitPercent.toString(),
            onConfirm = { state.seedLimitPercent = it.toInt(); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.UPLOAD_LIMIT -> SpeedLimitDialog(
            currentAmount = state.uploadLimitAmount,
            currentUnit = state.uploadLimitUnit,
            onConfirm = { amount, unit ->
                state.uploadLimitAmount = amount
                state.uploadLimitUnit = unit
                state.openDialog = null
            },
            onDismiss = { state.openDialog = null }
        )
        null -> {}
    }
}
