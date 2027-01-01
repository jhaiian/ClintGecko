package com.jhaiian.clint.downloads.torrent.feeds

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.torrent.TorrentEngine
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal object TorrentFeedMonitor {

    private const val WORK_NAME = "torrent_feed_check"
    private val STALE_AFTER_MS = TimeUnit.MINUTES.toMillis(15)

    private fun intervalMinutes(context: Context): Int =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_FEED_INTERVAL_MINUTES]

    fun schedule(context: Context, intervalChanged: Boolean = false) {
        val app = context.applicationContext
        ClintDownloadManager.applicationScope.launch(Dispatchers.IO) {
            val workManager = WorkManager.getInstance(app)
            val interval = intervalMinutes(app)
            if (interval <= 0 || !TorrentEngine.isSupported || TorrentFeeds.all(app).isEmpty()) {
                workManager.cancelUniqueWork(WORK_NAME)
                return@launch
            }
            val policy = if (intervalChanged) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP
            val request = PeriodicWorkRequestBuilder<TorrentFeedWorker>(interval.toLong(), TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            workManager.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        }
    }

    fun refresh(context: Context, feeds: List<TorrentFeed>) {
        val app = context.applicationContext
        ClintDownloadManager.applicationScope.launch {
            ClintDownloadManager.init(app).join()
            TorrentFeedChecker.checkAll(app, feeds)
        }
    }

    fun refreshStale(context: Context, feeds: List<TorrentFeed>) {
        if (intervalMinutes(context) <= 0 || TorrentNetwork.lacksVpn(context)) return
        val now = System.currentTimeMillis()
        refresh(context, feeds.filter { now - it.checkedAt !in 0L until STALE_AFTER_MS })
    }
}

class TorrentFeedWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!TorrentEngine.isSupported || TorrentNetwork.lacksVpn(applicationContext)) return Result.success()
        ClintDownloadManager.init(applicationContext).join()
        TorrentFeedChecker.checkAll(applicationContext, withContext(Dispatchers.IO) { TorrentFeeds.all(applicationContext) })
        return Result.success()
    }
}
