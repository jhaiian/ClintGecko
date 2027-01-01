package com.jhaiian.clint.downloads.torrent

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadActionReceiver
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadNotificationHelper
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.util.formatFileSize

internal data class TorrentSeedingNotice(
    private val title: String,
    private val status: String,
    private val details: String,
    private val isPaused: Boolean,
    private val hasActions: Boolean,
    private val isCreating: Boolean
) {
    fun build(context: Context, startedAt: Long): Notification {
        val builder = NotificationCompat.Builder(context, ClintDownloadManager.SEEDING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(title)
            .setContentText(status)
            .setSubText(status)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details.ifEmpty { status }))
            .setWhen(startedAt)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(
                if (isCreating) TorrentCreatorNotice.openIntent(context) else DownloadNotificationHelper.downloadsListPendingIntent(context)
            )
        if (hasActions) {
            if (isPaused) {
                builder.addAction(0, context.getString(R.string.downloads_resume_all), actionIntent(context, DownloadActionReceiver.ACTION_RESUME_SEEDING))
            } else {
                builder.addAction(0, context.getString(R.string.downloads_pause_all), actionIntent(context, DownloadActionReceiver.ACTION_PAUSE_SEEDING))
            }
            builder.addAction(0, context.getString(R.string.torrent_stop_seeding), actionIntent(context, DownloadActionReceiver.ACTION_STOP_SEEDING))
        }
        return builder.build()
    }

    companion object {
        private const val MAX_LINES = 8

        fun of(context: Context, items: List<DownloadItem>, creating: TorrentCreation.Working?): TorrentSeedingNotice {
            val appearance = DownloadNotificationHelper.appearance(context)
            val isPaused = TorrentSeeding.isPaused(context)
            val checking = items.firstOrNull { it.isChecking }
            val creatingLabel = creating?.let { context.getString(R.string.torrent_create_progress, it.percent) }
            return TorrentSeedingNotice(
                title = when {
                    creatingLabel != null -> creatingLabel
                    checking != null -> label(context, checking, isPaused)
                    appearance.notifSpeed && !isPaused -> speeds(context, items)
                    else -> context.getString(R.string.torrent_notification_channel_name)
                },
                status = creating?.name ?: checking?.filename ?: status(context, items.count { it.isSeeding }, isPaused),
                details = listOfNotNull(creating?.let { "$creatingLabel - ${it.name}" })
                    .plus(items.filter { it.torrent?.seeding == true || it.isChecking }.map { "${label(context, it, isPaused)} - ${it.filename}" })
                    .take(MAX_LINES)
                    .joinToString("\n"),
                isPaused = isPaused,
                hasActions = appearance.notifActions && items.any { it.torrent?.seeding == true },
                isCreating = creating != null
            )
        }

        private fun speeds(context: Context, items: List<DownloadItem>): String {
            val downloading = items.filter { it.isTorrent && it.status == DownloadStatus.DOWNLOADING }
            val uploading = downloading + items.filter { it.isSeeding }
            return context.getString(
                R.string.torrent_notification_speeds,
                formatFileSize(downloading.sumOf { it.speedBytesPerSec }),
                formatFileSize(uploading.sumOf { it.torrentLive?.uploadBytesPerSec ?: 0L })
            )
        }

        private fun status(context: Context, seeding: Int, isPaused: Boolean): String = when {
            isPaused -> context.getString(R.string.download_paused)
            seeding == 0 -> context.getString(R.string.torrent_status_seeding_waiting)
            else -> context.getString(R.string.torrent_notification_seeding_count, seeding)
        }

        private fun label(context: Context, item: DownloadItem, isPaused: Boolean): String = when {
            item.isChecking -> context.getString(R.string.torrent_status_checking, item.shownPercent)
            isPaused -> context.getString(R.string.download_paused)
            item.isSeeding -> context.getString(R.string.torrent_status_seeding)
            else -> context.getString(R.string.torrent_status_seeding_waiting)
        }

        private fun actionIntent(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context, 0,
                Intent(context, DownloadActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
