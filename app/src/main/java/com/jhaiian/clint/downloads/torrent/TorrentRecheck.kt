package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadLifecycle
import com.jhaiian.clint.downloads.DownloadLog
import com.jhaiian.clint.downloads.DownloadNotificationHelper
import com.jhaiian.clint.downloads.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

internal object TorrentRecheck {

    private val pending: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    fun isPending(id: Int): Boolean = id in pending

    fun worksOffline(item: DownloadItem): Boolean = item.isChecking || isPending(item.id)

    fun finish(id: Int) {
        pending.remove(id)
    }

    fun request(context: Context, id: Int) {
        val item = ClintDownloadManager.latestItem(id)?.takeIf { it.canRecheck } ?: return
        val isNew = pending.add(id)
        val appContext = context.applicationContext
        DownloadLog.i(id, "USER") { "Recheck requested" }
        when (item.status) {
            DownloadStatus.COMPLETE -> if (isNew) ClintDownloadManager.applicationScope.launch { downloadAgain(appContext, id) }
            DownloadStatus.PAUSED -> ClintDownloadManager.resume(appContext, id)
            DownloadStatus.FAILED -> ClintDownloadManager.retryFailed(appContext, id)
            else -> Unit
        }
    }

    private suspend fun downloadAgain(context: Context, id: Int) {
        val unchecked = prepare(context, id) ?: return finish(id)
        DownloadNotificationHelper.cancelCompleteNotification(context, id)
        DownloadLifecycle.dispatch(context, unchecked, ClintDownloadManager::publish)
    }

    private suspend fun prepare(context: Context, id: Int): DownloadItem? {
        val source = ClintDownloadManager.latestItem(id)?.torrent ?: return null
        val problem = withContext(Dispatchers.IO) { findProblem(context, id, source) }
        if (problem != null) {
            TorrentSeeding.showMessage(context, problem)
            return null
        }
        TorrentSeeding.stopAndWait(id)
        withContext(Dispatchers.IO) { TorrentStore.deleteResume(context, id) }
        val finished = ClintDownloadManager.latestItem(id)?.takeIf { it.status == DownloadStatus.COMPLETE } ?: return null
        return finished.copy(
            completedAt = 0L,
            torrentLive = null,
            torrent = finished.torrent?.copy(
                downloaded = false, reuseExisting = true, startedByUser = source.startedByUser && source.seeding
            )
        )
    }

    @StringRes
    private fun findProblem(context: Context, id: Int, source: TorrentSource): Int? {
        if (ClintDownloadManager.findActiveTorrent(source.infoHash, exceptId = id) != null) return R.string.torrent_error_already_added
        val metadata = TorrentStore.readMetadata(context, source.infoHash) ?: return null
        return if (TorrentStorage.canWrite(TorrentStorage.files(source, metadata))) null else R.string.torrent_error_recheck_access
    }
}
