package com.jhaiian.clint.downloads

import android.content.Context
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.mega.MegaCtrDecryptor
import com.jhaiian.clint.downloads.mega.MegaRanges
import com.jhaiian.clint.downloads.mega.MegaSource
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response

internal class TransferMeter(private val id: Int, private val limiter: SpeedLimiter?) {

    private val global get() = ClintDownloadManager.globalSpeedLimiter

    fun batch(capacity: Int): Int =
        minOf(limiter?.batchBytes(capacity) ?: capacity, global.batchBytes(capacity))

    fun record(bytes: Int) {
        if (bytes <= 0) return
        if (id != DownloadLog.GLOBAL_ID) ClintDownloadManager.noteActivity(id)
        limiter?.acquire(bytes)
        global.acquire(bytes)
    }

    fun effectiveLimit(): Long =
        listOfNotNull(limiter?.currentLimit(), global.currentLimit()).filter { it > 0L }.minOrNull() ?: 0L

    fun isLimited(): Boolean = effectiveLimit() > 0L
}

internal class SpeedSampler(private val windowMs: Long, initialBytes: Long = 0L, initialSpeed: Long = 0L) {

    private var lastBytes = initialBytes
    private var lastAt = System.currentTimeMillis()

    var speed: Long = initialSpeed
        private set

    fun sample(totalBytes: Long, now: Long = System.currentTimeMillis()): Long {
        val elapsed = now - lastAt
        if (elapsed >= windowMs) {
            speed = (totalBytes - lastBytes) * 1000L / elapsed
            lastBytes = totalBytes
            lastAt = now
        }
        return speed
    }

    fun reset(totalBytes: Long, now: Long = System.currentTimeMillis()) {
        lastBytes = totalBytes
        lastAt = now
    }
}

internal val Protocol.displayName: String
    get() = when (this) {
        Protocol.HTTP_2, Protocol.H2_PRIOR_KNOWLEDGE -> "HTTP/2"
        Protocol.HTTP_1_0 -> "HTTP/1.0"
        else -> "HTTP/1.1"
    }

internal fun interface ChunkCipher {
    fun process(position: Long, buffer: ByteArray, offset: Int, count: Int)
}

internal enum class RangeAnswer { PARTIAL, WHOLE, OTHER }

internal sealed class DownloadSource {

    abstract val alwaysResumable: Boolean
    abstract val keepsFilename: Boolean

    abstract fun applyRange(builder: Request.Builder, url: String, start: Long, endInclusive: Long?, totalBytes: Long)

    abstract fun acceptedResume(response: Response, start: Long, totalBytes: Long): Boolean

    abstract fun rangeAnswer(response: Response, start: Long, totalBytes: Long): RangeAnswer

    abstract fun limitFailure(context: Context, code: Int): DownloadFailure?

    abstract fun cipher(): ChunkCipher?

    open val followsResolvedUrl: Boolean = false

    open fun applyValidator(builder: Request.Builder, item: DownloadItem) = Unit

    open fun changedOnServer(response: Response, item: DownloadItem): Boolean = false

    fun failure(code: Int): DownloadFailure = DownloadRetryPolicy.httpFailure(code, mega = this is Mega)

    data object Http : DownloadSource() {
        override val alwaysResumable = false
        override val keepsFilename = false
        override val followsResolvedUrl = true

        override fun applyRange(builder: Request.Builder, url: String, start: Long, endInclusive: Long?, totalBytes: Long) {
            builder.url(url).header("Range", if (endInclusive != null) "bytes=$start-$endInclusive" else "bytes=$start-")
        }

        override fun applyValidator(builder: Request.Builder, item: DownloadItem) =
            DownloadRequestHeaders.applyValidator(builder, item)

        override fun changedOnServer(response: Response, item: DownloadItem): Boolean =
            DownloadRequestHeaders.changedOnServer(response, item)

        override fun acceptedResume(response: Response, start: Long, totalBytes: Long): Boolean = response.code == 206

        override fun rangeAnswer(response: Response, start: Long, totalBytes: Long): RangeAnswer = when (response.code) {
            206 -> RangeAnswer.PARTIAL
            200 -> RangeAnswer.WHOLE
            else -> RangeAnswer.OTHER
        }

        override fun limitFailure(context: Context, code: Int): DownloadFailure? = null

        override fun cipher(): ChunkCipher? = null
    }

    class Mega(private val source: MegaSource) : DownloadSource() {
        override val alwaysResumable = true
        override val keepsFilename = true

        override fun applyRange(builder: Request.Builder, url: String, start: Long, endInclusive: Long?, totalBytes: Long) {
            val end = endInclusive ?: (totalBytes - 1)
            builder.url(if (end >= start) MegaRanges.url(url, start, end) else url)
        }

        override fun acceptedResume(response: Response, start: Long, totalBytes: Long): Boolean =
            response.code == 200 && totalBytes > start &&
                response.header("Content-Length")?.toLongOrNull().let { it == null || it == totalBytes - start }

        override fun rangeAnswer(response: Response, start: Long, totalBytes: Long): RangeAnswer = when {
            response.code != 200 -> RangeAnswer.OTHER
            start > 0L && response.header("Content-Length")?.toLongOrNull() == totalBytes -> RangeAnswer.WHOLE
            else -> RangeAnswer.PARTIAL
        }

        override fun limitFailure(context: Context, code: Int): DownloadFailure? =
            if (code == QUOTA_HTTP_CODE) DownloadFailure(context.getString(R.string.mega_error_quota), FailureKind.TRANSIENT) else null

        override fun cipher(): ChunkCipher {
            val decryptor = MegaCtrDecryptor(source)
            return ChunkCipher { position, buffer, offset, count -> decryptor.process(position, buffer, offset, count) }
        }

        private companion object {
            const val QUOTA_HTTP_CODE = 509
        }
    }

    companion object {
        fun of(item: DownloadItem): DownloadSource = item.mega?.let(::Mega) ?: Http
    }
}
