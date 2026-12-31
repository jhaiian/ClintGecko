package com.jhaiian.clint.downloads

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.jhaiian.clint.downloads.torrent.TorrentSeeding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DownloadTransferJobService : JobService() {

    companion object {
        private const val JOB_ID = 74_210
        private const val PROGRESS_REPORT_MS = 5_000L
        private const val ESTIMATE_STEP_BYTES = 1024L * 1024L
        private const val IDLE_GRACE_MS = 1500L
        private const val NETWORK_WAIT_GRACE_MS = 120_000L

        @Volatile
        private var running = false

        fun ensureRunning(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
            if (running) return true
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return false
            if (scheduler.getPendingJob(JOB_ID) != null) return true
            if (!isAppVisible()) return false
            val remainingBytes = remainingBytes()
            val builder = JobInfo.Builder(JOB_ID, ComponentName(context, DownloadTransferJobService::class.java))
                .setUserInitiated(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            if (remainingBytes > 0L) builder.setEstimatedNetworkBytes(remainingBytes, 0L)
            val job = builder.build()
            val scheduled = runCatching { scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS }.getOrDefault(false)
            DownloadLog.i(DownloadLog.GLOBAL_ID, "SYSTEM") {
                if (scheduled) "Running downloads as a user-initiated data transfer job" else "Could not schedule a data transfer job; using the foreground service"
            }
            return scheduled
        }

        private fun remainingBytes(): Long = ClintDownloadManager.downloadsFlow.value
            .filter { it.status in DownloadStatus.NOT_FINISHED && it.totalBytes > 0L }
            .sumOf { (it.totalBytes - it.bytesDownloaded).coerceAtLeast(0L) }

        private fun downloadedBytes(): Long = ClintDownloadManager.downloadsFlow.value
            .filter { it.status in DownloadStatus.NOT_FINISHED }
            .sumOf { it.bytesDownloaded }

        private fun isAppVisible(): Boolean = runCatching {
            val info = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(info)
            info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
        }.getOrDefault(false)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartJob(params: JobParameters): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        running = true
        ClintDownloadManager.createNotificationChannel(this)
        setNotification(
            params,
            DownloadForegroundService.FOREGROUND_ID,
            DownloadNotificationHelper.buildSummaryNotification(this, DownloadWorkload.of(ClintDownloadManager.downloadsFlow.value)),
            JOB_END_NOTIFICATION_POLICY_REMOVE
        )
        val nm = getSystemService(NotificationManager::class.java)
        scope.launch {
            ClintDownloadManager.init(applicationContext).join()
            if (DownloadNetworkMonitor.isNetworkAvailable(applicationContext)) {
                DownloadLifecycle.resumeWaiting(applicationContext, DownloadWait.NETWORK)
            }
            ClintDownloadManager.downloadsFlow
                .map { DownloadWorkload.of(it) }
                .distinctUntilChanged()
                .collectLatest { workload ->
                    if (!workload.isEmpty) {
                        nm?.notify(DownloadForegroundService.FOREGROUND_ID, DownloadNotificationHelper.buildSummaryNotification(this@DownloadTransferJobService, workload))
                    } else {
                        val waitsForNetwork = DownloadLifecycle.hasWaiting(DownloadWait.NETWORK) || TorrentSeeding.isWaiting()
                        delay(if (waitsForNetwork) NETWORK_WAIT_GRACE_MS else IDLE_GRACE_MS)
                        running = false
                        jobFinished(params, false)
                    }
                }
        }
        scope.launch { reportTransfer(params) }
        return true
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun reportTransfer(params: JobParameters) {
        ClintDownloadManager.init(applicationContext).join()
        var transferred = 0L
        var previous = downloadedBytes()
        var reportedEstimate = 0L
        while (running) {
            delay(PROGRESS_REPORT_MS)
            val downloaded = downloadedBytes()
            if (downloaded > previous) transferred += downloaded - previous
            previous = downloaded
            val estimate = transferred + remainingBytes()
            if (estimate > reportedEstimate + ESTIMATE_STEP_BYTES) {
                reportedEstimate = estimate
                updateEstimatedNetworkBytes(params, estimate, 0L)
            }
            updateTransferredNetworkBytes(params, transferred, 0L)
        }
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running = false
        scope.coroutineContext.cancelChildren()
        val reason = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) params.stopReason else -1
        if (reason == JobParameters.STOP_REASON_CONSTRAINT_CONNECTIVITY) {
            DownloadLog.w(DownloadLog.GLOBAL_ID, "SYSTEM") { "Data transfer job stopped because the network was lost; it runs again when a connection is back" }
            return true
        }
        val stoppedByUser = reason == JobParameters.STOP_REASON_USER
        DownloadLog.w(DownloadLog.GLOBAL_ID, "SYSTEM") { "Data transfer job stopped (reason $reason); pausing resumable downloads" }
        val paused = ClintDownloadManager.downloadsFlow.value
            .filter { it.status in DownloadStatus.ACTIVELY_WORKING && it.resumable }
        val wait = if (stoppedByUser) DownloadWait.NONE else DownloadWait.SYSTEM
        paused.forEach { DownloadLifecycle.pause(applicationContext, it.id, wait) }
        TorrentSeeding.suspendAll()
        val keepUnresumable = !stoppedByUser && DownloadForegroundService.hasUnresumableTransfer()
        if (keepUnresumable) {
            val handedOff = DownloadForegroundService.startService(applicationContext)
            DownloadLog.w(DownloadLog.GLOBAL_ID, "SYSTEM") {
                if (handedOff) "Moved downloads that cannot resume to the foreground service so they keep running"
                else "Could not start the foreground service; downloads that cannot resume will continue in a background job"
            }
            if (!handedOff) DownloadBackgroundJobService.schedule(applicationContext)
        }
        if (!stoppedByUser && (paused.isNotEmpty() || TorrentSeeding.hasTorrents())) DownloadBackgroundJobService.schedule(applicationContext)
        return false
    }

    override fun onDestroy() {
        running = false
        scope.coroutineContext.cancelChildren()
        super.onDestroy()
    }
}
