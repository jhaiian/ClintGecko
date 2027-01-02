package com.jhaiian.clint.util

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.work.WorkManager
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadForegroundService
import com.jhaiian.clint.downloads.DownloadLifecycle
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.torrent.TorrentCreator
import com.jhaiian.clint.downloads.torrent.TorrentSeedingService
import com.jhaiian.clint.media.MediaPlaybackService
import com.jhaiian.clint.privacy.PrivacyGuard

object ClintExit {

    private const val KILL_DELAY_MS = 500L

    fun run(context: Context) {
        val app = context.applicationContext
        PrivacyGuard.markExitClearPending(app)
        PrivacyGuard.lockOnNextLaunch()
        TorrentCreator.reset()
        val keepsDownloading = ClintDownloadManager.downloadsFlow.value.any { it.status in DownloadStatus.RUNNING_OR_QUEUED }
        app.getSystemService(ActivityManager::class.java).appTasks.forEach { it.finishAndRemoveTask() }
        if (keepsDownloading) {
            app.stopService(Intent(app, MediaPlaybackService::class.java))
            return
        }
        DownloadLifecycle.suspendAll(app)
        WorkManager.getInstance(app).cancelAllWork()
        Handler(Looper.getMainLooper()).postDelayed({ terminate(app) }, KILL_DELAY_MS)
    }

    private fun terminate(context: Context) {
        context.stopService(Intent(context, DownloadForegroundService::class.java))
        context.stopService(Intent(context, TorrentSeedingService::class.java))
        context.stopService(Intent(context, MediaPlaybackService::class.java))
        context.getSystemService(JobScheduler::class.java)?.cancelAll()
        context.getSystemService(NotificationManager::class.java).cancelAll()
        val ownPid = Process.myPid()
        context.getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty()
            .filter { it.pid != ownPid }
            .forEach { Process.killProcess(it.pid) }
        Process.killProcess(ownPid)
    }
}
