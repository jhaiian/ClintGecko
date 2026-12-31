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
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadWait
import com.jhaiian.clint.downloads.PillButton
import com.jhaiian.clint.downloads.StatChip
import com.jhaiian.clint.downloads.seedingChips
import com.jhaiian.clint.downloads.torrentStageLabel
import com.jhaiian.clint.ui.theme.LocalClintColors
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

@StringRes
private fun waitReason(wait: DownloadWait, isPaused: Boolean): Int? = when (wait) {
    DownloadWait.NETWORK -> R.string.download_paused_waiting_network
    DownloadWait.UNMETERED -> R.string.download_paused_waiting_unmetered
    DownloadWait.VPN -> R.string.torrent_status_waiting_vpn
    DownloadWait.SCHEDULE -> R.string.download_paused_waiting_schedule
    DownloadWait.SYSTEM -> if (isPaused) R.string.torrent_seeding_paused else R.string.torrent_seeding_suspended
    DownloadWait.NONE, DownloadWait.CUSTOM_SCHEDULE -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TorrentSeedingCard(item: DownloadItem, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val wait by produceState(DownloadWait.NONE, item) {
        while (!item.isSeeding) {
            value = withContext(Dispatchers.Default) { TorrentSeeding.waitFor(context, item) }
            delay(WAIT_REFRESH_MS)
        }
        value = DownloadWait.NONE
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
                waitReason(wait, TorrentSeeding.isPaused(context))?.let {
                    Text(stringResource(it), color = colors.onSurface, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
                Text(stringResource(R.string.torrent_seeding_explanation), color = colors.secondaryText, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            seedingChips(context, item).forEach { StatChip(it.text, it.icon, it.emphasized) }
        }
        if (wait == DownloadWait.SYSTEM) {
            PillButton(
                stringResource(R.string.downloads_action_resume), Icons.Filled.PlayArrow, filled = true,
                onClick = { TorrentSeeding.resumeByUser(context) }, modifier = Modifier.fillMaxWidth()
            )
        }
        PillButton(
            stringResource(R.string.torrent_stop_seeding), Icons.Filled.Stop, filled = false,
            onClick = { TorrentSeeding.stop(item.id) }, modifier = Modifier.fillMaxWidth()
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
