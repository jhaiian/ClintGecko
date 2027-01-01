package com.jhaiian.clint.settings.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.SPEED_LIMIT_UNIT_MB
import com.jhaiian.clint.downloads.torrent.TorrentBlocklist
import com.jhaiian.clint.downloads.torrent.TorrentBlocklistInfo
import com.jhaiian.clint.downloads.torrent.TorrentBlocklistLoad
import com.jhaiian.clint.downloads.torrent.TorrentEncryption
import com.jhaiian.clint.downloads.torrent.TorrentFolderWatcher
import com.jhaiian.clint.downloads.torrent.TorrentNoticeDialog
import com.jhaiian.clint.downloads.torrent.TorrentTrackerList
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedIntervalDialog
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedsActivity
import com.jhaiian.clint.downloads.torrent.feeds.feedIntervalLabel
import com.jhaiian.clint.downloads.uriToDisplayPath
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
import com.jhaiian.clint.util.formatTimeAgo

private const val MAX_CONCURRENT = 10
private const val NO_SEED_LIMIT = 0
private const val HOURS_PER_DAY = 24
private const val LIST_URL_MAX_LINES = 5
private val INCOMING_PORTS = 1_024..65_535
private val CONNECTION_CHOICES = listOf(50, 100, 200, 300, 500)
private val SEED_LIMIT_CHOICES = listOf(50, 100, 150, 200, 300, NO_SEED_LIMIT)
private val SEED_HOUR_CHOICES = listOf(1, 6, 12, 24, 3 * HOURS_PER_DAY, 7 * HOURS_PER_DAY, NO_SEED_LIMIT)

@Composable
fun TorrentSettingsPane(activity: SettingsActivity) {
    val state = remember { TorrentSettingsUiState(activity) }
    val colors = LocalClintColors.current
    OnResume {
        state.refreshSystemAccess()
        state.refreshFeedInterval()
    }
    LaunchedEffect(state.usesTrackerList) { state.refreshTrackerList() }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) state.useWatchedFolder(folder)
    }
    val onPickFolder = { folderPicker.launch(state.watchedFolder) }

    SettingsScreenScaffold(overlay = { TorrentSettingsDialogs(state, onPickFolder) }) {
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

        SettingsGroup(TorrentSettings.FEEDS_SECTION) {
            SettingsRow(TorrentSettings.FEEDS, onClick = { TorrentFeedsActivity.open(activity) })
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.FEED_INTERVAL,
                onClick = { state.openDialog = TorrentSettingsDialog.FEED_INTERVAL },
                summary = feedIntervalLabel(state.feedInterval) + "\n" + stringResource(R.string.torrent_feed_interval_summary)
            )
        }

        SettingsGroup(TorrentSettings.WATCHING) {
            SettingsRow(
                TorrentSettings.WATCH_FOLDER,
                onClick = { state.toggleFolderWatch(onPickFolder) },
                trailing = { ClintSwitch(checked = state.watchesFolder) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.WATCHED_FOLDER,
                onClick = { state.chooseWatchedFolder(onPickFolder) },
                summary = watchedFolderSummary(state)
            )
        }

        SettingsGroup(TorrentSettings.NETWORK) { NetworkRows(state) }

        SettingsGroup(TorrentSettings.PROXY) {
            SettingsRow(
                TorrentSettings.USE_PROXY,
                onClick = state::toggleProxy,
                trailing = { ClintSwitch(checked = state.usesProxy) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                TorrentSettings.PROXY_SERVER,
                onClick = { state.openDialog = TorrentSettingsDialog.PROXY },
                summary = state.proxy?.address ?: stringResource(R.string.torrent_proxy_server_none)
            )
        }

        SettingsGroup(TorrentSettings.BLOCKING) { BlockingRows(state) }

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
private fun NetworkRows(state: TorrentSettingsUiState) {
    val colors = LocalClintColors.current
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
        onClick = { if (!state.usesProxy) state.toggleLocalDiscovery() },
        summary = stringResource(if (state.usesProxy) R.string.torrent_unused_with_proxy else R.string.torrent_local_discovery_summary),
        enabled = !state.usesProxy,
        trailing = { ClintSwitch(checked = state.localDiscovery) }
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.PORT,
        onClick = { if (!state.usesProxy) state.openDialog = TorrentSettingsDialog.PORT },
        summary = when {
            state.usesProxy -> stringResource(R.string.torrent_unused_with_proxy)
            state.port > 0 -> state.port.toString()
            else -> stringResource(R.string.torrent_port_random)
        },
        enabled = !state.usesProxy
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.CONNECTION_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.CONNECTION_LIMIT },
        summary = connectionLimitLabel(state.connectionLimit)
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.ENCRYPTION,
        onClick = { state.openDialog = TorrentSettingsDialog.ENCRYPTION },
        summary = encryptionLabel(state.encryption) + "\n" + stringResource(R.string.torrent_encryption_summary)
    )
}

