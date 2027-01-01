package com.jhaiian.clint.downloads.torrent

import android.content.Context
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadForegroundService
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadLifecycle
import com.jhaiian.clint.downloads.DownloadLog
import com.jhaiian.clint.downloads.DownloadNetworkMonitor
import com.jhaiian.clint.downloads.DownloadNotificationHelper
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadWait
import com.jhaiian.clint.downloads.withClockStarted
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentStatus
import java.io.IOException

internal class TorrentDownloadJob private constructor(
    private val context: Context,
    private var item: DownloadItem,
    private var source: TorrentSource
) {
    private val id = item.id
    private var receivedBytes = 0L
    private var offlineTicks = 0
    private var wantedPieces = IntArray(0)
    private var choicesSettled = true
    private var hasRechecked = false
    private var hasCheckingService = false

    private suspend fun run() {
        try {
            if (!TorrentEngine.isSupported) throw TorrentException(context, R.string.torrent_error_android_version)
            requireOnlyCopy(source.infoHash)
            if (source.downloaded) finish(loadMetadata()) else download()
        } catch (e: CancellationException) {
            if (ClintDownloadManager.isRemoved(id)) TorrentStorage.deleteUnfinished(context, item)
            throw e
        } catch (e: Throwable) {
            DownloadLog.e(id, "TORRENT") { "Torrent stopped (${e.javaClass.simpleName}: ${e.message})" }
            DownloadLifecycle.fail(context, item, TorrentErrors.failure(context, e))
        }
    }

    private suspend fun download() {
        val wait = DownloadNetworkMonitor.waitFor(context, item)
        if (wait != DownloadWait.NONE) {
            DownloadLifecycle.park(context, item.copy(status = DownloadStatus.PAUSED, wait = wait, speedBytesPerSec = 0L))
            return
        }
        val metadata = loadMetadata()
        val resume = withContext(Dispatchers.IO) { prepare(metadata) }
        ClintDownloadManager.persistDownload(item)
        val finished = transfer(metadata, resume)
        item = item.copy(speedBytesPerSec = 0L)
        if (finished) finish(metadata) else DownloadLifecycle.settleStopped(context, item)
    }

    private suspend fun loadMetadata(): TorrentMetadata {
        withContext(Dispatchers.IO) { TorrentStore.readMetadata(context, source.infoHash) }?.let { return it }
        DownloadLog.i(id, "TORRENT") { "Getting the file list from other people sharing this torrent" }
        showSearching(TorrentSwarm())
        val magnet = TorrentLinks.findMagnet(source.magnet) ?: throw TorrentException(context, R.string.torrent_error_invalid_magnet)
        val metadata = TorrentEngine.fetchMetadata(context, magnet, ::showSearching)
        requireOnlyCopy(metadata.infoHash)
        source = if (source.hasMetadata) source.copy(infoHash = metadata.infoHash)
        else metadata.source().copy(order = source.order, uploadLimitBytesPerSec = source.uploadLimitBytesPerSec)
        withContext(Dispatchers.IO) { TorrentStore.writeMetadata(context, metadata) }
        DownloadLog.i(id, "TORRENT") { "File list received \u00B7 ${metadata.files.size} file(s)" }
        return metadata
    }

    private fun requireOnlyCopy(infoHash: String) {
        if (ClintDownloadManager.findActiveTorrent(infoHash, exceptId = id) != null) {
            throw TorrentException(context, R.string.torrent_error_already_added)
        }
    }

    private fun showSearching(swarm: TorrentSwarm) {
        item = item.copy(torrentLive = TorrentLive(TorrentStage.METADATA, swarm = swarm))
        ClintDownloadManager.publish(item)
        DownloadNotificationHelper.showProgressNotificationThrottled(context, item)
    }

    private fun prepare(metadata: TorrentMetadata): ByteArray? {
        val isPlaced = source.isPlaced
        if (!isPlaced) source = TorrentStorage.place(context, item, source, metadata)
        val files = TorrentStorage.files(source, metadata)
        val totalBytes = files.sumOf { it.size }
        val resume = if (isPlaced) TorrentStore.readResume(context, id) else null
        item = item.copy(
            torrent = source, filename = source.rootName, file = source.root, totalBytes = totalBytes, resumable = true
        )
        if (resume == null && source.reuseExisting) TorrentStorage.requireWritable(context, files)
        TorrentStorage.requireSpace(
            context, source, if (resume == null) TorrentStorage.missingBytes(files) else totalBytes - item.bytesDownloaded
        )
        DownloadLog.i(id, "FILE") { "Saving to ${source.root} \u00B7 size ${DownloadLog.formatBytes(totalBytes)}" }
        return resume
    }

    private suspend fun transfer(metadata: TorrentMetadata, resume: ByteArray?): Boolean = TorrentEngine.use(context) { session ->
        val handle = session.add(source, metadata, resume)
        hasRechecked = resume == null && TorrentRecheck.isPending(id)
        try {
            follow(session, handle, metadata)
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                saveResume(session, handle)
                session.remove(handle)
            }
        }
    }

    private suspend fun follow(session: TorrentSession, handle: TorrentHandle, metadata: TorrentMetadata): Boolean {
        wantedPieces = metadata.pieces(source.selection)
        item = item.withClockStarted().copy(
            status = DownloadStatus.DOWNLOADING, errorMessage = null, torrentLive = TorrentLive(TorrentStage.DOWNLOADING)
        )
        ClintDownloadManager.persistDownload(item)
        ClintDownloadManager.publish(item)
        DownloadNotificationHelper.showProgressNotification(context, item)
        var ticks = 0
        while (true) {
            repeat(STOP_CHECKS_PER_TICK) {
                if (DownloadLifecycle.isStopping(id)) return false
                delay(STOP_CHECK_MS)
            }
            applyChoices(session, handle, metadata)
            val progress = TorrentPieceMap.read(handle, wantedPieces)
            val status = progress.status
            val failure = session.takeFileError(source.infoHash) ?: status.errorCode().takeIf { it.isError }?.message
            if (failure != null) throw IOException(failure)
            if (startsRecheck(handle, status)) continue
            show(progress)
            keepRunning(status)
            applySpeedLimits(handle, status)
            if (choicesSettled && status.isFinished && !status.isChecking) return true
            if (!status.isChecking) pauseWithoutNetwork()
            ticks++
            if (ticks % PERSIST_TICKS == 0) ClintDownloadManager.persistDownload(item)
            if (ticks % RESUME_TICKS == 0) withContext(Dispatchers.IO) { saveResume(session, handle) }
        }
    }

    private fun startsRecheck(handle: TorrentHandle, status: TorrentStatus): Boolean {
        if (status.isChecking || !TorrentRecheck.isPending(id)) return false
        hasRechecked = !hasRechecked
        if (hasRechecked) handle.forceRecheck() else TorrentRecheck.finish(id)
        return hasRechecked
    }

    private fun keepRunning(status: TorrentStatus) {
        if (!hasCheckingService && status.state() == TorrentStatus.State.CHECKING_FILES) {
            hasCheckingService = TorrentSeedingService.start(context)
        } else if (hasCheckingService && !status.isChecking) {
            hasCheckingService = false
            if (!status.isFinished) DownloadForegroundService.start(context)
        }
    }

    private fun show(progress: TorrentProgress) {
        val status = progress.status
        source = source.copy(uploadedBytes = status.allTimeUpload())
        if (!status.isChecking) showDownloaded(progress)
        val live = TorrentLive(
            stage = if (status.isChecking) TorrentStage.CHECKING else TorrentStage.DOWNLOADING,
            swarm = TorrentSwarm.of(status),
            uploadBytesPerSec = status.uploadPayloadRate().toLong(),
            checkedPercent = status.progressPpm() / PPM_PER_PERCENT
        )
        item = item.copy(
            torrent = source,
            torrentLive = live,
            speedBytesPerSec = status.downloadPayloadRate().toLong()
        )
        ClintDownloadManager.publish(item)
        DownloadNotificationHelper.showProgressNotificationThrottled(context, item)
    }

    private fun showDownloaded(progress: TorrentProgress) {
        source = source.copy(pieceCount = progress.pieceCount, piecesDone = progress.piecesDone)
        item = item.copy(
            bytesDownloaded = downloadedBytes(progress.status),
            partProgress = progress.pieces,
            partMap = TorrentPieceMap.encode(progress.pieces)
        )
    }

    private fun downloadedBytes(status: TorrentStatus): Long {
        val wanted = status.totalWanted()
        if (wanted <= 0L) return 0L
        return (item.totalBytes.toDouble() * status.totalWantedDone() / wanted).toLong().coerceAtMost(item.totalBytes)
    }

    private fun applySpeedLimits(handle: TorrentHandle, status: TorrentStatus) {
        val received = status.totalPayloadDownload()
        if (received > receivedBytes) {
            ClintDownloadManager.noteActivity(id)
            ClintDownloadManager.globalSpeedLimiter.charge(received - receivedBytes)
            receivedBytes = received
            item = item.copy(retryAttempt = 0)
        }
        val downloadLimit = bytesPerSec(ClintDownloadManager.activeSpeedLimiters[id]?.currentLimit() ?: 0L)
        if (handle.downloadLimit.coerceAtLeast(0) != downloadLimit) handle.downloadLimit = downloadLimit
        val uploadLimit = bytesPerSec(source.uploadLimitBytesPerSec)
        if (handle.uploadLimit.coerceAtLeast(0) != uploadLimit) handle.uploadLimit = uploadLimit
    }

    private fun bytesPerSec(limit: Long): Int = limit.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    private fun applyChoices(session: TorrentSession, handle: TorrentHandle, metadata: TorrentMetadata) {
        val chosen = source.withChoicesOf(ClintDownloadManager.latestItem(id)?.torrent)
        if (chosen == source) {
            if (!choicesSettled) choicesSettled = session.settleChoices(handle, source, metadata)
            return
        }
        source = chosen
        item = item.copy(totalBytes = metadata.selected(source.selection).sumOf { it.size })
        wantedPieces = metadata.pieces(source.selection)
        session.applyChoices(handle, source, metadata)
        choicesSettled = false
    }

    private fun pauseWithoutNetwork() {
        offlineTicks = if (DownloadNetworkMonitor.isNetworkAvailable(context)) 0 else offlineTicks + 1
        val wait = DownloadNetworkMonitor.waitFor(context, ClintDownloadManager.latestItem(id) ?: item)
        when {
            wait != DownloadWait.NONE -> DownloadLifecycle.pause(context, id, wait)
            offlineTicks >= OFFLINE_TICKS -> DownloadLifecycle.pause(context, id, DownloadWait.NETWORK)
        }
    }

    private fun saveResume(session: TorrentSession, handle: TorrentHandle) = ignoreErrors {
        if (!handle.status(true).isChecking) TorrentStore.writeResume(context, id, session.resumeData(handle))
    }

    private suspend fun finish(metadata: TorrentMetadata) {
        source = source.copy(downloaded = true)
        item = item.copy(torrent = source, bytesDownloaded = item.totalBytes)
        ClintDownloadManager.persistDownload(item)
        val needsMove = DownloadFileHelper.isInTempDir(context, item.file)
        val keepSeeding = !needsMove && TorrentSeeding.isWanted(context, source)
        if (!keepSeeding) withContext(Dispatchers.IO) { TorrentStorage.settle(context, id, source, metadata) }
        if (needsMove) {
            TorrentSafMove.run(context, item, source, metadata)
            return
        }
        DownloadLifecycle.complete(context, item.copy(torrent = source.copy(seeding = keepSeeding)))
        if (keepSeeding) TorrentSeeding.resumeAll(context)
    }

    companion object {
        private const val STOP_CHECK_MS = 250L
        private const val STOP_CHECKS_PER_TICK = 4
        private const val PERSIST_TICKS = 10
        private const val RESUME_TICKS = 60
        private const val OFFLINE_TICKS = 5
        private const val PPM_PER_PERCENT = 10_000

        suspend fun run(context: Context, item: DownloadItem, source: TorrentSource) = TorrentDownloadJob(context, item, source).run()
    }
}
