package com.jhaiian.clint.downloads.torrent

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.sheets.ActionSheetRow
import com.jhaiian.clint.downloads.DownloadDialogLabel
import com.jhaiian.clint.downloads.DownloadDialogToggle
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadLocationPicker
import com.jhaiian.clint.downloads.downloadFileKind
import com.jhaiian.clint.downloads.downloadKindIcon
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.settings.downloads.DownloadSettings
import com.jhaiian.clint.ui.ClintCheckbox
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintLazyDialog
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

private const val MAX_INDENT_DEPTH = 6

@Composable
internal fun TorrentAddDialog(
    state: TorrentAddState,
    onPickFolder: () -> Unit,
    onSaveFile: (() -> Unit)?,
    onView: () -> Unit,
    onAdded: (name: String, startPaused: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    if (!state.noticeAccepted) {
        TorrentNoticeDialog(onAccept = state::acceptNotice, onDismiss = onDismiss)
        return
    }
    LaunchedEffect(state, state.attempt) { state.load() }
    val scope = rememberCoroutineScope()
    fun submit(startPaused: Boolean) {
        if (!state.canSubmit) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            state.submit(startPaused)?.let { name -> onAdded(name, startPaused) }
        }
    }
    ClintLazyDialog(
        title = stringResource(if (state.phase is TorrentAddPhase.AlreadyAdded) R.string.torrent_already_added_title else R.string.torrent_add_title),
        onDismiss = onDismiss,
        footer = { TorrentAddFooter(state, onSubmit = ::submit, onView = onView, onCancel = onDismiss) }
    ) {
        item(key = "status") { TorrentAddStatus(state) }
        if (state.hasOptions) item(key = "options") { TorrentAddOptions(state, onPickFolder) }
        if (onSaveFile != null) {
            item(key = "save") { ActionSheetRow(Icons.Filled.Save, stringResource(R.string.torrent_save_file_instead), onSaveFile) }
        }
        state.ready?.takeIf { it.metadata.files.size > 1 }?.let { torrentFiles(state, it) }
    }
    state.questions.current?.let { question -> key(question) { TorrentQuestionDialog(question) } }
}

@Composable
internal fun TorrentNoticeDialog(onAccept: (vpnOnly: Boolean) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    var vpnOnly by remember { mutableStateOf(TorrentNetwork.isVpnOnly(context)) }
    ClintDialog(
        title = stringResource(R.string.torrent_notice_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.restore_action_continue),
                onPositive = { onAccept(vpnOnly) }
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.torrent_privacy_ip), color = colors.onSurface, fontSize = 14.sp)
            Text(stringResource(R.string.torrent_privacy_dns), color = colors.onSurface, fontSize = 14.sp)
        }
        SettingsSection(colors.dialogSectionBackground, bottomSpacing = 8.dp) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                DownloadDialogToggle(
                    title = stringResource(R.string.torrent_vpn_only_title),
                    summary = stringResource(R.string.torrent_vpn_only_summary),
                    checked = vpnOnly,
                    onToggle = { vpnOnly = !vpnOnly }
                )
            }
        }
    }
}

@Composable
private fun TorrentAddStatus(state: TorrentAddState) {
    val colors = LocalClintColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        state.name?.let {
            Text(it, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 4.dp))
        }
        when (val phase = state.phase) {
            is TorrentAddPhase.Loading -> TorrentAddProgress(phase.peers, isMagnet = state.canAddUnseen)
            TorrentAddPhase.WaitingForVpn -> StatusText(stringResource(R.string.torrent_add_vpn_hint))
            is TorrentAddPhase.Failed -> StatusText(phase.message, color = colors.onSurface)
            is TorrentAddPhase.AlreadyAdded ->
                StatusText(stringResource(R.string.torrent_already_added_message, phase.name), color = colors.onSurface)
            is TorrentAddPhase.Ready -> TorrentAddSummary(phase.metadata, state.selected)
        }
    }
}

@Composable
private fun StatusText(text: String, color: Color = LocalClintColors.current.secondaryText) {
    Text(text, color = color, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
}

@Composable
private fun TorrentAddProgress(peers: SwarmCount, isMagnet: Boolean) {
    val colors = LocalClintColors.current
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = colors.primary)
        Column(Modifier.padding(start = 16.dp)) {
            Text(
                stringResource(if (isMagnet) R.string.torrent_status_getting_files else R.string.torrent_add_reading),
                color = colors.onSurface, fontSize = 14.sp
            )
            if (peers.known > 0) StatusText(stringResource(R.string.torrent_swarm_peers, peers.connected, peers.known))
        }
    }
    if (isMagnet) StatusText(stringResource(R.string.torrent_add_loading_hint))
}

@Composable
private fun TorrentAddSummary(metadata: TorrentMetadata, selected: Set<Int>) {
    val files = metadata.files
    val totalSize = formatFileSize(files.sumOf { it.size })
    if (files.size == 1) {
        StatusText(totalSize)
        return
    }
    StatusText(stringResource(R.string.mega_folder_selected_count, selected.size, files.size))
    StatusText(stringResource(R.string.mega_folder_selected_size, formatFileSize(selected.sumOf { files[it].size }), totalSize))
}