@Composable
private fun BlockingRows(state: TorrentSettingsUiState) {
    val context = LocalContext.current
    val colors = LocalClintColors.current
    val load by TorrentBlocklist.lastLoad.collectAsState()
    val blocklist = remember(load) { TorrentBlocklist.info(context) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) state.useBlocklistFile(file)
    }
    val bans = state.bannedPeers.size
    SettingsRow(
        TorrentSettings.BANNED_PEERS,
        onClick = { state.openDialog = TorrentSettingsDialog.BANNED_PEERS },
        summary = if (bans == 0) stringResource(R.string.torrent_banned_summary) else pluralStringResource(R.plurals.torrent_banned_count, bans, bans)
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.USE_BLOCKLIST,
        onClick = { state.usesBlocklist = !state.usesBlocklist },
        summary = stringResource(R.string.torrent_blocklist_summary) +
            if (state.usesBlocklist) "\n" + blocklistStatus(load, blocklist) else "",
        trailing = { ClintSwitch(checked = state.usesBlocklist) }
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.BLOCKLIST_LINK,
        onClick = { if (state.usesBlocklist) state.openDialog = TorrentSettingsDialog.BLOCKLIST_LINK },
        summary = blocklist.url.ifEmpty { stringResource(R.string.torrent_blocklist_link_summary) },
        enabled = state.usesBlocklist
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.BLOCKLIST_FILE,
        onClick = { if (state.usesBlocklist) filePicker.launch(arrayOf("*/*")) },
        summary = blocklist.fileName.ifEmpty { stringResource(R.string.torrent_blocklist_file_summary) },
        enabled = state.usesBlocklist
    )
}

@Composable
private fun blocklistStatus(load: TorrentBlocklistLoad, blocklist: TorrentBlocklistInfo): String = when {
    load.isRunning -> stringResource(R.string.torrent_blocklist_loading)
    load.hasFailed -> stringResource(R.string.torrent_blocklist_failed)
    !blocklist.isLoaded -> stringResource(R.string.torrent_blocklist_none)
    else -> pluralStringResource(
        R.plurals.torrent_blocklist_status, blocklist.rangeCount, blocklist.rangeCount,
        formatTimeAgo(blocklist.updatedAt, LocalConfiguration.current.locales[0])
    )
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
        TorrentSettings.SEED_WHILE_CHARGING,
        onClick = { state.seedWhileCharging = !state.seedWhileCharging },
        trailing = { ClintSwitch(checked = state.seedWhileCharging) }
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.PAUSE_ON_LOW_BATTERY,
        onClick = { if (!state.seedWhileCharging) state.pauseOnLowBattery = !state.pauseOnLowBattery },
        enabled = !state.seedWhileCharging,
        trailing = { ClintSwitch(checked = state.pauseOnLowBattery) }
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.SEED_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.SEED_LIMIT },
        summary = seedLimitLabel(state.seedLimitPercent)
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.SEED_TIME_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.SEED_TIME_LIMIT },
        summary = seedTimeLabel(state.seedTimeLimitHours) + "\n" + stringResource(R.string.torrent_seed_time_limit_summary)
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.SEED_SPEED_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.SEED_SPEED_LIMIT },
        summary = speedLimitLabel(state.seedSpeedLimitAmount, state.seedSpeedLimitUnit) + "\n" +
            stringResource(R.string.torrent_seed_speed_limit_summary)
    )
    RowDivider(colors.divider)
    SettingsRow(
        TorrentSettings.UPLOAD_LIMIT,
        onClick = { state.openDialog = TorrentSettingsDialog.UPLOAD_LIMIT },
        summary = speedLimitLabel(state.uploadLimitAmount, state.uploadLimitUnit)
    )
}

@Composable
private fun watchedFolderSummary(state: TorrentSettingsUiState): String {
    val isUnavailable by TorrentFolderWatcher.isUnavailable.collectAsState()
    val folder = state.watchedFolder ?: return stringResource(R.string.download_location_tap_to_choose)
    val path = uriToDisplayPath(folder)
    if (!state.watchesFolder) return path
    return path + "\n" + stringResource(if (isUnavailable) R.string.torrent_watch_unavailable else R.string.torrent_watch_timing)
}

@Composable
private fun connectionLimitLabel(limit: Int): String = pluralStringResource(R.plurals.torrent_connection_limit_value, limit, limit)

