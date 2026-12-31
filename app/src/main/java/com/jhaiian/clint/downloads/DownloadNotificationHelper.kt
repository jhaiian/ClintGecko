package com.jhaiian.clint.downloads

import com.jhaiian.clint.util.formatFileSize

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.ignoreErrors
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.jhaiian.clint.util.get

internal object DownloadNotificationHelper {

    const val DOWNLOAD_GROUP_KEY = "com.jhaiian.clint.downloads.GROUP"
    private const val COMPLETE_TAG = "com.jhaiian.clint.downloads.COMPLETE"
    private const val SEEDING_GROUP_KEY = "com.jhaiian.clint.downloads.SEEDING_GROUP"
    private const val SEEDING_TAG = "com.jhaiian.clint.downloads.SEEDING"
    private const val ACTION_OPEN_DOWNLOAD = "com.jhaiian.clint.downloads.OPEN"
    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    private const val PROGRESS_NOTIFY_INTERVAL_MS = 1000L
    private const val GLOBAL_WINDOW_MS = 1000L
    private const val GLOBAL_PROGRESS_POSTS_PER_WINDOW = 4
    private const val REPOST_DELAY_MS = 1500L

    private val lastProgressPostAt = ConcurrentHashMap<Int, Long>()
    private val seedingTexts = ConcurrentHashMap<Int, String>()
    private val recentPosts = ArrayDeque<Long>()

    private fun recordPost(enforceLimit: Boolean): Boolean = synchronized(recentPosts) {
        val now = SystemClock.elapsedRealtime()
        while (recentPosts.isNotEmpty() && now - recentPosts.first() >= GLOBAL_WINDOW_MS) recentPosts.removeFirst()
        val withinBudget = recentPosts.size < GLOBAL_PROGRESS_POSTS_PER_WINDOW
        if (withinBudget || !enforceLimit) recentPosts.addLast(now)
        withinBudget
    }

    private fun takeGlobalSlot(force: Boolean): Boolean = recordPost(enforceLimit = !force)

    private fun stateKey(item: DownloadItem): String = "${item.status}|${item.wait}"

    private fun isStillWorking(id: Int): Boolean {
        val status = ClintDownloadManager.downloadsFlow.value.firstOrNull { it.id == id }?.status ?: return false
        return status in DownloadStatus.ACTIVELY_WORKING
    }

