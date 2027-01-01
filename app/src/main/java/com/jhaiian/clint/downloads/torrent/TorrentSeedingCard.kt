package com.jhaiian.clint.downloads.torrent

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.PillButton
import com.jhaiian.clint.downloads.StatChip
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.downloads.seedingChips
import com.jhaiian.clint.downloads.speedLimitBytesToAmountAndUnit
import com.jhaiian.clint.downloads.torrentStageLabel
import com.jhaiian.clint.settings.downloads.SpeedLimitDialog
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val WAIT_REFRESH_MS = 2_000L

@StringRes
internal fun torrentLibraryLabel(item: DownloadItem): Int? = when {
    item.isSeeding -> R.string.torrent_status_seeding
    item.torrent?.seeding == true -> R.string.torrent_status_seeding_waiting
    item.isTorrent -> R.string.torrent_label
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TorrentSeedingCard(item: DownloadItem, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val wait by produceState(SeedingWait.NONE, item) {
        while (!item.isSeeding) {
            value = withContext(Dispatchers.Default) { TorrentSeeding.waitFor(context) }
            delay(WAIT_REFRESH_MS)
        }
        value = SeedingWait.NONE
    }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.primary.copy(alpha = 0.08f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row {
            Icon(Icons.Filled.Upload, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    torrentStageLabel(context, item)
                        ?: stringResource(if (item.isSeeding) R.string.torrent_status_seeding else R.string.torrent_status_seeding_waiting),
                    color = colors.onSurface, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold
                )
                wait.reason?.let {
                    Text(stringResource(it), color = colors.onSurface, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
                Text(stringResource(R.string.torrent_seeding_explanation), color = colors.secondaryText, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            seedingChips(context, item).forEach { StatChip(it.text, it.icon, it.emphasized) }
        }
        if (wait.canResume) {
            PillButton(
                stringResource(R.string.downloads_action_resume), Icons.Filled.PlayArrow, filled = true,
                onClick = { TorrentSeeding.resumeByUser(context) }, modifier = Modifier.fillMaxWidth()
            )
        }
        UploadLimitButton(item, Modifier.fillMaxWidth())
        PillButton(
            stringResource(R.string.torrent_stop_seeding), Icons.Filled.Stop, filled = false,
            onClick = { TorrentSeeding.stop(item.id) }, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun torrentUploadLimitLabel(bytesPerSec: Long): String =
    stringResource(R.string.torrent_upload_limit_value, stringResource(R.string.download_speed_only, formatFileSize(bytesPerSec)))

@Composable
private fun UploadLimitButton(item: DownloadItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val limit = item.torrent?.uploadLimitBytesPerSec ?: 0L
    var isEditing by rememberSaveable(item.id) { mutableStateOf(false) }
    PillButton(
        if (limit > 0L) torrentUploadLimitLabel(limit) else stringResource(R.string.torrent_limit_upload_action),
        Icons.Filled.Speed, filled = false, onClick = { isEditing = true }, modifier = modifier
    )
    if (isEditing) {
        val (amount, unit) = remember(limit) { speedLimitBytesToAmountAndUnit(context, limit) }
        SpeedLimitDialog(
            title = stringResource(R.string.torrent_upload_limit_one_title),
            currentAmount = amount,
            currentUnit = unit,
            onConfirm = { newAmount, newUnit ->
                val newLimit = resolveSpeedLimitBytesPerSec(context, newAmount, newUnit)
                ClintDownloadManager.updateTorrent(item.id) { it.copy(torrent = it.torrent?.copy(uploadLimitBytesPerSec = newLimit)) }
                isEditing = false
            },
            onDismiss = { isEditing = false }
        )
    }
}

@Composable
internal fun TorrentStartSeedingButton(item: DownloadItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    PillButton(
        stringResource(R.string.torrent_start_seeding), Icons.Filled.Upload, filled = false,
        onClick = { TorrentSeeding.startAgain(context, item.id) }, modifier = modifier.fillMaxWidth()
    )
}
