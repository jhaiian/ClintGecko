package com.jhaiian.clint.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadActionReceiver
import com.jhaiian.clint.downloads.DownloadEta
import com.jhaiian.clint.downloads.DownloadFolderActivity
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadWait
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.downloads.formatEta
import com.jhaiian.clint.downloads.formatScheduledDateTime
import com.jhaiian.clint.downloads.muxProgressFraction
import com.jhaiian.clint.downloads.muxStatusLabel
import com.jhaiian.clint.downloads.sourceHost
import com.jhaiian.clint.downloads.torrentStageLabel
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.util.LocaleHelper
import com.jhaiian.clint.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ITEMS = 30

private class RowToggle(val resume: Boolean, val intent: Intent)

private class WidgetDownload(
    val id: Long,
    val name: String,
    val status: String?,
    val progressText: String?,
    val fraction: Float?,
    val toggle: RowToggle?,
    val folder: Intent
)

private class DownloadsWidgetState(
    val title: String,
    val summary: String?,
    val items: List<WidgetDownload>,
    val emptyText: String,
    val openIntent: Intent,
    val pauseLabel: String,
    val resumeLabel: String,
    val folderLabel: String,
    val palette: WidgetPalette
)

class DownloadsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        ClintDownloadManager.init(context).join()
        val localized = LocaleHelper.wrapContext(context)
        val state = withContext(Dispatchers.Default) { loadState(context, localized) }
        provideContent { DownloadsWidgetContent(state) }
    }
}

class DownloadsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DownloadsWidget()
}

private fun loadState(context: Context, localized: Context): DownloadsWidgetState {
    val profileId = ActiveProfile.id(context)
    val active = ClintDownloadManager.downloadsFlow.value
        .filter { it.status in DownloadStatus.NOT_FINISHED && !it.isIncognito && it.profileId == profileId }
        .sortedWith(compareBy<DownloadItem> { statusRank(it.status) }.thenBy { it.queueOrder })
    val totalSpeed = active.filter { it.status == DownloadStatus.DOWNLOADING }.sumOf { it.speedBytesPerSec }
    return DownloadsWidgetState(
        title = localized.getString(R.string.downloads_title),
        summary = totalSpeed.takeIf { it > 0L }?.let { localized.getString(R.string.download_speed_only, formatFileSize(it)) },
        items = active.take(MAX_ITEMS).map { item -> widgetDownload(context, localized, item) },
        emptyText = localized.getString(R.string.downloads_widget_empty),
        openIntent = Intent(context, DownloadsActivity::class.java),
        pauseLabel = localized.getString(R.string.action_pause),
        resumeLabel = localized.getString(R.string.action_resume),
        folderLabel = localized.getString(R.string.download_menu_open_folder),
        palette = widgetPalette(context)
    )
}

private fun statusRank(status: DownloadStatus): Int = when (status) {
    in DownloadStatus.ACTIVELY_WORKING -> 0
    DownloadStatus.QUEUED -> 1
    else -> 2
}

private fun widgetDownload(context: Context, localized: Context, item: DownloadItem) = WidgetDownload(
    id = item.id.toLong(),
    name = item.filename,
    status = statusLine(localized, item),
    progressText = progressText(localized, item),
    fraction = progressFraction(item),
    toggle = toggleFor(context, item),
    folder = DownloadFolderActivity.intentFor(context, item)
)

private fun toggleFor(context: Context, item: DownloadItem): RowToggle? {
    val pausable = when (item.status) {
        in DownloadStatus.TRANSFER_PHASE -> item.resumable || item.bytesDownloaded == 0L
        DownloadStatus.QUEUED -> true
        DownloadStatus.PAUSED -> item.isWaiting
        else -> return null
    }
    val resume = item.status == DownloadStatus.PAUSED && !item.isWaiting
    if (!pausable && !resume) return null
    val intent = Intent(context, DownloadActionReceiver::class.java)
        .setAction(if (resume) DownloadActionReceiver.ACTION_RESUME else DownloadActionReceiver.ACTION_PAUSE)
        .putExtra(DownloadActionReceiver.EXTRA_ID, item.id)
    return RowToggle(resume, intent)
}

private fun progressFraction(item: DownloadItem): Float? = when (item.status) {
    DownloadStatus.DECRYPTING -> item.segmentsTotal.takeIf { it > 0 }?.let { item.segmentsCompleted.toFloat() / it }
    DownloadStatus.MUXING -> muxProgressFraction(item)
    DownloadStatus.CONVERTING -> item.muxProgress.takeIf { it > 0 }?.let { it / 100f }
    DownloadStatus.COPYING_TEMP -> item.copyProgress / 100f
    DownloadStatus.ALLOCATING -> item.allocationProgress / 100f
    DownloadStatus.CONNECTING, DownloadStatus.DELETING_TEMP -> null
    DownloadStatus.QUEUED -> 0f
    else -> item.shownPercent.takeIf { it >= 0 }?.let { it / 100f } ?: if (item.status == DownloadStatus.PAUSED) 0f else null
}

