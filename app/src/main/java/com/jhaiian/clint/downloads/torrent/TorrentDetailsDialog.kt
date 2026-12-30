package com.jhaiian.clint.downloads.torrent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadProgressBar
import com.jhaiian.clint.downloads.DownloadRowProgress
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.FilterChipPill
import com.jhaiian.clint.downloads.StatChip
import com.jhaiian.clint.downloads.downloadFileKind
import com.jhaiian.clint.downloads.downloadKindIcon
import com.jhaiian.clint.downloads.downloadStatusInfo
import com.jhaiian.clint.downloads.seedingChips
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

@Composable
internal fun TorrentDetailsDialog(download: DownloadItem, onOpenFile: (DownloadItem) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inspector = remember(download.id) { TorrentInspector(context.applicationContext) }
    val snapshot = rememberTorrentSnapshot(inspector, download)
    var showsPeers by rememberSaveable { mutableStateOf(false) }

    fun open(file: TorrentFileProgress) {
        scope.launch { onOpenFile(withContext(Dispatchers.IO) { inspector.openable(download, file) }) }
    }

    ClintLazyDialog(
        title = stringResource(R.string.torrent_details_action),
        onDismiss = onDismiss,
        footer = { ClintDialogFooter { ClintDialogButton(stringResource(R.string.action_close), onClick = onDismiss) } }
    ) {
        item(key = "summary") { TorrentDetailsSummary(download) }
        item(key = "tabs") { TorrentDetailsTabs(snapshot, showsPeers, onChange = { showsPeers = it }) }
        when {
            snapshot == null -> Unit
            showsPeers && snapshot.peers.isEmpty() -> item(key = "empty") { TorrentDetailsHint(stringResource(R.string.torrent_details_no_peers)) }
            showsPeers -> items(snapshot.peers) { TorrentPeerRow(it) }
            snapshot.files.isEmpty() -> item(key = "empty") { TorrentDetailsHint(stringResource(R.string.torrent_details_no_files)) }
            else -> items(snapshot.files, key = { it.path }) { file -> TorrentFileRow(file, onOpen = { open(file) }) }
        }
    }
}

@Composable
private fun rememberTorrentSnapshot(inspector: TorrentInspector, download: DownloadItem): TorrentSnapshot? {
    val latest by rememberUpdatedState(download)
    val isFinished = download.status == DownloadStatus.COMPLETE && download.torrent?.seeding != true
    return produceState<TorrentSnapshot?>(null, inspector, download.status, isFinished) {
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
    val chips = info.chips + seedingChips(LocalContext.current, download)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(download.filename, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(info.headline, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chips.forEach { StatChip(it.text, it.icon, it.emphasized) }
        }
    }
}

@Composable
private fun TorrentDetailsTabs(snapshot: TorrentSnapshot?, showsPeers: Boolean, onChange: (showsPeers: Boolean) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChipPill(stringResource(R.string.torrent_details_files), snapshot?.files?.size, Icons.Filled.Folder, selected = !showsPeers) { onChange(false) }
        FilterChipPill(stringResource(R.string.torrent_details_peers), snapshot?.peers?.size, Icons.Filled.People, selected = showsPeers) { onChange(true) }
    }
}

@Composable
private fun TorrentDetailsHint(text: String) {
    Text(text, color = LocalClintColors.current.secondaryText, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
}

@Composable
private fun TorrentFileRow(file: TorrentFileProgress, onOpen: () -> Unit) {
    val colors = LocalClintColors.current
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
            if (file.isDone) {
                Text(formatFileSize(file.size), color = colors.secondaryText, fontSize = 12.sp)
            } else {
                Text(
                    stringResource(R.string.downloads_bytes_of, formatFileSize(file.savedBytes), formatFileSize(file.size)),
                    color = colors.secondaryText, fontSize = 12.sp
                )
                DownloadProgressBar(DownloadRowProgress.Determinate(file.savedBytes.toFloat() / file.size), colors.primary)
            }
        }
        if (file.isDone) {
            Icon(
                Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.download_status_complete_label),
                tint = colors.primary, modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TorrentPeerRow(peer: TorrentPeer) {
    val colors = LocalClintColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(peer.address, color = colors.onSurface, fontSize = 14.sp)
            if (peer.client.isNotBlank()) Text(peer.client, color = colors.secondaryText, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${peer.progressPercent}%", color = colors.secondaryText, fontSize = 12.sp)
            if (peer.downloadBytesPerSec > 0L) SpeedChip(peer.downloadBytesPerSec, isUpload = false)
            if (peer.uploadBytesPerSec > 0L) SpeedChip(peer.uploadBytesPerSec, isUpload = true)
        }
    }
}

@Composable
private fun SpeedChip(bytesPerSec: Long, isUpload: Boolean) =
    StatChip(stringResource(R.string.download_speed_only, formatFileSize(bytesPerSec)), if (isUpload) Icons.Filled.Upload else Icons.Filled.Download)
