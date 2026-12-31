package com.jhaiian.clint.downloads

import com.jhaiian.clint.downloads.mega.MegaSource
import com.jhaiian.clint.downloads.torrent.TorrentLive
import com.jhaiian.clint.downloads.torrent.TorrentSeedingService
import com.jhaiian.clint.downloads.torrent.TorrentSource
import com.jhaiian.clint.downloads.torrent.TorrentStage
import java.io.File
import android.content.Context
import com.jhaiian.clint.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

enum class DownloadStatus {
    QUEUED, CONNECTING, ALLOCATING, DOWNLOADING, RETRYING, DECRYPTING, MUXING, CONVERTING, COPYING_TEMP, DELETING_TEMP, PAUSED, FAILED, COMPLETE;

    companion object {
        val TRANSFER_PHASE: Set<DownloadStatus> = setOf(CONNECTING, ALLOCATING, DOWNLOADING, RETRYING)
        val PROCESSING_PHASE: Set<DownloadStatus> = setOf(DECRYPTING, MUXING, CONVERTING, COPYING_TEMP, DELETING_TEMP)
        val ON_NETWORK: Set<DownloadStatus> = setOf(CONNECTING, DOWNLOADING, RETRYING)
        val ACTIVELY_WORKING: Set<DownloadStatus> = TRANSFER_PHASE + PROCESSING_PHASE
        val RUNNING_OR_QUEUED: Set<DownloadStatus> = ACTIVELY_WORKING + QUEUED
        val NOT_FINISHED: Set<DownloadStatus> = RUNNING_OR_QUEUED + PAUSED
    }
}

internal data class DownloadWorkload(val downloading: Int, val seeding: Int) {
    val isEmpty: Boolean
        get() = downloading == 0 && seeding == 0

    companion object {
        fun of(items: List<DownloadItem>) = DownloadWorkload(
            downloading = items.count { it.status in DownloadStatus.ACTIVELY_WORKING },
            seeding = if (TorrentSeedingService.running.value) 0 else items.count { it.isSeeding }
        )

        fun changes(): Flow<DownloadWorkload> =
            combine(ClintDownloadManager.downloadsFlow, TorrentSeedingService.running) { items, _ -> of(items) }.distinctUntilChanged()
    }
}

enum class StreamStage { NONE, VIDEO, AUDIO, MERGING }

enum class DownloadWait { NONE, NETWORK, UNMETERED, VPN, SCHEDULE, CUSTOM_SCHEDULE, SYSTEM }

internal fun streamStageLabel(context: Context, item: DownloadItem): String? = when (item.streamStage) {
    StreamStage.VIDEO -> context.getString(R.string.download_stage_video)
    StreamStage.AUDIO -> context.getString(R.string.download_stage_audio)
    StreamStage.MERGING -> context.getString(R.string.download_stage_merging)
    StreamStage.NONE -> null
}

internal fun torrentStageLabel(context: Context, item: DownloadItem): String? {
    val live = item.torrentLive ?: return null
    return when (live.stage) {
        TorrentStage.METADATA -> context.getString(R.string.torrent_status_getting_files)
        TorrentStage.CHECKING -> context.getString(R.string.torrent_status_checking, live.checkedPercent)
        TorrentStage.DOWNLOADING, TorrentStage.SEEDING -> null
    }
}

internal fun muxStatusLabel(context: Context, item: DownloadItem): String =
    when {
        item.streamStage == StreamStage.MERGING && item.muxProgress > 0 ->
            context.getString(R.string.download_stage_merging_progress, item.muxProgress.coerceIn(0, 99))
        item.streamStage == StreamStage.NONE && item.muxProgress > 0 ->
            context.getString(R.string.download_status_muxing_progress, item.muxProgress.coerceIn(0, 99))
        else -> streamStageLabel(context, item) ?: context.getString(R.string.download_status_muxing)
    }

internal fun muxProgressFraction(item: DownloadItem): Float? =
    if (item.muxProgress > 0) item.muxProgress.coerceIn(0, 99) / 100f else null

