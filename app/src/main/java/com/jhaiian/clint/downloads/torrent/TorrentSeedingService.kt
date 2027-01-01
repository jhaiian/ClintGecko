package com.jhaiian.clint.downloads.torrent

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadForegroundService
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.util.LocaleHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class TorrentSeedingService : LifecycleService() {

    private data class SeedingCount(val active: Int, val total: Int)

    private class Work(val items: List<DownloadItem>, val creating: TorrentCreation.Working?) {
        val count: SeedingCount
            get() {
                val creations = if (creating != null) 1 else 0
                return SeedingCount(
                    active = creations + items.count { it.isSeeding || it.isChecking },
                    total = creations + items.count { it.torrent?.seeding == true || it.isChecking }
                )
            }
    }

    companion object {
        private const val NOTIFICATION_ID = 9002
        private const val WAKE_LOCK_MS = 60 * 60 * 1000L
        private const val WAKE_LOCK_RENEW_MS = WAKE_LOCK_MS / 2
        private const val IDLE_GRACE_MS = 1000L
        private const val NOTIFY_INTERVAL_MS = 1000L

        private val runningState = MutableStateFlow(false)
        internal val running: StateFlow<Boolean> = runningState

        internal fun start(context: Context): Boolean = runCatching {
            ContextCompat.startForegroundService(context, Intent(context, TorrentSeedingService::class.java))
        }.isSuccess || runningState.value

        internal fun keepsRunning(item: DownloadItem): Boolean = item.isChecking && runningState.value

        private fun serviceType(): Int = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else -> 0
        }
    }

    private val work: Flow<Work> = combine(ClintDownloadManager.downloadsFlow, TorrentCreator.state) { items, creation ->
        Work(items, creation as? TorrentCreation.Working)
    }.conflate()
    private val startedAt = System.currentTimeMillis()
    private lateinit var wakeLock: PowerManager.WakeLock
    private var followJob: Job? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        ClintDownloadManager.createNotificationChannel(this)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Clint:seeding")
            .apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!promote()) {
            DownloadForegroundService.start(applicationContext)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        runningState.value = true
        followJob?.cancel()
        followJob = lifecycleScope.launch {
            ClintDownloadManager.init(applicationContext).join()
            launch { showChanges() }
            follow(startId)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runningState.value = false
        releaseWakeLock()
        super.onDestroy()
    }

    private fun promote(): Boolean = runCatching {
        val creating = TorrentCreator.state.value as? TorrentCreation.Working
        val notice = TorrentSeedingNotice.of(this, ClintDownloadManager.downloadsFlow.value, creating)
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notice.build(this, startedAt), serviceType())
    }.isSuccess

    private suspend fun showChanges() {
        val manager = getSystemService(NotificationManager::class.java)
        work
            .filter { it.count.total > 0 }
            .map { TorrentSeedingNotice.of(this, it.items, it.creating) }
            .distinctUntilChanged()
            .conflate()
            .collect { notice ->
                manager.notify(NOTIFICATION_ID, notice.build(this, startedAt))
                delay(NOTIFY_INTERVAL_MS)
            }
    }

    private suspend fun follow(startId: Int) {
        work
            .map { it.count }
            .distinctUntilChanged()
            .collectLatest { count ->
                if (count.total == 0) {
                    releaseWakeLock()
                    delay(IDLE_GRACE_MS)
                    stopSelf(startId)
                    return@collectLatest
                }
                if (count.active == 0) releaseWakeLock() else keepAwake()
            }
    }

    private suspend fun keepAwake() {
        while (true) {
            wakeLock.acquire(WAKE_LOCK_MS)
            delay(WAKE_LOCK_RENEW_MS)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }
}