@Composable
private fun encryptionLabel(encryption: TorrentEncryption): String = stringResource(
    when (encryption) {
        TorrentEncryption.PREFERRED -> R.string.torrent_encryption_preferred
        TorrentEncryption.REQUIRED -> R.string.torrent_encryption_required
        TorrentEncryption.OFF -> R.string.torrent_encryption_off
    }
)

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
private fun seedTimeLabel(hours: Int): String {
    val days = hours / HOURS_PER_DAY
    return when {
        hours <= NO_SEED_LIMIT -> stringResource(R.string.torrent_seed_limit_none)
        days > 1 -> pluralStringResource(R.plurals.torrent_seed_time_days, days, days)
        else -> pluralStringResource(R.plurals.torrent_seed_time_hours, hours, hours)
    }
}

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
private fun TorrentSettingsDialogs(state: TorrentSettingsUiState, onPickFolder: () -> Unit) {
    ConfirmDialogHost(state.permissionDialog, onDismiss = { state.permissionDialog = null })
    when (state.openDialog) {
        TorrentSettingsDialog.PORT -> AddressDialog(
            title = stringResource(R.string.torrent_port_title),
            initial = state.port.takeIf { it > 0 }?.toString().orEmpty(),
            message = stringResource(R.string.torrent_port_message),
            errorFor = { text -> if (text.isBlank() || text.trim().toIntOrNull() in INCOMING_PORTS) null else portError(INCOMING_PORTS) },
            maxLines = 1,
            keyboardType = KeyboardType.Number,
            onConfirm = { state.port = it.trim().toIntOrNull() ?: 0; state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.CONNECTION_LIMIT -> HomepageChoiceDialog(
            title = stringResource(R.string.torrent_connection_limit_title),
            options = CONNECTION_CHOICES.map { it.toString() to connectionLimitLabel(it) },
            current = state.connectionLimit.toString(),
            onConfirm = { state.connectionLimit = it.toInt(); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.ENCRYPTION -> HomepageChoiceDialog(
            title = stringResource(R.string.torrent_encryption_title),
            options = TorrentEncryption.entries.map { it.name to encryptionLabel(it) },
            current = state.encryption.name,
            onConfirm = { state.encryption = TorrentEncryption.valueOf(it); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.PROXY -> TorrentProxyDialog(
            initial = state.proxy,
            onConfirm = { state.saveProxy(it); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.BANNED_PEERS -> BannedPeersDialog(
            initial = state.bannedPeers,
            onConfirm = { state.saveBannedPeers(it); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.BLOCKLIST_LINK -> AddressDialog(
            title = stringResource(R.string.torrent_blocklist_link_title),
            initial = TorrentBlocklist.info(LocalContext.current).url,
            message = stringResource(R.string.torrent_blocklist_link_message),
            errorFor = { text -> if (TorrentBlocklist.isValidUrl(text)) null else stringResource(R.string.torrent_list_url_invalid) },
            maxLines = LIST_URL_MAX_LINES,
            onConfirm = { state.saveBlocklistLink(it); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.TRACKERS -> TrackersDialog(
            title = stringResource(R.string.torrent_tracker_list_title),
            initial = state.trackers.joinToString("\n"),
            message = stringResource(R.string.torrent_tracker_list_message),
            positiveLabel = stringResource(R.string.action_save),
            onConfirm = { state.saveTrackers(it); state.openDialog = null },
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
        TorrentSettingsDialog.FEED_INTERVAL -> TorrentFeedIntervalDialog(
            current = state.feedInterval,
            onConfirm = { state.feedInterval = it; state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.WATCH_NOTICE -> TorrentNoticeDialog(
            onAccept = { vpnOnly ->
                state.acceptWatchNotice(vpnOnly)
                state.openDialog = null
                onPickFolder()
            },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.SEED_LIMIT -> HomepageChoiceDialog(
            title = stringResource(R.string.torrent_seed_limit_title),
            options = SEED_LIMIT_CHOICES.map { it.toString() to seedLimitLabel(it) },
            current = state.seedLimitPercent.toString(),
            onConfirm = { state.seedLimitPercent = it.toInt(); state.openDialog = null },
            onDismiss = { state.openDialog = null }
        )
        TorrentSettingsDialog.SEED_TIME_LIMIT -> HomepageChoiceDialog(
            title = stringResource(R.string.torrent_seed_time_limit_title),
            options = SEED_HOUR_CHOICES.map { it.toString() to seedTimeLabel(it) },
            current = state.seedTimeLimitHours.toString(),
            onConfirm = { state.seedTimeLimitHours = it.toInt(); state.openDialog = null },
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
