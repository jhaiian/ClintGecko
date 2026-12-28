package com.jhaiian.clint.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.PowerManager
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

internal object DownloadAutoTuner {

    const val AUTO = 0
    const val MAX_AUTO_PARTS = 128
    const val MIN_AUTO_PART_BYTES = 1024L * 1024L
    private const val TARGET_AUTO_PART_BYTES = 16L * 1024L * 1024L

    private const val MAX_CONNECTIONS = 16
    private const val METERED_CONNECTIONS = 8
    private const val CONSTRAINED_CONNECTIONS = 4
    private const val MAX_SEGMENTS_MULTIPLEXED = 32
    private const val MAX_SEGMENTS_HTTP1 = 16
    private const val METERED_SEGMENTS = 12
    private const val CONSTRAINED_SEGMENTS = 6
    private const val START_CONNECTIONS = 8
    private const val START_SEGMENTS = 4

    private const val PREFS_NAME = "clint_download_auto"
    private const val KIND_CONNECTIONS = "c"
    private const val KIND_SEGMENTS = "s"
    private const val MAX_REMEMBERED = 100

    private enum class Condition { NORMAL, METERED, CONSTRAINED }

    private val remembered = ConcurrentHashMap<String, Int>()
    @Volatile private var loaded = false

    fun isAuto(value: Int): Boolean = value <= AUTO

    private fun condition(context: Context?): Condition {
        val ctx = context ?: return Condition.NORMAL
        val power = ctx.getSystemService(PowerManager::class.java)
        if (power != null) {
            if (power.isPowerSaveMode) return Condition.CONSTRAINED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                power.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
            ) return Condition.CONSTRAINED
        }
        val connectivity = ctx.getSystemService(ConnectivityManager::class.java)
        return if (connectivity?.isActiveNetworkMetered == true) Condition.METERED else Condition.NORMAL
    }

    fun connectionCeiling(context: Context?): Int = when (condition(context)) {
        Condition.NORMAL -> MAX_CONNECTIONS
        Condition.METERED -> METERED_CONNECTIONS
        Condition.CONSTRAINED -> CONSTRAINED_CONNECTIONS
    }

    fun segmentCeiling(context: Context?, multiplexed: Boolean): Int {
        val protocolCap = if (multiplexed) MAX_SEGMENTS_MULTIPLEXED else MAX_SEGMENTS_HTTP1
        return when (condition(context)) {
            Condition.NORMAL -> protocolCap
            Condition.METERED -> minOf(protocolCap, METERED_SEGMENTS)
            Condition.CONSTRAINED -> minOf(protocolCap, CONSTRAINED_SEGMENTS)
        }
    }

    fun startingConnections(context: Context?, host: String, ceiling: Int): Int =
        maxOf(learned(context, KIND_CONNECTIONS, host) ?: 0, START_CONNECTIONS).coerceIn(1, ceiling.coerceAtLeast(1))

    fun startingSegments(context: Context?, host: String, ceiling: Int): Int =
        maxOf(learned(context, KIND_SEGMENTS, host) ?: 0, START_SEGMENTS).coerceIn(1, ceiling.coerceAtLeast(1))

    fun rememberConnections(context: Context?, host: String, value: Int) =
        rememberHigher(context, KIND_CONNECTIONS, host, value, START_CONNECTIONS)

    fun rememberSegments(context: Context?, host: String, value: Int) =
        rememberHigher(context, KIND_SEGMENTS, host, value, START_SEGMENTS)

    fun clear(context: Context) {
        remembered.clear()
        loaded = true
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun plannedParts(context: Context?, item: DownloadItem, host: String, manualMinPartBytes: Long): Int {
        if (!isAuto(item.splitParts)) {
            return maxOf(1, minOf(item.splitParts, (item.totalBytes / manualMinPartBytes).toInt()))
        }
        val connections = if (isAuto(item.multithreadingParts)) {
            startingConnections(context, host, connectionCeiling(context))
        } else item.multithreadingParts
        val bySize = (item.totalBytes / MIN_AUTO_PART_BYTES).coerceAtMost(MAX_AUTO_PARTS.toLong()).toInt()
        val bySpeed = (item.totalBytes / TARGET_AUTO_PART_BYTES).coerceAtMost(MAX_AUTO_PARTS.toLong()).toInt()
        return maxOf(1, minOf(maxOf(connections, 2, bySpeed), bySize))
    }

    private fun hostKey(kind: String, host: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(host.lowercase().toByteArray(Charsets.UTF_8))
        return kind + ":" + digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                if (value is Int) remembered[key] = value
            }
            loaded = true
        }
    }

    private fun learned(context: Context?, kind: String, host: String): Int? {
        if (context == null || host.isBlank()) return null
        ensureLoaded(context)
        return remembered[hostKey(kind, host)]
    }

    private fun rememberHigher(context: Context?, kind: String, host: String, value: Int, floor: Int) {
        if (context == null || host.isBlank() || value <= floor) return
        ensureLoaded(context)
        val key = hostKey(kind, host)
        if ((remembered[key] ?: 0) >= value) return
        remembered[key] = value
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        val overflow = remembered.size - MAX_REMEMBERED
        if (overflow > 0) {
            remembered.keys.filter { it != key }.take(overflow).forEach {
                remembered.remove(it)
                editor.remove(it)
            }
        }
        editor.putInt(key, value).apply()
    }
}

