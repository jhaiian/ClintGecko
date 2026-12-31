package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadForegroundService
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadLog
import com.jhaiian.clint.downloads.DownloadNetworkMonitor
import com.jhaiian.clint.downloads.DownloadNotificationHelper
import com.jhaiian.clint.downloads.DownloadScheduleMonitor
import com.jhaiian.clint.downloads.DownloadWait
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentStatus
import java.util.concurrent.ConcurrentHashMap

internal object TorrentSeeding {

    private const val TICK_MS = 2_000L
    private const val WAIT_CHECK_MS = 5_000L
    private const val RESUME_TICKS = 30
    private const val NO_UPLOAD_LIMIT = 0

    private val running: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    @Volatile private var suspended = false

    fun isWanted(context: Context): Boolean =
        TorrentEngine.isSupported && PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_KEEP_SEEDING]

    fun resumeAll(context: Context) {
        ClintDownloadManager.downloadsFlow.value.filter { it.torrent?.seeding == true }.forEach { start(context, it.id) }
    }

    fun suspendAll() {
        suspended = true
    }

    fun hasTorrents(): Boolean = ClintDownloadManager.downloadsFlow.value.any { it.torrent?.seeding == true }

    fun isWaiting(): Boolean = !suspended && ClintDownloadManager.downloadsFlow.value.any { it.torrent?.seeding == true && !it.isSeeding }

    fun start(context: Context, id: Int) {
        suspended = false
        if (!running.add(id)) return
        val appContext = context.applicationContext
        val job = ClintDownloadManager.applicationScope.launch { run(appContext, id) }
        job.invokeOnCompletion { running.remove(id) }
        ClintDownloadManager.registerJob(id, job)
    }

    fun stop(context: Context, id: Int) {
        ClintDownloadManager.updateItem(id) { it.copy(torrent = it.torrent?.copy(seeding = false), torrentLive = null) }
        DownloadNotificationHelper.cancelSeedingNotification(context, id)
    }

    private suspend fun run(context: Context, id: Int) {
        try {
            while (true) {
                val item = seedingItem(id) ?: break
                if (!isWanted(context)) break
                if (waitFor(context, item) != DownloadWait.NONE) delay(WAIT_CHECK_MS)
                else if (seed(context, item)) break
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            DownloadLog.e(id, "TORRENT") { "Seeding stopped (${e.javaClass.simpleName}: ${e.message})" }
        }
        end(context, id)
    }

    private fun seedingItem(id: Int): DownloadItem? =
        ClintDownloadManager.downloadsFlow.value.firstOrNull { it.id == id && it.torrent?.seeding == true }

    fun waitFor(context: Context, item: DownloadItem): DownloadWait = when {
        suspended -> DownloadWait.SYSTEM
        !DownloadNetworkMonitor.isNetworkAvailable(context) -> DownloadWait.NETWORK
        !DownloadScheduleMonitor.isWithinWindow(context) -> DownloadWait.SCHEDULE
        else -> DownloadNetworkMonitor.waitFor(context, item)
    }

    private suspend fun seed(context: Context, item: DownloadItem): Boolean {
        val source = item.torrent ?: return true
        showLive(context, item.id, source.uploadedBytes, TorrentLive(TorrentStage.SEEDING))
        DownloadForegroundService.start(context)
        try {
            val (metadata, resume) = withContext(Dispatchers.IO) {
                TorrentStore.readMetadata(context, source.infoHash) to TorrentStore.readResume(context, item.id)
            }
            if (metadata == null || resume == null) return true
            return TorrentEngine.use(context) { session ->
                val handle = session.add(source, metadata, resume, seedOnly = true)
                DownloadLog.i(item.id, "TORRENT") { "Seeding" }
                try {
                    follow(context, session, handle, item)
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) {
                        saveResume(context, item.id, session, handle)
                        session.remove(handle)
                    }
                }
            }
        } finally {
            ClintDownloadManager.updateItem(item.id) { it.copy(torrentLive = null) }
            DownloadNotificationHelper.cancelSeedingNotification(context, item.id)
        }
    }

    private suspend fun follow(context: Context, session: TorrentSession, handle: TorrentHandle, item: DownloadItem): Boolean {
        var ticks = 0
        while (true) {
            handle.setUploadLimit(uploadLimitShare(context, item.id))
            delay(TICK_MS)
            if (seedingItem(item.id) == null || !isWanted(context)) return true
            if (waitFor(context, item) != DownloadWait.NONE) return false
            val status = handle.status(true)
            if (cannotSeed(session, status, item)) return true
            showLive(context, item.id, status.allTimeUpload(), live(status))
            if (status.allTimeUpload() >= uploadGoal(context, item)) return true
            ticks++
            if (ticks % RESUME_TICKS == 0) withContext(Dispatchers.IO) { saveResume(context, item.id, session, handle) }
        }
    }

    private fun uploadLimitShare(context: Context, id: Int): Int {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val total = resolveSpeedLimitBytesPerSec(
            context,
            prefs[DownloadSettingsKeys.TORRENT_SEED_SPEED_LIMIT_AMOUNT],
            prefs[DownloadSettingsKeys.TORRENT_SEED_SPEED_LIMIT_UNIT]
        )
        if (total <= 0L) return NO_UPLOAD_LIMIT
        val othersUploading = ClintDownloadManager.downloadsFlow.value.count {
            it.id != id && it.isSeeding && (it.torrentLive?.uploadBytesPerSec ?: 0L) > 0L
        }
        return (total / (othersUploading + 1)).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
    }

    private fun uploadGoal(context: Context, item: DownloadItem): Long {
        val percent = PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_SEED_LIMIT_PERCENT]
        return if (percent <= 0) Long.MAX_VALUE else item.totalBytes.coerceAtLeast(1L) * percent / 100
    }

    private fun cannotSeed(session: TorrentSession, status: TorrentStatus, item: DownloadItem): Boolean =
        session.takeFileError(item.torrent?.infoHash.orEmpty()) != null || status.errorCode().isError ||
            (!status.isChecking && !status.isFinished)

    private fun live(status: TorrentStatus) = TorrentLive(
        stage = TorrentStage.SEEDING,
        swarm = TorrentSwarm.of(status),
        uploadBytesPerSec = status.uploadPayloadRate().toLong()
    )

    private fun showLive(context: Context, id: Int, uploadedBytes: Long, live: TorrentLive) {
        ClintDownloadManager.updateItem(id) { current ->
            val source = current.torrent
            if (source?.seeding == true) current.copy(torrent = source.copy(uploadedBytes = uploadedBytes), torrentLive = live) else current
        }
        seedingItem(id)?.let { DownloadNotificationHelper.showSeedingNotification(context, it) }
    }

    private fun saveResume(context: Context, id: Int, session: TorrentSession, handle: TorrentHandle) = ignoreErrors {
        TorrentStore.writeResume(context, id, session.resumeData(handle))
    }

    private suspend fun end(context: Context, id: Int) {
        val source = ClintDownloadManager.findItem(id)?.torrent ?: return
        DownloadLog.i(id, "TORRENT") { "Seeding finished \u00B7 uploaded ${DownloadLog.formatBytes(source.uploadedBytes)}" }
        withContext(Dispatchers.IO) {
            val metadata = TorrentStore.readMetadata(context, source.infoHash)
            TorrentStorage.settle(context, id, source, metadata)
        }
        stop(context, id)
        val item = ClintDownloadManager.findItem(id) ?: return
        ClintDownloadManager.persistDownload(item)
        ClintDownloadManager.dropUnrecorded(context, item)
    }
}
