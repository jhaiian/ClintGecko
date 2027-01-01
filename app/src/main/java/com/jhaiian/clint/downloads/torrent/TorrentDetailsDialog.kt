package com.jhaiian.clint.downloads.torrent

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadProgressBar
import com.jhaiian.clint.downloads.DownloadRowProgress
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.FilterChipPill
import com.jhaiian.clint.downloads.PillButton
import com.jhaiian.clint.downloads.StatChip
import com.jhaiian.clint.downloads.downloadFileKind
import com.jhaiian.clint.downloads.downloadKindIcon
import com.jhaiian.clint.downloads.downloadStatusInfo
import com.jhaiian.clint.settings.downloads.AddressDialog
import com.jhaiian.clint.settings.downloads.BannedPeersDialog
import com.jhaiian.clint.settings.downloads.TrackersDialog
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.ui.ClintLazyDialog
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REFRESH_MS = 1_000L

private enum class TorrentDetailsTab { INFO, FILES, PEERS, TRACKERS }

@Composable
internal fun TorrentDetailsDialog(download: DownloadItem, onOpenFile: (DownloadItem) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inspector = remember(download.id) { TorrentInspector(context.applicationContext) }
    val snapshot = rememberTorrentSnapshot(inspector, download)
    var tab by rememberSaveable { mutableStateOf(if (download.status == DownloadStatus.COMPLETE) TorrentDetailsTab.FILES else TorrentDetailsTab.INFO) }
    var addsTrackers by rememberSaveable { mutableStateOf(false) }
    var addsPeer by rememberSaveable { mutableStateOf(false) }
    var editsBans by rememberSaveable { mutableStateOf(false) }
    var bannedPeers by remember { mutableStateOf(TorrentBans.list(context)) }

    fun open(file: TorrentFileProgress) {
        scope.launch { onOpenFile(withContext(Dispatchers.IO) { inspector.openable(download, file) }) }
    }

    fun prioritize(files: List<TorrentFileProgress>, file: TorrentFileProgress, priority: TorrentFilePriority) =
        ClintDownloadManager.updateTorrent(download.id) { it.withFilePriority(files, file, priority) }

    fun addTrackers(source: TorrentSource, urls: List<String>) {
        ClintDownloadManager.updateTorrent(download.id) { it.copy(torrent = it.torrent?.withTrackers(urls)) }
        scope.launch(Dispatchers.IO) { TorrentEngine.addTrackers(source.infoHash, urls) }
    }

    fun removeTracker(source: TorrentSource, url: String) {
        ClintDownloadManager.updateTorrent(download.id) { it.copy(torrent = it.torrent?.withoutTracker(url)) }
        scope.launch(Dispatchers.IO) { TorrentEngine.removeTracker(source.infoHash, url) }
    }

    fun connectPeer(peer: TorrentPeerAddress) {
        val source = download.torrent ?: return
        scope.launch {
            val isAllowed = withContext(Dispatchers.IO) { TorrentEngine.connectPeer(source.infoHash, peer) }
            Toast.makeText(context, if (isAllowed) R.string.torrent_peer_connecting else R.string.torrent_peer_blocked, Toast.LENGTH_LONG).show()
        }
    }

    fun saveBans(entries: List<String>) {
        bannedPeers = entries
        ClintDownloadManager.applicationScope.launch { TorrentBans.save(context.applicationContext, entries) }
    }

    fun ban(peer: TorrentPeer) {
        bannedPeers = (bannedPeers + peer.host).distinct()
        ClintDownloadManager.applicationScope.launch { TorrentBans.add(context.applicationContext, peer.host) }
        Toast.makeText(context, context.getString(R.string.torrent_peer_banned, peer.host), Toast.LENGTH_LONG).show()
    }

    fun reannounce() {
        val source = download.torrent ?: return
        scope.launch(Dispatchers.IO) { TorrentEngine.reannounce(source.infoHash) }
        Toast.makeText(context, R.string.torrent_reannounce_started, Toast.LENGTH_LONG).show()
    }

    ClintLazyDialog(
        title = stringResource(R.string.torrent_details_action),
        onDismiss = onDismiss,
        footer = { ClintDialogFooter { ClintDialogButton(stringResource(R.string.action_close), onClick = onDismiss) } }
    ) {
        item(key = "summary") { TorrentDetailsSummary(download) }
        item(key = "tabs") { TorrentDetailsTabs(snapshot, tab, onChange = { tab = it }) }
        if (snapshot != null) {
            if (snapshot.isRunning && (tab == TorrentDetailsTab.PEERS || tab == TorrentDetailsTab.TRACKERS)) {
                item(key = "reannounce") { TorrentTabButton(stringResource(R.string.torrent_reannounce), Icons.Filled.Refresh, ::reannounce) }
            }
            when (tab) {
                TorrentDetailsTab.INFO -> download.torrent?.let { source ->
                    if (snapshot.about != null) item(key = "actions") { TorrentInfoActions(download, source) }
                    item(key = "info") { TorrentInfoTab(download, source, snapshot) }
                }
                TorrentDetailsTab.FILES -> {
                    val canSkip = snapshot.files.count { it.priority != TorrentFilePriority.SKIP } > 1
                    rows(snapshot.files, R.string.torrent_details_no_files) { file ->
                        TorrentFileRow(
                            file,
                            canSkip = canSkip || file.priority == TorrentFilePriority.SKIP,
                            onOpen = { open(file) },
                            onPriorityChange = { prioritize(snapshot.files, file, it) }
                        )
                    }
                }
                TorrentDetailsTab.PEERS -> {
                    if (snapshot.isRunning && snapshot.about?.isPrivate != true) {
                        item(key = "add_peer") { TorrentTabButton(stringResource(R.string.torrent_add_peer), Icons.Filled.Add) { addsPeer = true } }
                    }
                    item(key = "banned_peers") { TorrentBannedPeersButton(bannedPeers.size) { editsBans = true } }
                    rows(snapshot.peers, R.string.torrent_details_no_peers) { peer -> TorrentPeerRow(peer, onBan = { ban(peer) }) }
                }
                TorrentDetailsTab.TRACKERS -> download.torrent?.let { source ->
                    val canEdit = snapshot.about != null
                    if (canEdit) item(key = "add_trackers") { TorrentTabButton(stringResource(R.string.torrent_add_own_trackers), Icons.Filled.Add) { addsTrackers = true } }
                    rows(snapshot.trackers, R.string.torrent_details_no_trackers) { tracker ->
                        TorrentTrackerRow(tracker, onRemove = if (canEdit) ({ removeTracker(source, tracker.url) }) else null)
                    }
                }
            }
        }
    }
    if (addsTrackers) {
        TrackersDialog(
            title = stringResource(R.string.torrent_add_own_trackers),
            initial = "",
            message = stringResource(R.string.torrent_add_own_trackers_message),
            positiveLabel = stringResource(R.string.action_add),
            onConfirm = { urls ->
                download.torrent?.let { addTrackers(it, urls) }
                addsTrackers = false
            },
            onDismiss = { addsTrackers = false }
        )
    }
    if (addsPeer) {
        AddressDialog(
            title = stringResource(R.string.torrent_add_peer),
            initial = "",
            message = stringResource(R.string.torrent_add_peer_message),
            errorFor = { if (it.isBlank() || TorrentPeerAddress.parse(it) != null) null else stringResource(R.string.torrent_add_peer_message) },
            maxLines = 1,
            positiveLabel = stringResource(R.string.action_add),
            onConfirm = { text ->
                TorrentPeerAddress.parse(text)?.let(::connectPeer)
                addsPeer = false
            },
            onDismiss = { addsPeer = false }
        )
    }
    if (editsBans) {
        BannedPeersDialog(
            initial = bannedPeers,
            onConfirm = { entries ->
                saveBans(entries)
                editsBans = false
            },
            onDismiss = { editsBans = false }
        )
    }
}