internal class AutoConcurrencyController(
    private val current: AtomicInteger,
    private val maxAllowed: () -> Int,
    private val speedLimit: () -> Long
) {
    private val rates = ArrayDeque<Double>()
    private var windowStartAt = 0L
    private var windowStartBytes = 0L
    private var probeStartedAt = 0L
    private var probeBaseCount = 0
    private var probeBaseRate = 0.0
    private var settled = false

    fun onTick(now: Long, totalBytes: Long, canGrow: Boolean, blocked: Boolean) {
        if (windowStartAt == 0L) {
            windowStartAt = now
            windowStartBytes = totalBytes
            return
        }
        val elapsed = now - windowStartAt
        if (elapsed < WINDOW_MS) return
        val rate = (totalBytes - windowStartBytes) * 1000.0 / elapsed
        windowStartAt = now
        windowStartBytes = totalBytes
        val ceiling = maxAllowed().coerceAtLeast(1)
        if (current.get() > ceiling) current.set(ceiling)
        if (settled) return
        if (blocked) {
            rates.clear()
            probeStartedAt = 0L
            return
        }
        rates.addLast(rate)
        while (rates.size > STABLE_SAMPLES) rates.removeFirst()
        if (probeStartedAt != 0L) {
            if (now - probeStartedAt < PROBE_SETTLE_MS || rates.size < STABLE_SAMPLES) return
            judgeProbe(rates.average())
            return
        }
        if (rates.size < STABLE_SAMPLES || !canGrow || current.get() >= ceiling) return
        val average = rates.average()
        if (average <= 0.0 || rates.any { abs(it - average) / average > MAX_DEVIATION }) return
        val limit = speedLimit()
        if (limit > 0L && average >= limit * LIMIT_SATURATION) return
        probeBaseCount = current.get()
        probeBaseRate = average
        probeStartedAt = now
        current.set(minOf(ceiling, probeBaseCount + GROWTH_STEP))
        rates.clear()
    }

    private fun judgeProbe(rate: Double) {
        probeStartedAt = 0L
        rates.clear()
        val connectionGain = (current.get() - probeBaseCount).toDouble() / probeBaseCount.coerceAtLeast(1)
        val speedGain = (rate - probeBaseRate) / probeBaseRate
        if (connectionGain <= 0.0 || speedGain < connectionGain * REQUIRED_GAIN_SHARE) settled = true
    }

    private companion object {
        const val WINDOW_MS = 1000L
        const val STABLE_SAMPLES = 5
        const val MAX_DEVIATION = 0.15
        const val PROBE_SETTLE_MS = 5000L
        const val GROWTH_STEP = 4
        const val REQUIRED_GAIN_SHARE = 0.8
        const val LIMIT_SATURATION = 0.9
    }
}