data class DownloadItem(
    val id: Int,
    val url: String,
    val filename: String,
    val userAgent: String,
    val referer: String = "",
    val pageUrl: String = "",
    val cookies: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val file: File? = null,
    val errorMessage: String? = null,
    val startedAt: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val resumable: Boolean = false,
    val copyProgress: Int = 0,
    val contentUri: String? = null,
    val retryAttempt: Int = 0,
    val retryDelaySec: Int = 0,
    val allocationProgress: Int = 0,
    val wait: DownloadWait = DownloadWait.NONE,
    val scheduledStartAtMillis: Long = 0L,
    val activeElapsedMs: Long = 0L,
    @Transient val activeStartedAt: Long = 0L,
    @Transient val parallelRateLimited: Boolean = false,
    val completedAt: Long = 0L,
    val queueOrder: Long = System.currentTimeMillis(),
    @Transient val partProgress: List<Float> = emptyList(),
    val retryEnabled: Boolean = true,
    val lastErrorWasServerError: Boolean = false,
    val unmeteredOnly: Boolean = false,
    val splitParts: Int = DownloadAutoTuner.AUTO,
    val multithreadingParts: Int = DownloadAutoTuner.AUTO,

    val speedLimitBytesPerSec: Long = 0L,
    val locationMode: String = "default",
    val customLocationUri: String? = null,
    val categorizeEnabled: Boolean = false,

    val completedPartsMask: Long = 0L,

    val partOffsets: String = "",

    val partMap: String = "",
    val etag: String? = null,
    val lastModified: String? = null,
    val protocol: String = "",

    val isStream: Boolean = false,
    val streamVideoUrl: String = "",
    val streamAudioUrl: String? = null,
    val streamSubtitleUrl: String? = null,
    val streamFormat: String = "",
    val streamPageUrl: String = "",
    val streamVideoWidth: Int? = null,
    val streamVideoHeight: Int? = null,
    val streamVideoBandwidth: Long? = null,
    val streamAudioBandwidth: Long? = null,
    val streamPrimaryIsAudio: Boolean = false,
    val streamHeaders: Map<String, String> = emptyMap(),
    val streamConcurrentSegments: Int = DownloadAutoTuner.AUTO,
    val streamIsLive: Boolean = false,
    val streamConvertTsToMp4: Boolean = false,
    val streamVideoRepresentationId: String? = null,
    val streamAudioRepresentationId: String? = null,
    val streamAudioLanguage: String? = null,
    val streamAudioLabel: String? = null,
    val streamStage: StreamStage = StreamStage.NONE,
    val segmentsCompleted: Int = 0,
    val segmentsTotal: Int = 0,
    val muxProgress: Int = 0,
    val streamSegDone: Int = 0,
    val streamSegTotal: Int = 0,
    val streamSegBytes: Long = 0L,
    val mega: MegaSource? = null,
    val torrent: TorrentSource? = null,
    val isIncognito: Boolean = false,
    val profileId: String = "default",
    @Transient val generation: Long = 0L,
    @Transient val restarts: Int = 0,
    @Transient val activeConnections: Int = 0,
    @Transient val torrentLive: TorrentLive? = null
) {
    val progressPercent: Int
        get() = if (totalBytes > 0) ((bytesDownloaded * 100) / totalBytes).toInt() else -1

    val shownPercent: Int
        get() = torrentLive?.takeIf { it.stage == TorrentStage.CHECKING }?.checkedPercent ?: progressPercent

    val isWaiting: Boolean
        get() = status == DownloadStatus.PAUSED && wait != DownloadWait.NONE && wait != DownloadWait.SYSTEM

    val isTorrent: Boolean
        get() = torrent != null

    val isTorrentFolder: Boolean
        get() = torrent?.multiFile == true

    val isSeeding: Boolean
        get() = status == DownloadStatus.COMPLETE && torrentLive != null

    val isChecking: Boolean
        get() = torrentLive?.stage == TorrentStage.CHECKING && (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.COMPLETE)

    val canStartSeeding: Boolean
        get() = status == DownloadStatus.COMPLETE && torrent != null && torrent.isPlaced && !torrent.seeding

    val canRecheck: Boolean
        get() = torrent != null && torrent.hasMetadata && torrent.isPlaced &&
            (status == DownloadStatus.COMPLETE || !torrent.downloaded && status !in DownloadStatus.PROCESSING_PHASE)

    fun averageSpeedBytesPerSec(): Long {
        val activeMs = activeElapsedMs + (if (activeStartedAt > 0L) System.currentTimeMillis() - activeStartedAt else 0L)
        return if (activeMs > 0L && bytesDownloaded > 0L) bytesDownloaded * 1000L / activeMs else 0L
    }
}

internal fun DownloadItem.withClockStarted(): DownloadItem =
    if (activeStartedAt > 0L) this else copy(activeStartedAt = System.currentTimeMillis())

internal fun DownloadItem.withClockStopped(): DownloadItem {
    val runningMs = if (activeStartedAt > 0L) System.currentTimeMillis() - activeStartedAt else 0L
    return copy(activeElapsedMs = activeElapsedMs + runningMs, activeStartedAt = 0L, torrentLive = null)
}
