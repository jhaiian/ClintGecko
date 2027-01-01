package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadForegroundService
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadLog
import com.jhaiian.clint.downloads.DownloadNetworkMonitor
import com.jhaiian.clint.downloads.DownloadScheduleMonitor
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import com.jhaiian.clint.util.set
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
    private const val RESTART_CHECK_MS = 100L
    private const val PPM_PER_PERCENT = 10_000
    private const val RESUME_TICKS = 30
    private const val NO_UPLOAD_LIMIT = 0L
    private const val MS_PER_HOUR = 3_600_000L

    private val running: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    private val restarting: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    @Volatile private var suspended = false

    fun isWanted(context: Context, source: TorrentSource): Boolean = TorrentEngine.isSupported &&
        (source.startedByUser || PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_KEEP_SEEDING])

    fun resumeAll(context: Context) {
        val torrents = ClintDownloadManager.downloadsFlow.value.filter { it.torrent?.seeding == true }
        if (torrents.isEmpty()) return
        torrents.forEach { start(context, it.id) }
        if (!TorrentSeedingService.running.value) TorrentSeedingService.start(context)
    }

    fun isPaused(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_SEEDING_PAUSED]

    private fun setPaused(context: Context, isPaused: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_SEEDING_PAUSED] = isPaused
    }

    fun pauseByUser(context: Context) {
        setPaused(context, true)
        TorrentSeedingService.start(context)
    }

    fun resumeByUser(context: Context) {
        setPaused(context, false)
        resumeAll(context)
        TorrentSeedingService.start(context)
    }

    fun suspendAll() {
        if (!TorrentSeedingService.running.value) suspended = true
    }

    fun needsBackgroundJob(): Boolean =
        !TorrentSeedingService.running.value && ClintDownloadManager.downloadsFlow.value.any { it.torrent?.seeding == true }

    fun isWaiting(): Boolean = !suspended && !TorrentSeedingService.running.value &&
        ClintDownloadManager.downloadsFlow.value.any { it.torrent?.seeding == true && !it.isSeeding }

    private fun start(context: Context, id: Int) {
        suspended = false
        if (!running.add(id)) return
        val appContext = context.applicationContext
        val job = ClintDownloadManager.applicationScope.launch { run(appContext, id) }
        job.invokeOnCompletion { running.remove(id) }
        ClintDownloadManager.registerJob(id, job)
    }

    fun startAgain(context: Context, id: Int) {
        if (seedingItem(id) != null || !restarting.add(id)) return
        val appContext = context.applicationContext
        ClintDownloadManager.applicationScope.launch {
            while (id in running) delay(RESTART_CHECK_MS)
            val item = ClintDownloadManager.downloadsFlow.value.firstOrNull { it.id == id && it.canStartSeeding } ?: return@launch
            val problem = item.torrent?.let { findProblem(appContext, id, it) }
            if (problem != null) {
                showMessage(appContext, problem)
                return@launch
            }
            ClintDownloadManager.updateItem(id) {
                it.copy(torrent = it.torrent?.let { source ->
                    source.copy(seeding = true, startedByUser = true, uploadedBefore = source.uploadedBytes, seededMs = 0L)
                })
            }
            seedingItem(id)?.let { ClintDownloadManager.persistDownload(it) }
            resumeByUser(appContext)
        }.invokeOnCompletion { restarting.remove(id) }
    }

    @StringRes
    private fun findProblem(context: Context, id: Int, source: TorrentSource): Int? {
        if (ClintDownloadManager.findActiveTorrent(source.infoHash, exceptId = id) != null) return R.string.torrent_error_already_added
        val metadata = TorrentStore.readMetadata(context, source.infoHash)
        return if (metadata != null && TorrentStorage.hasAllFiles(source, metadata)) null else R.string.torrent_error_seed_files
    }

    suspend fun showMessage(context: Context, @StringRes message: Int) = withContext(Dispatchers.Main) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun stop(id: Int) {
        ClintDownloadManager.updateItem(id) { it.copy(torrent = it.torrent?.copy(seeding = false), torrentLive = null) }
    }

    suspend fun stopAndWait(id: Int) {
        stop(id)
        while (id in running) delay(RESTART_CHECK_MS)
    }

    fun stopAll() {
        ClintDownloadManager.downloadsFlow.value.filter { it.torrent?.seeding == true }.forEach { stop(it.id) }
    }

    private suspend fun run(context: Context, id: Int) {
        try {
            while (true) {
                val item = seedingItem(id) ?: break
                if (item.torrent?.let { isWanted(context, it) } != true) break
                if (waitFor(context) != SeedingWait.NONE) delay(WAIT_CHECK_MS)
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

    fun waitFor(context: Context): SeedingWait {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return when {
            prefs[DownloadSettingsKeys.TORRENT_SEEDING_PAUSED] -> SeedingWait.PAUSED
            suspended -> SeedingWait.SYSTEM
            !DownloadNetworkMonitor.isNetworkAvailable(context) -> SeedingWait.NETWORK
            !DownloadScheduleMonitor.isWithinWindow(context) -> SeedingWait.SCHEDULE
            !prefs[DownloadSettingsKeys.TORRENT_SEED_ON_MOBILE_DATA] && !DownloadNetworkMonitor.isNetworkUnmetered(context) -> SeedingWait.UNMETERED
            TorrentNetwork.lacksVpn(context) -> SeedingWait.VPN
            else -> TorrentBattery.waitFor(context, prefs)
        }
    }

    private suspend fun seed(context: Context, item: DownloadItem): Boolean {
        val source = item.torrent ?: return true
        showLive(item.id, source.uploadedBytes, source.seededMs, TorrentLive(TorrentStage.SEEDING))
        if (!TorrentSeedingService.start(context)) DownloadForegroundService.start(context)
        try {
            val (metadata, resume) = withContext(Dispatchers.IO) {
                TorrentStore.readMetadata(context, source.infoHash) to TorrentStore.readResume(context, item.id)
            }
            if (metadata == null || resume == null && !canSeedWithoutProgress(source, metadata)) return true
            return TorrentEngine.use(context) { session ->
                val handle = session.add(source, metadata, resume, seedOnly = true)
                DownloadLog.i(item.id, "TORRENT") { "Seeding" }
                try {
                    follow(context, session, handle, item, source, metadata)
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) {
                        saveResume(context, item.id, session, handle)
                        session.remove(handle)
                        seedingItem(item.id)?.let { ClintDownloadManager.persistDownload(it) }
                    }
                }
            }
        } finally {
            ClintDownloadManager.updateItem(item.id) { it.copy(torrentLive = null) }
        }
    }

    private suspend fun canSeedWithoutProgress(source: TorrentSource, metadata: TorrentMetadata): Boolean =
        source.startedByUser && withContext(Dispatchers.IO) { TorrentStorage.hasAllFiles(source, metadata) }

    private suspend fun follow(
        context: Context,
        session: TorrentSession,
        handle: TorrentHandle,
        item: DownloadItem,
        source: TorrentSource,
        metadata: TorrentMetadata
    ): Boolean {
        var ticks = 0
        var seededMs = source.seededMs
        var tickedAt = SystemClock.elapsedRealtime()
        while (true) {
            handle.setUploadLimit(uploadLimit(context, item.id))
            delay(TICK_MS)
            if (seedingItem(item.id) == null || !isWanted(context, source)) return true
            val status = handle.status(true)
            val wait = waitFor(context)
            if (wait.canResume || wait != SeedingWait.NONE && !status.isChecking) return false
            if (cannotSeed(session, status, source, metadata)) {
                if (source.startedByUser) showMessage(context, R.string.torrent_error_seed_files)
                return true
            }
            val now = SystemClock.elapsedRealtime()
            if (!status.isChecking) seededMs += now - tickedAt
            tickedAt = now
            showLive(item.id, status.allTimeUpload(), seededMs, live(status))
            if (status.allTimeUpload() - source.uploadedBefore >= uploadGoal(context, item)) return true
            if (seededMs >= timeLimitMs(context)) return true
            ticks++
            if (ticks % RESUME_TICKS == 0) {
                withContext(Dispatchers.IO) { saveResume(context, item.id, session, handle) }
                seedingItem(item.id)?.let { ClintDownloadManager.persistDownload(it) }
            }
        }
    }

    private fun uploadLimit(context: Context, id: Int): Int {
        val ownLimit = seedingItem(id)?.torrent?.uploadLimitBytesPerSec ?: NO_UPLOAD_LIMIT
        val limits = listOf(ownLimit, sharedUploadLimit(context, id)).filter { it > NO_UPLOAD_LIMIT }
        return (limits.minOrNull() ?: NO_UPLOAD_LIMIT).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    private fun sharedUploadLimit(context: Context, id: Int): Long {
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
        return (total / (othersUploading + 1)).coerceAtLeast(1L)
    }

    private fun uploadGoal(context: Context, item: DownloadItem): Long {
        val percent = PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_SEED_LIMIT_PERCENT]
        return if (percent <= 0) Long.MAX_VALUE else item.totalBytes.coerceAtLeast(1L) * percent / 100
    }

    private fun timeLimitMs(context: Context): Long {
        val hours = PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_SEED_TIME_LIMIT_HOURS]
        return if (hours <= 0) Long.MAX_VALUE else hours * MS_PER_HOUR
    }

    private fun cannotSeed(session: TorrentSession, status: TorrentStatus, source: TorrentSource, metadata: TorrentMetadata): Boolean =
        session.takeFileError(source.infoHash) != null || status.errorCode().isError ||
            (!status.isChecking && !status.isFinished && !lacksOnlySharedPieces(status, source, metadata))

    private fun lacksOnlySharedPieces(status: TorrentStatus, source: TorrentSource, metadata: TorrentMetadata): Boolean {
        if (!source.startedByUser || source.selectedCount >= source.fileCount) return false
        val missing = status.totalWanted() - status.totalWantedDone()
        return status.totalWantedDone() > 0L && missing <= 2L * source.selectedCount * metadata.about.pieceBytes
    }

    private fun live(status: TorrentStatus) = TorrentLive(
        stage = if (status.isChecking) TorrentStage.CHECKING else TorrentStage.SEEDING,
        swarm = TorrentSwarm.of(status),
        uploadBytesPerSec = status.uploadPayloadRate().toLong(),
        checkedPercent = status.progressPpm() / PPM_PER_PERCENT
    )

    private fun showLive(id: Int, uploadedBytes: Long, seededMs: Long, live: TorrentLive) = ClintDownloadManager.updateItem(id) { current ->
        val source = current.torrent
        if (source?.seeding == true) current.copy(torrent = source.copy(uploadedBytes = uploadedBytes, seededMs = seededMs), torrentLive = live)
        else current
    }

    private fun saveResume(context: Context, id: Int, session: TorrentSession, handle: TorrentHandle) = ignoreErrors {
        if (!handle.status(true).isChecking) TorrentStore.writeResume(context, id, session.resumeData(handle))
    }

    private suspend fun end(context: Context, id: Int) {
        val source = ClintDownloadManager.findItem(id)?.torrent ?: return
        DownloadLog.i(id, "TORRENT") { "Seeding finished \u00B7 uploaded ${DownloadLog.formatBytes(source.uploadedBytes)}" }
        withContext(Dispatchers.IO) {
            if (source.startedByUser) TorrentStorage.forgetProgress(context, id, source)
            else TorrentStorage.settle(context, id, source, TorrentStore.readMetadata(context, source.infoHash))
        }
        stop(id)
        if (ClintDownloadManager.downloadsFlow.value.none { it.torrent?.seeding == true }) setPaused(context, false)
        val item = ClintDownloadManager.findItem(id) ?: return
        ClintDownloadManager.persistDownload(item)
        if (!TorrentRecheck.isPending(id)) ClintDownloadManager.dropUnrecorded(context, item)
    }
}
