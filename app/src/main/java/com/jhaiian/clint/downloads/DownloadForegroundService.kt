package com.jhaiian.clint.downloads

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentSeeding
import com.jhaiian.clint.downloads.torrent.TorrentSeedingService
import com.jhaiian.clint.util.LocaleHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat

class DownloadForegroundService : LifecycleService() {

    companion object {
        internal const val FOREGROUND_ID = 9001
        private const val WAKE_LOCK_TIMEOUT_MS = 6 * 60 * 60 * 1000L
        private const val LONG_RETRY_WAIT_SEC = 60

        private fun needsWakeLock(item: DownloadItem): Boolean =
            item.isSeeding && !TorrentSeedingService.running.value || item.status in DownloadStatus.ACTIVELY_WORKING &&
                !(item.status == DownloadStatus.RETRYING && item.retryDelaySec >= LONG_RETRY_WAIT_SEC)

        fun start(context: Context) {
            if (DownloadTransferJobService.ensureRunning(context)) return
            if (!startService(context)) DownloadBackgroundJobService.schedule(context)
        }

        internal fun startService(context: Context): Boolean = runCatching {
            val intent = Intent(context, DownloadForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }.isSuccess

        internal fun hasUnresumableTransfer(): Boolean =
            ClintDownloadManager.downloadsFlow.value.any { it.status in DownloadStatus.TRANSFER_PHASE && !it.resumable }

        private fun typeFor(items: List<DownloadItem>): Int {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
            val dataSync = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return dataSync
            val downloading = items.any { it.status in DownloadStatus.TRANSFER_PHASE }
            val processing = items.any { it.status in DownloadStatus.PROCESSING_PHASE }
            return when {
                downloading && processing -> dataSync or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
                processing -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
                else -> dataSync
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var currentType = -1
    private var stateJob: Job? = null

    private fun promote(notification: Notification, type: Int): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(FOREGROUND_ID, notification, type)
        } else {
            startForeground(FOREGROUND_ID, notification)
        }
        currentType = type
    }.isSuccess

    override fun onTimeout(startId: Int, fgsType: Int) {
        val items = ClintDownloadManager.downloadsFlow.value
        items.filter { it.status in DownloadStatus.TRANSFER_PHASE && it.resumable && !TorrentSeedingService.keepsRunning(it) }.forEach {
            DownloadLifecycle.pause(applicationContext, it.id, DownloadWait.SYSTEM)
        }
        TorrentSeeding.suspendAll()
        val keepProcessing = items.any { it.status in DownloadStatus.PROCESSING_PHASE } &&
            fgsType and ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC != 0
        stopSelf()
        if (keepProcessing) start(applicationContext)
        if (DownloadLifecycle.hasWaiting(DownloadWait.SYSTEM) || TorrentSeeding.needsBackgroundJob()) DownloadBackgroundJobService.schedule(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        ClintDownloadManager.createNotificationChannel(this)
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Clint:downloadConvert").apply {
            setReferenceCounted(false)
        }
    }

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val items = ClintDownloadManager.downloadsFlow.value
        val notification = DownloadNotificationHelper.buildSummaryNotification(this, DownloadWorkload.of(items))
        val initialType = typeFor(items)
        if (!promote(notification, initialType) && !promote(notification, typeFor(emptyList()))) {
            DownloadBackgroundJobService.schedule(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }

        val nm = getSystemService(NotificationManager::class.java)
        wakeLock?.let { if (!it.isHeld) it.acquire(WAKE_LOCK_TIMEOUT_MS) }

        if (stateJob?.isActive == true) return START_STICKY
        stateJob = lifecycleScope.launch {
            ClintDownloadManager.init(applicationContext).join()
            combine(ClintDownloadManager.downloadsFlow, TorrentSeedingService.running) { list, _ ->
                Triple(DownloadWorkload.of(list), typeFor(list), list.any { needsWakeLock(it) })
            }
                .distinctUntilChanged()
                .collectLatest { (workload, type, holdWakeLock) ->
                    if (!workload.isEmpty) {
                        val lock = wakeLock
                        if (lock != null) {
                            if (holdWakeLock && !lock.isHeld) lock.acquire(WAKE_LOCK_TIMEOUT_MS)
                            if (!holdWakeLock && lock.isHeld) lock.release()
                        }
                        val summary = DownloadNotificationHelper.buildSummaryNotification(this@DownloadForegroundService, workload)
                        if (type != currentType) promote(summary, type)
                        nm.notify(FOREGROUND_ID, summary)
                    } else {
                        wakeLock?.let { if (it.isHeld) it.release() }
                        delay(1000)
                        stopSelf()
                    }
                }
        }

        return START_STICKY
    }
}