    private fun shouldPostProgress(id: Int): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastProgressPostAt[id]
        if (last != null && now - last < PROGRESS_NOTIFY_INTERVAL_MS) return false
        if (!isStillWorking(id)) return false
        if (!takeGlobalSlot(force = false)) return false
        lastProgressPostAt[id] = now
        return true
    }

    fun showProgressNotificationThrottled(context: Context, item: DownloadItem) {
        if (shouldPostProgress(item.id)) postProgressNotification(context, item)
    }

    fun showCopyingTempNotificationThrottled(context: Context, item: DownloadItem) {
        if (shouldPostProgress(item.id)) postCopyingTempNotification(context, item)
    }

    private fun notifyReplacing(nm: NotificationManager, item: DownloadItem, notification: Notification) {
        val calm = takeGlobalSlot(force = true)
        nm.cancel(item.id)
        nm.notify(item.id, notification)
        if (calm) return
        val expected = stateKey(item)
        ClintDownloadManager.applicationScope.launch {
            delay(REPOST_DELAY_MS)
            val latest = ClintDownloadManager.downloadsFlow.value.firstOrNull { it.id == item.id } ?: return@launch
            if (!ClintDownloadManager.isRemoved(item.id) && stateKey(latest) == expected) {
                takeGlobalSlot(force = true)
                nm.notify(item.id, notification)
            }
        }
    }

    fun cancelCompleteNotification(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java).cancel(COMPLETE_TAG, id)
    }

    fun createNotificationChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val progressChannel = NotificationChannel(
            ClintDownloadManager.CHANNEL_ID,
            context.getString(R.string.download_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.download_notification_channel_desc)
            setSound(null, null)
        }
        nm.createNotificationChannel(progressChannel)
        val eventChannel = NotificationChannel(
            ClintDownloadManager.EVENT_CHANNEL_ID,
            context.getString(R.string.download_event_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.download_event_notification_channel_desc)
        }
        nm.createNotificationChannel(eventChannel)
        val seedingChannel = NotificationChannel(
            ClintDownloadManager.SEEDING_CHANNEL_ID,
            context.getString(R.string.torrent_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.torrent_notification_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        nm.createNotificationChannel(seedingChannel)
    }

    private fun summaryText(context: Context, workload: DownloadWorkload): String {
        if (workload.isEmpty) return context.getString(R.string.download_foreground_notification_text)
        return listOf(
            R.plurals.download_notification_group_summary to workload.downloading,
            R.plurals.torrent_notification_seeding to workload.seeding
        ).filter { (_, count) -> count > 0 }
            .joinToString("  \u2022  ") { (text, count) -> context.resources.getQuantityString(text, count, count) }
    }

    fun buildSummaryNotification(context: Context, workload: DownloadWorkload): Notification {
        val downloadsPi = downloadsListPendingIntent(context)
        return NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setContentTitle(context.getString(R.string.download_foreground_notification_title))
            .setContentText(summaryText(context, workload))
            .setSmallIcon(R.drawable.ic_notification_24)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(downloadsPi)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .setGroupSummary(true)
            .build()
    }

    fun buildSeedingSummaryNotification(context: Context, seeding: Int): Notification {
        val text = if (seeding == 0) context.getString(R.string.torrent_status_seeding_waiting)
        else context.resources.getQuantityString(R.plurals.torrent_notification_seeding, seeding, seeding)
        return NotificationCompat.Builder(context, ClintDownloadManager.SEEDING_CHANNEL_ID)
            .setContentTitle(context.getString(R.string.download_foreground_notification_title))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(downloadsListPendingIntent(context))
            .setGroup(SEEDING_GROUP_KEY)
            .setGroupSummary(true)
            .build()
    }

    fun showQueuedNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        takeGlobalSlot(force = true)
        val nm = context.getSystemService(NotificationManager::class.java)
        val builder = NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(context.getString(R.string.download_status_queued))
            .setGroup(DOWNLOAD_GROUP_KEY)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(0, 0, false)
        if (appearance(context).notifActions) {
            builder.addAction(0, context.getString(R.string.action_pause), pausePendingIntent(context, item.id))
        }
        nm.notify(item.id, builder.build())
    }

    fun showProgressNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        takeGlobalSlot(force = true)
        postProgressNotification(context, item)
    }

    private fun postProgressNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        val appearance = appearance(context)
        lastProgressPostAt[item.id] = SystemClock.elapsedRealtime()
        val nm = context.getSystemService(NotificationManager::class.java)

        val statusText: String
        val metaText: String?
        val indeterminate: Boolean
        val progress: Int
        val showPause: Boolean

        when (item.status) {
            DownloadStatus.CONNECTING -> {
                val sizeStr = if (item.totalBytes > 0) formatFileSize(item.totalBytes) else null
                val connecting = torrentStageLabel(context, item) ?: context.getString(R.string.download_status_connecting)
                statusText = sizeStr ?: connecting
                metaText = if (sizeStr != null) connecting else null
                indeterminate = true
                progress = 0
                showPause = true
            }
            DownloadStatus.RETRYING -> {
                val pct = item.progressPercent
                val sizeStr = when {
                    item.bytesDownloaded > 0 && pct >= 0 && item.totalBytes > 0 ->
                        context.getString(R.string.download_status_progress, pct, formatFileSize(item.bytesDownloaded), formatFileSize(item.totalBytes))
                    item.bytesDownloaded > 0 && pct >= 0 ->
                        context.getString(R.string.download_status_progress_unknown_total, pct, formatFileSize(item.bytesDownloaded))
                    item.bytesDownloaded > 0 ->
                        context.getString(R.string.download_status_progress_indeterminate, formatFileSize(item.bytesDownloaded))
                    item.totalBytes > 0 -> formatFileSize(item.totalBytes)
                    else -> null
                }
                val retryStr = if (item.retryDelaySec > 0)
                    context.getString(R.string.download_status_retrying_in, item.retryDelaySec)
                else
                    context.getString(R.string.download_status_retrying)
                statusText = sizeStr ?: retryStr
                metaText = if (sizeStr != null) retryStr else null
                indeterminate = true
                progress = 0
                showPause = true
            }
            DownloadStatus.DECRYPTING -> {
                val total = item.segmentsTotal.coerceAtLeast(1)
                statusText = context.getString(R.string.download_status_decrypting)
                metaText = context.getString(R.string.download_status_segment_progress, item.segmentsCompleted, item.segmentsTotal)
                indeterminate = false
                progress = item.segmentsCompleted * 100 / total
                showPause = false
            }
            DownloadStatus.MUXING -> {
                statusText = muxStatusLabel(context, item)
                metaText = null
                val muxFraction = muxProgressFraction(item)
                indeterminate = muxFraction == null
                progress = ((muxFraction ?: 0f) * 100).toInt()
                showPause = false
            }
            DownloadStatus.CONVERTING -> {
                val pct = item.muxProgress
                statusText = context.getString(R.string.download_status_converting, pct)
                metaText = null
                indeterminate = pct <= 0
                progress = pct
                showPause = false
            }
            else -> {
                val pct = item.shownPercent
                val downloaded = formatFileSize(item.bytesDownloaded)
                statusText = torrentStageLabel(context, item) ?: if (pct >= 0) {
                    if (item.totalBytes > 0)
                        context.getString(R.string.download_status_progress, pct, downloaded, formatFileSize(item.totalBytes))
                    else
                        context.getString(R.string.download_status_progress_unknown_total, pct, downloaded)
                } else {
                    context.getString(R.string.download_status_progress_indeterminate, downloaded)
                }
                val speedEtaText = if (appearance.notifSpeed) buildSpeedEtaText(context, item) else null
                val segmentText = if (item.segmentsTotal > 0) context.getString(R.string.download_status_segment_progress, item.segmentsCompleted, item.segmentsTotal) else null
                val combinedMeta = listOfNotNull(streamStageLabel(context, item), segmentText, speedEtaText)
                metaText = if (combinedMeta.isEmpty()) null else combinedMeta.joinToString("  \u2022  ")
                indeterminate = pct < 0
                progress = pct.coerceAtLeast(0)
                showPause = item.resumable
            }
        }

        val downloadsPi = downloadsListPendingIntent(context)

        val contentText = if (metaText != null) "$statusText  \u2022  $metaText" else statusText

        if (appearance.notifLiveUpdate && canPostLiveUpdates(context)) {
            val posted = runCatching {
                postLiveProgressNotification(
                    context, nm, item, appearance, contentText,
                    progress, indeterminate, showPause, downloadsPi
                )
            }.isSuccess
            if (posted) return
        }

        val builder = NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .setContentIntent(downloadsPi)

        if (appearance.notifProgress) {
            builder.setProgress(100, progress, indeterminate)
        }

        if (showPause && appearance.notifActions) {
            builder.addAction(0, context.getString(R.string.action_pause), pausePendingIntent(context, item.id))
        }

        nm.notify(item.id, builder.build())
    }

    fun showAllocationNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        takeGlobalSlot(force = true)
        val nm = context.getSystemService(NotificationManager::class.java)
        val pct = item.allocationProgress
        val allocStr = context.getString(R.string.download_status_allocating, pct)
        val contentText = if (item.totalBytes > 0)
            "${formatFileSize(item.totalBytes)}  \u2022  $allocStr"
        else
            allocStr
        NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, pct, pct == 0)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .build()
            .let { nm.notify(item.id, it) }
    }

    fun showCopyingTempNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        takeGlobalSlot(force = true)
        postCopyingTempNotification(context, item)
    }

    private fun postCopyingTempNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        lastProgressPostAt[item.id] = SystemClock.elapsedRealtime()
        val nm = context.getSystemService(NotificationManager::class.java)
        val progress = item.copyProgress
        NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(context.getString(R.string.download_copying_temp_notification, progress))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, progress, progress == 0)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .build()
            .let { nm.notify(item.id, it) }
    }

    fun showDeletingTempNotification(context: Context, item: DownloadItem) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        takeGlobalSlot(force = true)
        val nm = context.getSystemService(NotificationManager::class.java)
        NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(context.getString(R.string.download_deleting_temp_notification))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(0, 0, true)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .build()
            .let { nm.notify(item.id, it) }
    }

    fun showStoppedNotification(context: Context, item: DownloadItem) {
        when {
            item.status == DownloadStatus.QUEUED -> showQueuedNotification(context, item)
            item.status != DownloadStatus.PAUSED -> Unit
            else -> when (item.wait) {
                DownloadWait.NETWORK -> showWaitingNetworkNotification(context, item)
                DownloadWait.UNMETERED -> showWaitingUnmeteredNotification(context, item)
                DownloadWait.VPN -> showWaitingVpnNotification(context, item)
                DownloadWait.SCHEDULE -> showWaitingScheduleNotification(context, item)
                DownloadWait.CUSTOM_SCHEDULE -> showWaitingCustomScheduleNotification(context, item)
                DownloadWait.NONE, DownloadWait.SYSTEM -> showPausedNotification(context, item)
            }
        }
    }

    private fun showPausedNotification(context: Context, item: DownloadItem) {
        showWaitingStateNotification(
            context, item,
            label = context.getString(R.string.download_notification_paused),
            includeElapsed = true,
            actionLabel = context.getString(R.string.action_resume),
            actionPendingIntent = resumePendingIntent(context, item.id)
        )
    }

    private fun showWaitingUnmeteredNotification(context: Context, item: DownloadItem) {
        showWaitingStateNotification(
            context, item,
            label = context.getString(R.string.download_notification_waiting_unmetered),
            includeElapsed = true,
            actionLabel = context.getString(R.string.action_pause),
            actionPendingIntent = pausePendingIntent(context, item.id)
        )
    }

    private fun showWaitingVpnNotification(context: Context, item: DownloadItem) {
        showWaitingStateNotification(
            context, item,
            label = context.getString(R.string.torrent_status_waiting_vpn),
            includeElapsed = true,
            actionLabel = context.getString(R.string.action_pause),
            actionPendingIntent = pausePendingIntent(context, item.id)
        )
    }

    private fun showWaitingNetworkNotification(context: Context, item: DownloadItem) {
        showWaitingStateNotification(
            context, item,
            label = context.getString(R.string.download_notification_waiting_network),
            includeElapsed = true,
            actionLabel = context.getString(R.string.action_pause),
            actionPendingIntent = pausePendingIntent(context, item.id)
        )
    }

    private fun showWaitingScheduleNotification(context: Context, item: DownloadItem) {
        showWaitingStateNotification(
            context, item,
            label = context.getString(R.string.download_notification_waiting_schedule),
            includeElapsed = true,
            actionLabel = context.getString(R.string.action_pause),
            actionPendingIntent = pausePendingIntent(context, item.id)
        )
    }

    private fun showWaitingCustomScheduleNotification(context: Context, item: DownloadItem) {
        showWaitingStateNotification(
            context, item,
            label = context.getString(
                R.string.download_notification_waiting_custom_schedule,
                formatScheduledDateTime(context, item.scheduledStartAtMillis)
            ),
            includeElapsed = false,
            actionLabel = context.getString(R.string.action_pause),
            actionPendingIntent = pausePendingIntent(context, item.id)
        )
    }

    private fun showWaitingStateNotification(
        context: Context,
        item: DownloadItem,
        label: String,
        includeElapsed: Boolean,
        actionLabel: String,
        actionPendingIntent: PendingIntent
    ) {
        if (ClintDownloadManager.isRemoved(item.id)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        val pct = item.progressPercent
        val progressText = buildPausedProgressText(context, item)
        val metaLabel = if (includeElapsed) {
            val elapsedSec = item.activeElapsedMs / 1000L
            if (elapsedSec >= 1L) "$label  \u2022  ${formatElapsed(elapsedSec)}" else label
        } else label
        val contentText = if (progressText != null) "$progressText  \u2022  $metaLabel" else metaLabel

        val appearance = appearance(context)
        val builder = NotificationCompat.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .setContentTitle(item.filename)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
        if (appearance.notifProgress) {
            builder.setProgress(100, pct.coerceAtLeast(0), false)
        }
        if (appearance.notifActions) {
            builder.addAction(0, actionLabel, actionPendingIntent)
        }
        notifyReplacing(nm, item, builder.build())
    }

    fun showCompleteNotification(context: Context, item: DownloadItem) {
        lastProgressPostAt.remove(item.id)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (item.file == null && item.contentUri == null) {
            nm.cancel(item.id)
            return
        }

        nm.cancel(item.id)

        if (!isPushEnabled(context)) return

        val openIntent = Intent(context, DownloadsActivity::class.java).apply {
            action = ACTION_OPEN_DOWNLOAD
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(DownloadsActivity.EXTRA_OPEN_ID, item.id)
        }
        val openPi = PendingIntent.getActivity(
            context, item.id, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val downloadsPi = downloadsListPendingIntent(context)

        val appearance = appearance(context)
        val builder = NotificationCompat.Builder(
            context,
            if (appearance.notifQuietComplete) ClintDownloadManager.CHANNEL_ID else ClintDownloadManager.EVENT_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(
                context.getString(
                    if (item.torrent?.seeding == true) R.string.torrent_notification_complete_seeding else R.string.download_notification_complete
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(downloadsPi)
        if (appearance.notifActions) {
            builder.addAction(0, context.getString(R.string.action_open), openPi)
        }
        takeGlobalSlot(force = true)
        nm.notify(COMPLETE_TAG, item.id, builder.build())
    }

    fun showSeedingNotification(context: Context, item: DownloadItem) {
        val source = item.torrent ?: return
        val live = item.torrentLive ?: return
        if (ClintDownloadManager.isRemoved(item.id)) return
        val appearance = appearance(context)
        val text = listOfNotNull(
            torrentStageLabel(context, item) ?: context.getString(R.string.torrent_status_seeding),
            if (appearance.notifSpeed) context.getString(R.string.torrent_speed_upload, formatFileSize(live.uploadBytesPerSec)) else null,
            context.getString(R.string.torrent_uploaded_amount, formatFileSize(source.uploadedBytes))
        ).joinToString("  \u2022  ")
        val shownText = seedingTexts[item.id]
        if (shownText == text) return
        if (!takeGlobalSlot(force = shownText == null) && shownText != null) return
        seedingTexts[item.id] = text
        val builder = NotificationCompat.Builder(context, ClintDownloadManager.SEEDING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setGroup(SEEDING_GROUP_KEY)
            .setContentIntent(downloadsListPendingIntent(context))
        if (appearance.notifActions) {
            builder.addAction(0, context.getString(R.string.torrent_stop_seeding), stopSeedingPendingIntent(context, item.id))
        }
        context.getSystemService(NotificationManager::class.java).notify(SEEDING_TAG, item.id, builder.build())
    }

    fun cancelSeedingNotification(context: Context, id: Int) {
        seedingTexts.remove(id)
        context.getSystemService(NotificationManager::class.java).cancel(SEEDING_TAG, id)
    }

    fun showFailedNotification(context: Context, item: DownloadItem) {
        lastProgressPostAt.remove(item.id)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (!isPushEnabled(context)) {
            nm.cancel(item.id)
            return
        }
        val downloadsPi = downloadsListPendingIntent(context)
        NotificationCompat.Builder(context, ClintDownloadManager.EVENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(context.getString(R.string.download_notification_failed))
            .setGroup(DOWNLOAD_GROUP_KEY)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(downloadsPi)
            .build()
            .let { notifyReplacing(nm, item, it) }
    }

    fun showRetryingNotification(context: Context, item: DownloadItem) {
        lastProgressPostAt.remove(item.id)
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancel(item.id)
        if (!isPushEnabled(context)) return
        val downloadsPi = downloadsListPendingIntent(context)
        val retryText = if (item.retryDelaySec > 0)
            context.getString(R.string.download_notification_retrying_in, item.retryDelaySec)
        else
            context.getString(R.string.download_notification_retrying)
        NotificationCompat.Builder(context, ClintDownloadManager.EVENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(retryText)
            .setGroup(DOWNLOAD_GROUP_KEY)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(downloadsPi)
            .build()
            .let {
                takeGlobalSlot(force = true)
                nm.notify(item.id, it)
            }
    }

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.BAKLAVA)
    fun supportsLiveUpdates(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.BAKLAVA)
    fun canPostLiveUpdates(context: Context): Boolean =
        supportsLiveUpdates() &&
            runCatching { context.getSystemService(NotificationManager::class.java).canPostPromotedNotifications() }.getOrDefault(false)

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun postLiveProgressNotification(
        context: Context,
        nm: NotificationManager,
        item: DownloadItem,
        appearance: DownloadAppearance,
        contentText: String,
        progress: Int,
        indeterminate: Boolean,
        showPause: Boolean,
        contentIntent: PendingIntent
    ) {
        val builder = Notification.Builder(context, ClintDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(item.filename)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setContentIntent(contentIntent)

        builder.extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        ignoreErrors { builder.setRequestPromotedOngoing(true) }

        if (!indeterminate) {
            builder.setShortCriticalText("$progress%")
        }

        if (appearance.notifProgress) {
            builder.setStyle(
                Notification.ProgressStyle()
                    .setProgress(progress)
                    .setProgressIndeterminate(indeterminate)
            )
        } else {
            builder.setStyle(Notification.BigTextStyle().bigText(contentText))
        }

        if (showPause && appearance.notifActions) {
            builder.addAction(
                liveAction(context, android.R.drawable.ic_media_pause, R.string.action_pause, pausePendingIntent(context, item.id))
            )
        }

        nm.notify(item.id, builder.build())
    }

    private fun liveAction(context: Context, iconRes: Int, labelRes: Int, intent: PendingIntent): Notification.Action =
        Notification.Action.Builder(Icon.createWithResource(context, iconRes), context.getString(labelRes), intent).build()

    private fun appearance(context: Context): DownloadAppearance =
        DownloadAppearance.read(PreferenceManager.getDefaultSharedPreferences(context))

    private fun isPushEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.PUSH_NOTIFICATIONS]

    private fun downloadsListPendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, DownloadsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun pausePendingIntent(context: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, id,
            Intent(context, DownloadActionReceiver::class.java).apply {
                action = DownloadActionReceiver.ACTION_PAUSE
                putExtra(DownloadActionReceiver.EXTRA_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun resumePendingIntent(context: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, id,
            Intent(context, DownloadActionReceiver::class.java).apply {
                action = DownloadActionReceiver.ACTION_RESUME
                putExtra(DownloadActionReceiver.EXTRA_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun stopSeedingPendingIntent(context: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, id,
            Intent(context, DownloadActionReceiver::class.java).apply {
                action = DownloadActionReceiver.ACTION_STOP_SEEDING
                putExtra(DownloadActionReceiver.EXTRA_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun buildPausedProgressText(context: Context, item: DownloadItem): String? {
        val pct = item.progressPercent
        return when {
            pct >= 0 && item.totalBytes > 0 ->
                context.getString(R.string.download_status_progress, pct, formatFileSize(item.bytesDownloaded), formatFileSize(item.totalBytes))
            pct >= 0 ->
                context.getString(R.string.download_status_progress_unknown_total, pct, formatFileSize(item.bytesDownloaded))
            item.bytesDownloaded > 0 ->
                context.getString(R.string.download_status_progress_indeterminate, formatFileSize(item.bytesDownloaded))
            else -> null
        }
    }

    private fun buildSpeedEtaText(context: Context, item: DownloadItem): String? {
        val speed = item.speedBytesPerSec
        val elapsedMs = item.activeElapsedMs +
                if (item.activeStartedAt > 0L) System.currentTimeMillis() - item.activeStartedAt else 0L
        val elapsedStr = if (elapsedMs >= 1000L) formatElapsed(elapsedMs / 1000L) else null
        if (speed <= 0L) return elapsedStr
        val eta = DownloadEta.secondsLeft(item)
        val speedEta = if (eta == null) context.getString(R.string.download_speed_only, formatFileSize(speed))
        else context.getString(R.string.download_speed_eta, formatFileSize(speed), formatEta(context, eta))
        return if (elapsedStr != null) "$speedEta  \u2022  $elapsedStr" else speedEta
    }

    private fun formatElapsed(seconds: Long): String = when {
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }

}