private fun <T> LazyListScope.rows(entries: List<T>, @StringRes emptyText: Int, row: @Composable (T) -> Unit) {
    if (entries.isEmpty()) item(key = "empty") { TorrentDetailsHint(stringResource(emptyText)) }
    else items(entries) { row(it) }
}

@Composable
private fun rememberTorrentSnapshot(inspector: TorrentInspector, download: DownloadItem): TorrentSnapshot? {
    val latest by rememberUpdatedState(download)
    val isFinished = download.status == DownloadStatus.COMPLETE && download.torrent?.seeding != true
    return produceState<TorrentSnapshot?>(
        null, inspector, download.status, isFinished,
        download.torrent?.fileChoices, download.torrent?.addedTrackers, download.torrent?.removedTrackers
    ) {
        do {
            value = withContext(Dispatchers.IO) { inspector.inspect(latest) }
            delay(REFRESH_MS)
        } while (!isFinished)
    }.value
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TorrentDetailsSummary(download: DownloadItem) {
    val colors = LocalClintColors.current
    val info = downloadStatusInfo(download, onPause = {}, onResume = {}, onRetry = {})
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(download.filename, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(info.headline, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        if (info.chips.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                info.chips.forEach { StatChip(it.text, it.icon, it.emphasized) }
            }
        }
        if (download.torrent?.seeding == true) TorrentSeedingCard(download, Modifier.padding(top = 12.dp))
        if (download.canStartSeeding) TorrentStartSeedingButton(download, Modifier.padding(top = 12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TorrentDetailsTabs(snapshot: TorrentSnapshot?, tab: TorrentDetailsTab, onChange: (TorrentDetailsTab) -> Unit) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TorrentDetailsTabChip(R.string.torrent_details_info, null, Icons.Filled.Info, tab == TorrentDetailsTab.INFO) { onChange(TorrentDetailsTab.INFO) }
        TorrentDetailsTabChip(R.string.torrent_details_files, snapshot?.files?.size, Icons.Filled.Folder, tab == TorrentDetailsTab.FILES) { onChange(TorrentDetailsTab.FILES) }
        TorrentDetailsTabChip(R.string.torrent_details_peers, snapshot?.peers?.size, Icons.Filled.People, tab == TorrentDetailsTab.PEERS) { onChange(TorrentDetailsTab.PEERS) }
        TorrentDetailsTabChip(R.string.torrent_details_trackers, snapshot?.trackers?.size, Icons.Filled.Dns, tab == TorrentDetailsTab.TRACKERS) { onChange(TorrentDetailsTab.TRACKERS) }
    }
}

@Composable
private fun TorrentDetailsTabChip(@StringRes label: Int, count: Int?, icon: ImageVector, selected: Boolean, onClick: () -> Unit) =
    FilterChipPill(stringResource(label), count, icon, selected = selected, onClick = onClick)

@Composable
private fun TorrentTabButton(label: String, icon: ImageVector, onClick: () -> Unit) =
    PillButton(
        label, icon, filled = false, onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    )

@Composable
private fun TorrentBannedPeersButton(count: Int, onClick: () -> Unit) = TorrentTabButton(
    if (count == 0) stringResource(R.string.torrent_banned_title) else pluralStringResource(R.plurals.torrent_banned_count, count, count),
    Icons.Filled.Block, onClick
)

@Composable
private fun TorrentDetailsHint(text: String) {
    Text(text, color = LocalClintColors.current.secondaryText, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
}

@Composable
private fun TorrentFileRow(
    file: TorrentFileProgress,
    canSkip: Boolean,
    onOpen: () -> Unit,
    onPriorityChange: (TorrentFilePriority) -> Unit
) {
    val colors = LocalClintColors.current
    val isSkipped = file.priority == TorrentFilePriority.SKIP
    val size = if (file.isDone || isSkipped) formatFileSize(file.size)
    else stringResource(R.string.downloads_bytes_of, formatFileSize(file.savedBytes), formatFileSize(file.size))
    Row(
        Modifier.fillMaxWidth().clickable(enabled = file.isDone, onClick = onOpen).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(downloadKindIcon(downloadFileKind(file.name)), contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(file.name, color = colors.onSurface, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (file.folder.isNotEmpty()) {
                Text(file.folder, color = colors.secondaryText, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(torrentFileNote(size, file.priority.takeIf { isSkipped || !file.isDone }), color = colors.secondaryText, fontSize = 12.sp)
            if (!file.isDone && !isSkipped) {
                DownloadProgressBar(DownloadRowProgress.Determinate(file.savedBytes.toFloat() / file.size), colors.primary)
            }
        }
        if (file.isDone && !isSkipped) {
            Icon(
                Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.download_status_complete_label),
                tint = colors.primary, modifier = Modifier.size(20.dp)
            )
        } else if (file.priority != null) {
            TorrentPriorityButton(file.priority, onPriorityChange, canSkip)
        }
    }
}

@Composable
private fun TorrentPeerRow(peer: TorrentPeer, onBan: () -> Unit) {
    val colors = LocalClintColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(peer.address, color = colors.onSurface, fontSize = 14.sp)
            if (peer.client.isNotBlank()) Text(peer.client, color = colors.secondaryText, fontSize = 12.sp)
            if (peer.receivedBytes > 0L || peer.sentBytes > 0L) {
                Text(
                    stringResource(R.string.torrent_peer_totals, formatFileSize(peer.receivedBytes), formatFileSize(peer.sentBytes)),
                    color = colors.secondaryText, fontSize = 12.sp
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${peer.progressPercent}%", color = colors.secondaryText, fontSize = 12.sp)
            if (peer.downloadBytesPerSec > 0L) SpeedChip(peer.downloadBytesPerSec, isUpload = false)
            if (peer.uploadBytesPerSec > 0L) SpeedChip(peer.uploadBytesPerSec, isUpload = true)
        }
        if (TorrentIpText.isAddress(peer.host)) {
            IconButton(onClick = onBan) {
                Icon(Icons.Filled.Block, contentDescription = stringResource(R.string.torrent_ban_peer, peer.host), tint = colors.iconTint)
            }
        }
    }
}

@Composable
private fun TorrentTrackerRow(tracker: TorrentTracker, onRemove: (() -> Unit)?) {
    val colors = LocalClintColors.current
    val isWorking = tracker.state == TorrentTrackerState.WORKING
    val (icon, label) = when (tracker.state) {
        TorrentTrackerState.WORKING -> Icons.Filled.CheckCircle to R.string.torrent_tracker_working
        TorrentTrackerState.CONTACTING -> Icons.Filled.Sync to R.string.torrent_tracker_contacting
        TorrentTrackerState.WAITING -> Icons.Filled.Schedule to R.string.torrent_tracker_waiting
        TorrentTrackerState.FAILED -> Icons.Filled.ErrorOutline to R.string.torrent_tracker_failed
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = if (isWorking) colors.primary else colors.iconTint, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tracker.url, color = colors.onSurface, fontSize = 14.sp)
            Text(stringResource(label), color = if (isWorking) colors.primary else colors.secondaryText, fontSize = 12.sp)
            if (tracker.seeders >= 0 && tracker.leechers >= 0) {
                Text(
                    stringResource(R.string.torrent_tracker_counts, tracker.seeders, tracker.leechers),
                    color = colors.secondaryText, fontSize = 12.sp
                )
            }
            if (tracker.message.isNotEmpty()) Text(tracker.message, color = colors.secondaryText, fontSize = 12.sp)
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.torrent_remove_tracker), tint = colors.iconTint)
            }
        }
    }
}

@Composable
private fun SpeedChip(bytesPerSec: Long, isUpload: Boolean) =
    StatChip(stringResource(R.string.download_speed_only, formatFileSize(bytesPerSec)), if (isUpload) Icons.Filled.Upload else Icons.Filled.Download)
