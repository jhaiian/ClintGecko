package com.jhaiian.clint.settings.downloads

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.SPEED_LIMIT_UNIT_MB
import com.jhaiian.clint.downloads.torrent.TorrentTrackerList
import com.jhaiian.clint.downloads.torrent.TorrentTrackers
import com.jhaiian.clint.settings.OnResume
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.settings.browser.HomepageChoiceDialog
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.settings.common.SettingsInfoCard
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatTimeAgo

private const val MAX_CONCURRENT = 10
private const val NO_SEED_LIMIT = 0
private const val TRACKER_LIST_MIN_LINES = 4
private const val TRACKER_LIST_MAX_LINES = 10
private const val LIST_URL_MAX_LINES = 5
private val SEED_LIMIT_CHOICES = listOf(50, 100, 150, 200, 300, NO_SEED_LIMIT)

@Composable
fun TorrentSettingsPane(activity: SettingsActivity) {
    val state = remember { TorrentSettingsUiState(activity) }
    val colors = LocalClintColors.current
    OnResume { state.refreshSystemAccess() }
    LaunchedEffect(state.usesTrackerList) { state.refreshTrackerList() }

    SettingsScreenScaffold(overlay = { TorrentSettingsDialogs(state) }) {
        SettingsInfoCard(stringResource(R.string.torrent_privacy_ip) + "\n\n" + stringResource(R.string.torrent_privacy_dns))

        SettingsGroup(TorrentSettings.GENERAL) {
            SettingsRow(
                TorrentSettings.OPEN_IN_CLINT,
                onClick = { state.openInClint = !state.openInClint },
                trailing = { ClintSwitch(checked = state.openInClint) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.SEQUENTIAL,
                onClick = { state.sequential = !state.sequential },
                trailing = { ClintSwitch(checked = state.sequential) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.EDGES_FIRST,
                onClick = { state.edgesFirst = !state.edgesFirst },
                trailing = { ClintSwitch(checked = state.edgesFirst) }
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

        SettingsGroup(TorrentSettings.TRACKERS) {
            SettingsRow(
                TorrentSettings.ADD_TRACKERS,
                onClick = { state.addTrackers = !state.addTrackers },
                trailing = { ClintSwitch(checked = state.addTrackers) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.TRACKER_LIST,
                onClick = { if (state.addTrackers) state.openDialog = TorrentSettingsDialog.TRACKERS },
                summary = pluralStringResource(R.plurals.torrent_tracker_count, state.trackers.size, state.trackers.size),
                enabled = state.addTrackers
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.LOAD_LIST,
                onClick = { if (state.addTrackers) state.loadTrackerList = !state.loadTrackerList },
                enabled = state.addTrackers,
                trailing = { ClintSwitch(checked = state.loadTrackerList) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.LIST_URL,
                onClick = { if (state.usesTrackerList) state.openDialog = TorrentSettingsDialog.LIST_URL },
                summary = state.trackerListUrl + "\n" + trackerListStatus(state),
                enabled = state.usesTrackerList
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
        TorrentSettings.SEED_ON_MOBILE_DATA,
        onClick = { state.seedOnMobileData = !state.seedOnMobileData },
        trailing = { ClintSwitch(checked = state.seedOnMobileData) }
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.SEED_LIMIT,
        onClick = { if (state.keepSeeding) state.openDialog = TorrentSettingsDialog.SEED_LIMIT },
        summary = seedLimitLabel(state.seedLimitPercent),
        enabled = state.keepSeeding
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.SEED_SPEED_LIMIT,
        onClick = { if (state.keepSeeding) state.openDialog = TorrentSettingsDialog.SEED_SPEED_LIMIT },
        summary = speedLimitLabel(state.seedSpeedLimitAmount, state.seedSpeedLimitUnit) + "\n" +
            stringResource(R.string.torrent_seed_speed_limit_summary),
        enabled = state.keepSeeding
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.UPLOAD_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.UPLOAD_LIMIT },
        summary = speedLimitLabel(state.uploadLimitAmount, state.uploadLimitUnit)
    )
}

@Composable
private fun speedLimitLabel(amount: Int, unit: String): String {
    if (amount <= 0) return stringResource(R.string.download_speed_limit_unlimited)
    val unitLabel = stringResource(if (unit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
    return stringResource(R.string.download_speed_limit_value, amount, unitLabel)
}

@Composable
private fun seedLimitLabel(percent: Int): String =
    if (percent <= NO_SEED_LIMIT) stringResource(R.string.torrent_seed_limit_none)
    else stringResource(R.string.torrent_seed_limit_value, percent)

@Composable
private fun trackerListStatus(state: TorrentSettingsUiState): String {
    val refresh by TorrentTrackerList.lastRefresh.collectAsState()
    val count = remember(refresh, state.trackerListUrl) { state.loadedTrackerCount }
    val updatedAt = remember(refresh, state.trackerListUrl) { state.trackerListUpdatedAt }
    return when {
        refresh.isRunning -> stringResource(R.string.torrent_list_loading)
        refresh.hasFailed -> stringResource(R.string.torrent_list_failed)
        updatedAt == 0L -> stringResource(R.string.torrent_list_never_loaded)
        else -> pluralStringResource(
            R.plurals.torrent_list_status, count, count, formatTimeAgo(updatedAt, LocalConfiguration.current.locales[0])
        )
    }
}

@Composable
private fun AddressDialog(
    title: String,
    initial: String,
    message: String,
    errorFor: @Composable (String) -> String?,
    maxLines: Int,
    minLines: Int = 1,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val error = errorFor(text)
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = { onConfirm(text) },
                positiveEnabled = error == null
            )
        }
    ) {
        ClintOutlinedTextField(
            value = text,
            onValueChange = { text = it },
            isError = error != null,
            minLines = minLines,
            maxLines = maxLines,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
            supportingText = { Text(error ?: message) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TorrentSettingsDialogs(state: TorrentSettingsUiState) {
    ConfirmDialogHost(state.permissionDialog, onDismiss = { state.permissionDialog = null })
    when (state.openDialog) {
        TorrentSettingsDialog.TRACKERS -> AddressDialog(
            title = stringResource(R.string.torrent_tracker_list_title),
            initial = state.trackers.joinToString("\n"),
            message = stringResource(R.string.torrent_tracker_list_message),
            errorFor = { text ->
                remember(text) { TorrentTrackers.firstInvalid(text) }?.let { stringResource(R.string.torrent_tracker_list_invalid, it) }
            },
            minLines = TRACKER_LIST_MIN_LINES,
            maxLines = TRACKER_LIST_MAX_LINES,
            onConfirm = { state.saveTrackers(TorrentTrackers.parse(it)); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.LIST_URL -> AddressDialog(
            title = stringResource(R.string.torrent_list_url_title),
            initial = state.trackerListUrl,
            message = stringResource(R.string.torrent_list_url_message),
            errorFor = { text -> if (TorrentTrackerList.isValidUrl(text)) null else stringResource(R.string.torrent_list_url_invalid) },
            maxLines = LIST_URL_MAX_LINES,
            onConfirm = { state.saveTrackerListUrl(it); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.SEED_LIMIT -> HomepageChoiceDialog(
            title = stringResource(R.string.torrent_seed_limit_title),
            options = SEED_LIMIT_CHOICES.map { it.toString() to seedLimitLabel(it) },
            current = state.seedLimitPercent.toString(),
            onConfirm = { state.seedLimitPercent = it.toInt(); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.SEED_SPEED_LIMIT -> SpeedLimitDialog(
            title = stringResource(R.string.torrent_seed_speed_limit_title),
            currentAmount = state.seedSpeedLimitAmount,
            currentUnit = state.seedSpeedLimitUnit,
            onConfirm = { amount, unit ->
                state.seedSpeedLimitAmount = amount
                state.seedSpeedLimitUnit = unit
                state.openDialog = null
            },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.UPLOAD_LIMIT -> SpeedLimitDialog(
            title = stringResource(R.string.torrent_upload_limit_title),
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