@Composable
private fun TorrentAddOptions(state: TorrentAddState, onPickFolder: () -> Unit) {
    val colors = LocalClintColors.current
    Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
        DownloadDialogLabel(stringResource(R.string.download_dialog_section_location))
        SettingsSection(colors.dialogSectionBackground, bottomSpacing = 8.dp) {
            Column(Modifier.padding(12.dp)) {
                DownloadLocationPicker(
                    locationMode = state.locationMode,
                    customUri = state.customUri,
                    onLocationModeChange = { state.locationMode = it },
                    onCustomUriChange = { state.customUri = it },
                    onPickFolder = onPickFolder
                )
                TorrentMoveHint(state)
            }
        }
        DownloadDialogLabel(stringResource(R.string.download_dialog_section_options))
        SettingsSection(colors.dialogSectionBackground, bottomSpacing = 8.dp) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                DownloadDialogToggle(
                    title = stringResource(R.string.download_unmetered_only_title),
                    summary = stringResource(R.string.download_dialog_unmetered_summary),
                    checked = state.unmeteredOnly,
                    onToggle = { state.unmeteredOnly = !state.unmeteredOnly }
                )
                TorrentOrderToggles(state.order, onChange = { state.order = it })
            }
        }
    }
}

@Composable
private fun TorrentMoveHint(state: TorrentAddState) {
    val context = LocalContext.current
    val folder = state.folder
    val isMoved = remember(folder) { folder != null && state.placement().viaTemp }
    if (!isMoved) return
    val canAllowAccess = DownloadSettings.GRANT_ALL_FILES_ACCESS.isAvailable(context) && !DownloadFileHelper.canWriteSharedStorageDirectly(context)
    Column(Modifier.padding(top = 8.dp)) {
        StatusText(stringResource(R.string.torrent_add_move_hint))
        if (canAllowAccess) StatusText(stringResource(R.string.torrent_add_move_hint_access))
    }
}

private fun LazyListScope.torrentFiles(state: TorrentAddState, ready: TorrentAddPhase.Ready) {
    val files = ready.metadata.files
    item(key = "select_all") {
        val colors = LocalClintColors.current
        val allSelected = state.selected.size == files.size
        Row(
            Modifier.fillMaxWidth()
                .clickable { state.select(files.indices, !allSelected) }
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.mega_select_all), color = colors.onSurface, fontSize = 14.sp,
                fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)
            )
            ClintCheckbox(checked = allSelected, onCheckedChange = { state.select(files.indices, it) })
        }
        HorizontalDivider(color = colors.divider)
    }
    items(ready.rows, key = { it.key }) { row ->
        TorrentTreeItem(
            row,
            checked = state.selected.containsAll(row.positions),
            priority = row.positions.mapTo(HashSet()) { state.priorities[it] }.singleOrNull(),
            onCheckedChange = { state.select(row.positions, it) },
            onPriorityChange = { state.prioritize(row.positions, it) }
        )
    }
}

@Composable
private fun TorrentTreeItem(
    row: TorrentTreeRow,
    checked: Boolean,
    priority: TorrentFilePriority?,
    onCheckedChange: (Boolean) -> Unit,
    onPriorityChange: (TorrentFilePriority) -> Unit
) {
    val colors = LocalClintColors.current
    val size = if (row.isFolder) {
        pluralStringResource(R.plurals.mega_folder_file_count, row.positions.size, row.positions.size, formatFileSize(row.size))
    } else {
        formatFileSize(row.size)
    }
    Row(
        Modifier.fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(start = 12.dp + 14.dp * minOf(row.depth, MAX_INDENT_DEPTH), end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (row.isFolder) Icons.Filled.Folder else downloadKindIcon(downloadFileKind(row.name)),
            contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 6.dp, bottom = 6.dp)) {
            Text(row.name, color = colors.onSurface, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                torrentFileNote(size, priority?.takeIf { checked }),
                color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
            )
        }
        TorrentPriorityButton(priority, onPriorityChange)
        ClintCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TorrentAddFooter(state: TorrentAddState, onSubmit: (startPaused: Boolean) -> Unit, onView: () -> Unit, onCancel: () -> Unit) {
    val phase = state.phase
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)) {
        if (state.hasOptions) FooterButton(R.string.action_add, enabled = state.canSubmit) { onSubmit(true) }
        Spacer(Modifier.weight(1f))
        FooterButton(R.string.action_cancel, onClick = onCancel)
        when {
            phase is TorrentAddPhase.Failed -> FooterButton(R.string.mega_action_try_again, onClick = state::retry)
            phase is TorrentAddPhase.AlreadyAdded -> FooterButton(R.string.download_started_view_action, onClick = onView)
            state.hasOptions -> FooterButton(R.string.action_download, enabled = state.canSubmit) { onSubmit(false) }
        }
    }
}

@Composable
private fun FooterButton(@StringRes label: Int, enabled: Boolean = true, onClick: () -> Unit) =
    ClintDialogButton(stringResource(label), enabled = enabled, onClick = onClick)