private fun statusLine(context: Context, item: DownloadItem): String? = when (item.status) {
    DownloadStatus.DOWNLOADING -> torrentStageLabel(context, item) ?: speedLine(context, item) ?: sourceHost(item)
    DownloadStatus.CONNECTING -> torrentStageLabel(context, item) ?: context.getString(R.string.download_status_connecting)
    DownloadStatus.ALLOCATING -> context.getString(R.string.download_status_allocating, item.allocationProgress)
    DownloadStatus.RETRYING ->
        if (item.retryDelaySec > 0) context.getString(R.string.download_status_retrying_in, item.retryDelaySec)
        else context.getString(R.string.download_status_retrying)
    DownloadStatus.DECRYPTING -> context.getString(R.string.download_status_decrypting)
    DownloadStatus.MUXING -> muxStatusLabel(context, item)
    DownloadStatus.CONVERTING -> context.getString(R.string.download_status_converting, item.muxProgress)
    DownloadStatus.COPYING_TEMP -> context.getString(R.string.download_status_copying_temp, item.copyProgress)
    DownloadStatus.DELETING_TEMP -> context.getString(R.string.download_status_deleting_temp)
    DownloadStatus.QUEUED -> context.getString(R.string.download_status_queued)
    DownloadStatus.PAUSED -> when (item.wait) {
        DownloadWait.NETWORK -> context.getString(R.string.download_paused_waiting_network)
        DownloadWait.UNMETERED -> context.getString(R.string.download_paused_waiting_unmetered)
        DownloadWait.VPN -> context.getString(R.string.torrent_status_waiting_vpn)
        DownloadWait.SCHEDULE -> context.getString(R.string.download_paused_waiting_schedule)
        DownloadWait.CUSTOM_SCHEDULE ->
            context.getString(R.string.download_paused_waiting_custom_schedule, formatScheduledDateTime(context, item.scheduledStartAtMillis))
        DownloadWait.NONE, DownloadWait.SYSTEM -> context.getString(R.string.download_paused)
    }
    else -> null
}

private fun speedLine(context: Context, item: DownloadItem): String? {
    if (item.speedBytesPerSec <= 0L) return null
    val speed = formatFileSize(item.speedBytesPerSec)
    val seconds = DownloadEta.secondsLeft(item) ?: return context.getString(R.string.download_speed_only, speed)
    return context.getString(R.string.download_speed_eta, speed, formatEta(context, seconds))
}

private fun progressText(context: Context, item: DownloadItem): String? {
    if (item.status in DownloadStatus.PROCESSING_PHASE) return null
    val percent = item.progressPercent
    return when {
        percent >= 0 && item.totalBytes > 0 ->
            context.getString(R.string.download_status_progress, percent, formatFileSize(item.bytesDownloaded), formatFileSize(item.totalBytes))
        percent >= 0 -> context.getString(R.string.download_status_progress_unknown_total, percent, formatFileSize(item.bytesDownloaded))
        item.bytesDownloaded > 0 -> context.getString(R.string.download_status_progress_indeterminate, formatFileSize(item.bytesDownloaded))
        item.totalBytes > 0 -> formatFileSize(item.totalBytes)
        else -> null
    }
}

@Composable
private fun DownloadsWidgetContent(state: DownloadsWidgetState) {
    val palette = state.palette
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(palette.background)
            .cornerRadius(24.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .clickable(actionStartActivity(state.openIntent)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.title,
                maxLines = 1,
                style = TextStyle(color = palette.accent, fontSize = 13.sp),
                modifier = GlanceModifier.defaultWeight()
            )
            state.summary?.let {
                Text(text = it, maxLines = 1, style = TextStyle(color = palette.secondaryText, fontSize = 12.sp))
            }
        }
        if (state.items.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize().clickable(actionStartActivity(state.openIntent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.emptyText,
                    style = TextStyle(color = palette.secondaryText, fontSize = 13.sp, textAlign = TextAlign.Center),
                    modifier = GlanceModifier.padding(12.dp)
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(state.items, itemId = { it.id }) { download ->
                    DownloadRow(download, state)
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(download: WidgetDownload, state: DownloadsWidgetState) {
    val palette = state.palette
    Column(modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = download.name,
                    maxLines = 1,
                    style = TextStyle(color = palette.text, fontSize = 14.sp)
                )
                download.status?.let {
                    Text(text = it, maxLines = 1, style = TextStyle(color = palette.secondaryText, fontSize = 12.sp))
                }
            }
            download.toggle?.let { toggle ->
                RowButton(
                    icon = if (toggle.resume) R.drawable.ic_widget_play else R.drawable.ic_widget_pause,
                    label = if (toggle.resume) state.resumeLabel else state.pauseLabel,
                    palette = palette,
                    modifier = GlanceModifier.clickable(actionSendBroadcast(toggle.intent))
                )
            }
            RowButton(
                icon = R.drawable.ic_widget_folder,
                label = state.folderLabel,
                palette = palette,
                modifier = GlanceModifier.clickable(actionStartActivity(download.folder))
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        if (download.fraction != null) {
            LinearProgressIndicator(
                progress = download.fraction.coerceIn(0f, 1f),
                modifier = GlanceModifier.fillMaxWidth(),
                color = palette.accent,
                backgroundColor = palette.field
            )
        } else {
            LinearProgressIndicator(
                modifier = GlanceModifier.fillMaxWidth(),
                color = palette.accent,
                backgroundColor = palette.field
            )
        }
        download.progressText?.let {
            Text(
                text = it,
                maxLines = 1,
                style = TextStyle(color = palette.secondaryText, fontSize = 11.sp),
                modifier = GlanceModifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun RowButton(icon: Int, label: String, palette: WidgetPalette, modifier: GlanceModifier) {
    Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = label,
            modifier = GlanceModifier.size(22.dp),
            colorFilter = ColorFilter.tint(palette.icon)
        )
    }
}
