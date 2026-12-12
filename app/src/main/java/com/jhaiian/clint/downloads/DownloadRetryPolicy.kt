package com.jhaiian.clint.downloads

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import kotlin.random.Random
import com.jhaiian.clint.util.get

internal enum class FailureKind { TRANSIENT, SERVER_REJECTED, DISK_FULL, NEEDS_USER_ACTION }

internal class DownloadFailure(val message: String, val kind: FailureKind)

internal class RetrySettings(
    val enabled: Boolean,
    val retryUnrecoverable: Boolean,
    val maxAttempts: Int,
    val intervalSeconds: Long
) {
    companion object {
        fun read(context: Context, enabled: Boolean): RetrySettings {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            return RetrySettings(
                enabled = enabled,
                retryUnrecoverable = prefs[DownloadSettingsKeys.RETRY_UNRECOVERABLE],
                maxAttempts = prefs[DownloadSettingsKeys.RETRY_COUNT],
                intervalSeconds = prefs[DownloadSettingsKeys.RETRY_INTERVAL].toLong()
            )
        }
    }
}

internal sealed interface RetryDecision {
    data object WaitForNetwork : RetryDecision
    class Retry(val delaySeconds: Long) : RetryDecision
    data object GiveUp : RetryDecision
}

internal object DownloadRetryPolicy {

    private const val MAX_RETRY_DELAY_MS = 600_000L
    private const val RATE_LIMIT_BASE_SEC = 5L
    private const val MAX_RATE_LIMIT_WAIT_SEC = 300L
    private const val DISK_FULL_MESSAGE = "No space left on device"

    fun decide(
        kind: FailureKind,
        attempt: Int,
        settings: RetrySettings,
        retryable: Boolean,
        networkAvailable: Boolean,
        resumable: Boolean = true,
        random: Random = Random.Default
    ): RetryDecision {
        if (!retryable) return RetryDecision.GiveUp
        if (kind == FailureKind.TRANSIENT && !networkAvailable) return RetryDecision.WaitForNetwork
        if (kind == FailureKind.NEEDS_USER_ACTION || !settings.enabled) return RetryDecision.GiveUp
        if (!settings.retryUnrecoverable && (kind == FailureKind.SERVER_REJECTED || kind == FailureKind.DISK_FULL)) return RetryDecision.GiveUp
        if (settings.maxAttempts != 0 && attempt >= settings.maxAttempts) return RetryDecision.GiveUp
        val intervalMs = settings.intervalSeconds.coerceAtLeast(1L) * 1000L
        val delayMs = if (resumable) backoffMillis(intervalMs, attempt + 1, MAX_RETRY_DELAY_MS, random) else intervalMs
        return RetryDecision.Retry(delayMs / 1000L)
    }

    fun backoffMillis(baseMillis: Long, attempt: Int, capMillis: Long, random: Random = Random.Default): Long {
        val base = baseMillis.coerceAtLeast(1L)
        val capped = maxOf(base, minOf(capMillis, base shl (attempt - 1).coerceIn(0, 16)))
        return capped + random.nextLong(0L, capped / 5L + 1L)
    }

    fun rateLimitWaitSeconds(retryAfterSeconds: Long?, attempt: Int): Long =
        (retryAfterSeconds ?: (RATE_LIMIT_BASE_SEC shl attempt.coerceIn(0, 6))).coerceIn(1L, MAX_RATE_LIMIT_WAIT_SEC)

    fun httpFailureKind(code: Int, mega: Boolean = false): FailureKind = when (code) {
        408, 425, 429 -> FailureKind.TRANSIENT
        in 400..499 -> if (mega) FailureKind.TRANSIENT else FailureKind.SERVER_REJECTED
        else -> FailureKind.TRANSIENT
    }

    fun httpFailure(code: Int, mega: Boolean = false): DownloadFailure =
        DownloadFailure("Server error $code", httpFailureKind(code, mega))

    fun kindOfMessage(message: String): FailureKind =
        if (message.contains(DISK_FULL_MESSAGE, ignoreCase = true)) FailureKind.DISK_FULL else FailureKind.TRANSIENT
}
