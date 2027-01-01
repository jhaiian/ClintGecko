package com.jhaiian.clint.downloads.torrent

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.PropRow
import com.jhaiian.clint.downloads.PropSection
import com.jhaiian.clint.downloads.formatElapsed
import com.jhaiian.clint.downloads.formatPropTimestamp
import com.jhaiian.clint.downloads.resolvePropertiesPath
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.copyToClipboard
import com.jhaiian.clint.util.formatFileSize
import java.util.Locale

private class InfoRow(@StringRes val label: Int, val value: String?)

@Composable
internal fun TorrentInfoTab(download: DownloadItem, source: TorrentSource, snapshot: TorrentSnapshot) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        InfoSection(R.string.download_props_section_transfer, transferRows(download, source, snapshot))
        InfoSection(R.string.download_props_section_file, fileRows(download, source, snapshot.about))
        InfoSection(R.string.torrent_info_section_about, aboutRows(source, snapshot.about))
    }
}

@Composable
private fun transferRows(download: DownloadItem, source: TorrentSource, snapshot: TorrentSnapshot): List<InfoRow> {
    val isComplete = download.status == DownloadStatus.COMPLETE
    val received = download.bytesDownloaded
    val ratio = if (received > 0L) decimal(source.uploadedBytes.toDouble() / received) else null
    val averageSpeed = download.averageSpeedBytesPerSec()
    val runningMs = if (download.activeStartedAt > 0L) System.currentTimeMillis() - download.activeStartedAt else 0L
    val activeSeconds = (download.activeElapsedMs + runningMs) / 1000L
    val stats = snapshot.stats
    val about = snapshot.about
    return listOf(
        InfoRow(
            R.string.download_props_label_downloaded,
            if (download.totalBytes > 0L) stringResource(R.string.downloads_bytes_of, formatFileSize(received), formatFileSize(download.totalBytes))
            else formatFileSize(received)
        ),
        InfoRow(R.string.torrent_props_label_uploaded, formatFileSize(source.uploadedBytes)),
        InfoRow(R.string.torrent_info_ratio, ratio),
        InfoRow(
            R.string.torrent_info_pieces,
            if (about != null && source.pieceCount > 0) stringResource(
                R.string.torrent_info_pieces_value, source.piecesDone, source.pieceCount, formatFileSize(about.pieceBytes)
            ) else null
        ),
        InfoRow(R.string.torrent_info_copies, stats?.copiesAvailable?.takeIf { it >= 0f }?.let { decimal(it.toDouble()) }),
        InfoRow(R.string.torrent_info_full_copy_seen, stats?.fullCopySeenAt?.takeIf { it > 0L && !isComplete }?.let(::formatPropTimestamp)),
        InfoRow(R.string.torrent_info_wasted, stats?.wastedBytes?.takeIf { it > 0L }?.let(::formatFileSize)),
        InfoRow(R.string.download_props_label_avg_speed, speedText(averageSpeed)),
        InfoRow(R.string.torrent_download_limit_title, if (isComplete) null else speedText(download.speedLimitBytesPerSec)),
        InfoRow(R.string.torrent_upload_limit_title, speedText(source.uploadLimitBytesPerSec)),
        InfoRow(R.string.download_props_label_active_time, activeSeconds.takeIf { it > 0L }?.let(::formatElapsed))
    )
}

@Composable
private fun speedText(bytesPerSec: Long): String? =
    if (bytesPerSec > 0L) stringResource(R.string.download_speed_only, formatFileSize(bytesPerSec)) else null

@Composable
private fun fileRows(download: DownloadItem, source: TorrentSource, about: TorrentAbout?): List<InfoRow> {
    val context = LocalContext.current
    val dash = stringResource(R.string.download_props_dash)
    val path = remember(download.filename, download.contentUri, download.locationMode, download.customLocationUri, download.file) {
        resolvePropertiesPath(context, download, dash)
    }
    val showsOrder = download.status != DownloadStatus.COMPLETE
    return listOf(
        InfoRow(R.string.download_props_label_path, path),
        InfoRow(R.string.torrent_info_total_size, about?.let { formatFileSize(it.totalBytes) }),
        InfoRow(
            R.string.torrent_props_label_files,
            if (source.multiFile) stringResource(R.string.torrent_props_files_value, source.selectedCount, source.fileCount) else null
        ),
        InfoRow(R.string.torrent_sequential_title, if (showsOrder) yesOrNo(source.order.sequential) else null),
        InfoRow(R.string.torrent_edges_first_title, if (showsOrder) yesOrNo(source.order.edgesFirst) else null),
        InfoRow(R.string.download_props_label_date_added, timestamp(download.startedAt)),
        InfoRow(R.string.download_props_label_date_completed, timestamp(download.completedAt))
    )
}

@Composable
private fun aboutRows(source: TorrentSource, about: TorrentAbout?): List<InfoRow> = listOf(
    InfoRow(R.string.torrent_info_comment, about?.comment),
    InfoRow(R.string.torrent_info_created, about?.let { timestamp(it.createdAt) }),
    InfoRow(R.string.torrent_info_created_with, about?.createdBy),
    InfoRow(R.string.torrent_info_private, about?.let { yesOrNo(it.isPrivate) }),
    InfoRow(R.string.torrent_info_hash, source.infoHash),
    InfoRow(R.string.torrent_info_magnet, source.magnet)
)

@Composable
private fun InfoSection(@StringRes title: Int, rows: List<InfoRow>) {
    val context = LocalContext.current
    PropSection(stringResource(title))
    SettingsSection(LocalClintColors.current.dialogSectionBackground) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            rows.forEach { row ->
                val value = row.value
                if (!value.isNullOrBlank()) {
                    PropRow(stringResource(row.label), value) {
                        context.copyToClipboard("", value, context.getString(R.string.download_props_copied))
                    }
                }
            }
        }
    }
}

@Composable
private fun yesOrNo(value: Boolean): String = stringResource(if (value) R.string.download_props_yes else R.string.download_props_no)

private fun timestamp(millis: Long): String? = if (millis > 0L) formatPropTimestamp(millis) else null

private fun decimal(value: Double): String = String.format(Locale.getDefault(), "%.2f", value)
