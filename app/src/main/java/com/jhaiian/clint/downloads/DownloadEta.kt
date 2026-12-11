package com.jhaiian.clint.downloads

import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp

internal object DownloadEta {
    private const val SPEED_WINDOW_MS = 60_000.0
    private const val WARM_UP_MS = 5_000L
    private const val TOLERANCE = 0.15
    private const val CORRECTION_MS = 5_000.0
    private const val DRIFT_MS = 30_000.0
    private const val STALE_MS = 15_000L

    private class Countdown(val seconds: Double, val at: Long)

    private class Track(val startedAt: Long, var bytes: Long, var at: Long) {
        var speed = 0.0
        var countdown: Countdown? = null
    }

    private val tracks = HashMap<Int, Track>()
    private var overall: Countdown? = null

    fun observe(item: DownloadItem): Unit = synchronized(this) {
        if (item.status != DownloadStatus.DOWNLOADING) {
            tracks.remove(item.id)
            return
        }
        val now = SystemClock.elapsedRealtime()
        val track = tracks[item.id]
        if (track == null || item.bytesDownloaded < track.bytes || now - track.at > STALE_MS) {
            tracks[item.id] = Track(now, item.bytesDownloaded, now)
            return
        }
        val elapsed = now - track.at
        if (elapsed <= 0L) return
        val running = now - track.startedAt
        val rate = (item.bytesDownloaded - track.bytes) * 1000.0 / elapsed
        val weight = maxOf(1 - exp(-elapsed / SPEED_WINDOW_MS), elapsed.toDouble() / running)
        track.speed += (rate - track.speed) * weight
        track.bytes = item.bytesDownloaded
        track.at = now
        val remaining = item.totalBytes - item.bytesDownloaded
        if (item.totalBytes <= 0L || remaining <= 0L || track.speed <= 0.0 || running < WARM_UP_MS) return
        track.countdown = settle(track.countdown, remaining / track.speed, now)
    }

    fun forget(id: Int): Unit = synchronized(this) { tracks.remove(id) }

    fun secondsLeft(item: DownloadItem): Long? = synchronized(this) {
        if (item.status != DownloadStatus.DOWNLOADING) return null
        tracks[item.id]?.countdown?.let { secondsAt(it, SystemClock.elapsedRealtime()) }
    }

    fun overallSecondsLeft(items: List<DownloadItem>): Long? = synchronized(this) {
        val pending = items.filter {
            it.status in DownloadStatus.RUNNING_OR_QUEUED && it.totalBytes > 0L && it.bytesDownloaded < it.totalBytes
        }
        pending.singleOrNull()?.let {
            overall = null
            return secondsLeft(it)
        }
        val speed = pending.sumOf { tracks[it.id]?.speed ?: 0.0 }
        if (speed <= 0.0 || pending.none { tracks[it.id]?.countdown != null }) {
            overall = null
            return null
        }
        val now = SystemClock.elapsedRealtime()
        val next = settle(overall, pending.sumOf { it.totalBytes - it.bytesDownloaded } / speed, now)
        overall = next
        secondsAt(next, now)
    }

    private fun settle(previous: Countdown?, estimate: Double, now: Long): Countdown {
        if (previous == null) return Countdown(estimate, now)
        val elapsed = (now - previous.at).toDouble()
        val expected = previous.seconds - elapsed / 1000.0
        if (expected <= 0.0) return Countdown(estimate, now)
        val gap = estimate - expected
        val pace = if (abs(gap) <= expected * TOLERANCE) DRIFT_MS else CORRECTION_MS
        return Countdown(expected + gap * (1 - exp(-elapsed / pace)), now)
    }

    private fun secondsAt(countdown: Countdown, now: Long): Long =
        ceil(countdown.seconds - (now - countdown.at) / 1000.0).toLong().coerceAtLeast(1L)
}
