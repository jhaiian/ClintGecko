package com.jhaiian.clint.downloads

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.mega.MegaApi
import com.jhaiian.clint.downloads.mega.MegaErrors
import com.jhaiian.clint.downloads.mega.MegaException
import com.jhaiian.clint.downloads.mega.MegaPaths
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.SequenceInputStream
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.io.ByteArrayInputStream
import java.io.InputStream

internal object DownloadWorker {

    private const val MIN_PART_BYTES = 512 * 1024L
    const val SPACE_MARGIN_BYTES = 16L * 1024L * 1024L
    private const val MONITOR_TICK_MS = 200L
    private const val PROGRESS_CHECKPOINT_INTERVAL_MS = 2000L
    private const val PUBLISH_INTERVAL_MS = 250L
    private const val SPEED_WINDOW_MS = 1000L
    private const val RANGE_CHECK_TIMEOUT_SEC = 15L
    private const val COPY_BUFFER_BYTES = 256 * 1024
    const val SAF_COPY_BUFFER_BYTES = 256 * 1024
    private const val MAX_PARALLEL_RESTARTS = 2
    private const val NON_RESUMABLE_READ_TIMEOUT_SEC = 3600L
    private const val NON_RESUMABLE_STALL_MS = 45_000L
    private const val RESUMABLE_STALL_MS = 30_000L
    private const val MAX_NON_RESUMABLE_STALL_MS = 120_000L
    private const val IDLE_SPEED_RESET_MS = 3000L
    private const val HTML_TYPE = "text/html"
    private val REFUSED_CODES = setOf(401, 403)
    private val ERROR_PAGE_TYPES = setOf("text/html", "text/plain", "application/json")

    private val rangeRetryIds: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    class SafAccessException(message: String) : IOException(message)

    private class ConnectionStalledException(message: String) : IOException(message)

    private class SocketHolder {
        @Volatile
        var socket: Socket? = null
    }

    private val singleConnectionClient: OkHttpClient by lazy {
        ClintDownloadManager.transferClient.newBuilder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .addNetworkInterceptor { chain ->
                chain.request().tag(SocketHolder::class.java)?.socket = chain.connection()?.socket()
                chain.proceed(chain.request())
            }
            .build()
    }

    private val rangeCheckClient: OkHttpClient by lazy {
        ClintDownloadManager.transferClient.newBuilder().callTimeout(RANGE_CHECK_TIMEOUT_SEC, TimeUnit.SECONDS).build()
    }

    private suspend fun servesByteRanges(item: DownloadItem, url: String, contentLength: Long?): ContentRangeInfo? {
        val request = DownloadRequestHeaders.apply(Request.Builder().url(url), item)
            .tag(ClintDownloadManager.CallTag::class.java, ClintDownloadManager.CallTag(item.id))
            .header("Range", "bytes=1-1")
            .build()
        return try {
            withContext(DownloadDispatchers.network) {
                runInterruptible {
                    rangeCheckClient.newCall(request).execute().use { response ->
                        ContentRangeInfo.parse(response.header("Content-Range"))?.takeIf {
                            response.code == 206 && it.start == 1L && it.total != null && (contentLength == null || it.total == contentLength)
                        }
                    }
                }
            }
        } catch (e: IOException) {
            DownloadLog.d(item.id, "HTTP") { "Byte range check failed: ${e.javaClass.simpleName}: ${e.message}" }
            null
        }
    }

    private fun extendReadTimeout(response: Response, socketHolder: SocketHolder) {
        ignoreErrors {
            response.body.source().timeout().timeout(NON_RESUMABLE_READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            if (response.protocol == Protocol.HTTP_1_1 || response.protocol == Protocol.HTTP_1_0) {
                socketHolder.socket?.soTimeout = TimeUnit.SECONDS.toMillis(NON_RESUMABLE_READ_TIMEOUT_SEC).toInt()
            }
        }
    }

    internal fun DownloadItem.resetRetriesIfProgressed(startBytes: Long): DownloadItem =
        if (retryAttempt > 0 && bytesDownloaded > startBytes) copy(retryAttempt = 0) else this

    internal fun isCompleteOnDisk(context: Context, item: DownloadItem): Boolean {
        if (item.totalBytes <= 0L || item.bytesDownloaded < item.totalBytes) return false
        val target = DownloadTarget.of(item) ?: return false
        return target.length(context) == item.totalBytes
    }

    internal fun isCompleteInSafTemp(context: Context, item: DownloadItem): Boolean =
        DownloadFileHelper.isSafCustomMode(context, item) && DownloadFileHelper.isInTempDir(context, item.file) && isCompleteOnDisk(context, item)

    private suspend fun finishDownloaded(context: Context, downloaded: DownloadItem, viaTemp: Boolean) {
        if (DownloadTarget.of(downloaded) is DownloadTarget.Document) {
            finishDocument(context, downloaded)
            return
        }
        if (viaTemp) {
            moveTempToSaf(context, downloaded)
            return
        }
        var item = downloaded
        val partFile = item.file?.takeIf { DownloadFileHelper.isPartFile(it) }
        if (partFile != null) {
            val promoted = withContext(Dispatchers.IO) { DownloadFileHelper.promotePartFile(partFile) }
            if (promoted != null) {
                item = item.copy(file = promoted, filename = promoted.name)
            } else {
                DownloadLog.w(item.id, "FILE") { "Could not rename ${partFile.name}; keeping the finished file under its temporary name" }
            }
        }
        DownloadLifecycle.complete(context, item)
    }

    private suspend fun finishDocument(context: Context, downloaded: DownloadItem) {
        var item = downloaded
        val partUri = item.contentUri?.let(Uri::parse)
        if (partUri != null) {
            val desiredName = item.filename
            val promoted = withContext(Dispatchers.IO) { SafDirectWriter.promote(context, partUri, desiredName) }
            if (promoted != null) {
                val name = withContext(Dispatchers.IO) { SafDirectWriter.displayName(context, promoted) }
                item = item.copy(contentUri = promoted.toString(), filename = name ?: desiredName)
            } else {
                DownloadLog.w(item.id, "FILE") { "Could not rename the finished file in the chosen folder; it keeps its temporary name" }
            }
        }
        DownloadLifecycle.complete(context, item.copy(copyProgress = 100))
    }

    private suspend fun restartFromScratch(context: Context, item: DownloadItem) {
        withContext(Dispatchers.IO) { DownloadTarget.of(item)?.delete(context) }
        ClintDownloadManager.requestNextAttempt(
            item.withClockStopped().copy(
                bytesDownloaded = 0L, file = null, contentUri = null, resumable = false, partMap = "", completedPartsMask = 0L,
                partOffsets = "", partProgress = emptyList(), etag = null, lastModified = null, speedBytesPerSec = 0L
            )
        )
    }

    private fun looksLikeErrorPage(item: DownloadItem, contentType: String?): Boolean {
        if (contentType !in ERROR_PAGE_TYPES) return false
        val extension = item.filename.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) != contentType
    }

    private fun sentPageInstead(item: DownloadItem, response: Response): Boolean {
        if (!response.isSuccessful) return false
        val contentType = response.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
        if (contentType != HTML_TYPE) return false
        val extension = item.filename.substringAfterLast('.', "").lowercase()
        val expected = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: return false
        return expected != HTML_TYPE
    }

    private suspend fun fetchThroughBrowser(item: DownloadItem, call: Call): Response? = try {
        val response = withContext(DownloadDispatchers.network) {
            runInterruptible { call.execute() }
        }
        if (response.isSuccessful && !sentPageInstead(item, response)) {
            response
        } else {
            DownloadLog.w(item.id, "HTTP") { "The browser got ${response.code} ${response.header("Content-Type").orEmpty()} as well" }
            response.close()
            null
        }
    } catch (e: IOException) {
        DownloadLog.w(item.id, "HTTP") { "The browser could not fetch the file: ${e.message}" }
        null
    }

    private fun contentRangeMatches(header: String?, start: Long, totalBytes: Long): Boolean {
        val range = ContentRangeInfo.parse(header) ?: return true
        if (range.start != start) return false
        val total = range.total ?: return true
        return totalBytes <= 0L || total == totalBytes
    }

    fun safFailureKind(e: Throwable): FailureKind = when {
        e is SafAccessException || e is SecurityException -> FailureKind.NEEDS_USER_ACTION
        else -> DownloadRetryPolicy.kindOfMessage(e.message.orEmpty())
    }

    suspend fun run(context: Context, initialItem: DownloadItem) {
        var item = initialItem

        if (item.unmeteredOnly && !DownloadNetworkMonitor.isNetworkUnmetered(context)) {
            DownloadLifecycle.park(context, item.copy(status = DownloadStatus.PAUSED, wait = DownloadWait.UNMETERED, speedBytesPerSec = 0L))
            return
        }

        val placement = DownloadPlacement.of(context, item)
        val safMode = placement.viaTemp
        val source = DownloadSource.of(item)
        val speedLimiter = ClintDownloadManager.activeSpeedLimiters.getOrPut(item.id) {
            SpeedLimiter(item.speedLimitBytesPerSec)
        }

        if (withContext(Dispatchers.IO) { isCompleteOnDisk(context, item) }) {
            DownloadLog.i(item.id, "RESUME") { "All ${DownloadLog.formatBytes(item.totalBytes)} are already on disk; finishing without downloading again" }
            finishDownloaded(context, item, safMode)
            return
        }

        val existingTarget = DownloadTarget.of(item)
        val targetExists = existingTarget != null && withContext(Dispatchers.IO) { existingTarget.exists(context) }

        val resumeEffectiveParts = if (
            item.resumable && !item.parallelRateLimited && item.totalBytes > 0L &&
            targetExists && item.bytesDownloaded < item.totalBytes
        ) {
            DownloadAutoTuner.plannedParts(context, item, item.url.toHttpUrlOrNull()?.host.orEmpty(), MIN_PART_BYTES)
        } else 1

        if (resumeEffectiveParts > 1 && item.partMap.isBlank() && item.completedPartsMask == 0L && item.partOffsets.isBlank() &&
            item.bytesDownloaded in 1 until item.totalBytes
        ) {
            val prefix = item.bytesDownloaded
            item = item.copy(partMap = PartMap.encode(listOf(PartRange(0L, prefix - 1, prefix), PartRange(prefix, item.totalBytes - 1, 0L))))
        }

        if (resumeEffectiveParts <= 1 && item.partMap.isNotBlank()) {
            val savedParts = PartMap.decode(item.partMap, item.totalBytes)
            if (savedParts != null) {
                var prefix = 0L
                for (range in savedParts) {
                    prefix += range.done.get()
                    if (!range.complete) break
                }
                DownloadLog.i(item.id, "RESUME") { "Saved ranges cannot be resumed in parallel; continuing from byte $prefix (the contiguous downloaded prefix)" }
                item = item.copy(bytesDownloaded = prefix, partMap = "", partProgress = emptyList())
            }
        }

        val retriesRange = !item.resumable && !source.alwaysResumable && item.bytesDownloaded > 0L && targetExists && item.id in rangeRetryIds
        val restartsWithoutRanges = !item.resumable && !source.alwaysResumable && item.bytesDownloaded > 0L && !retriesRange
        if (retriesRange) {
            DownloadLog.i(item.id, "RESUME") {
                "The server did not offer byte ranges, but the connection dropped after ${DownloadLog.formatBytes(item.bytesDownloaded)}; asking it to continue from there anyway"
            }
        }
        if (restartsWithoutRanges) {
            DownloadLog.i(item.id, "RESUME") { "The server cannot resume this file; downloading it again from the beginning" }
            item = item.copy(bytesDownloaded = 0L, partMap = "", partProgress = emptyList(), completedPartsMask = 0L, partOffsets = "")
        }

        val isResumingFile = item.bytesDownloaded > 0L && targetExists

        DownloadLog.section(item.id, if (isResumingFile) "Resuming download attempt" else "Starting download attempt") {
            listOf(
                "File" to item.filename,
                "URL" to item.url,
                "Mode" to if (resumeEffectiveParts > 1) "parallel resume, $resumeEffectiveParts parts" else "probe then decide",
                "Storage" to when {
                    existingTarget is DownloadTarget.Document -> "written directly to the chosen folder"
                    safMode -> "chosen folder, written directly when possible"
                    else -> "written in place"
                },
                "Resume from" to if (isResumingFile) DownloadLog.formatBytes(item.bytesDownloaded) else null,
                "Finished parts" to if (item.completedPartsMask != 0L) java.lang.Long.bitCount(item.completedPartsMask) else null,
                "Retry attempt" to item.retryAttempt.takeIf { it > 0 },
                "Rate limited before" to item.parallelRateLimited.takeIf { it }
            )
        }

        var transferredBytes = -1L

        try {
            if (item.mega != null) {
                item = refreshMegaLink(context, item) ?: return
            }

            if (resumeEffectiveParts > 1) {
                item = item.copy(status = DownloadStatus.DOWNLOADING, activeStartedAt = System.currentTimeMillis())
                ClintDownloadManager.persistDownload(item)
                ClintDownloadManager.publish(item)
                runParallelDownload(
                    context, item, checkNotNull(existingTarget), resumeEffectiveParts, item.multithreadingParts, safMode,
                    speedLimiter = speedLimiter,
                    resolvedUrl = null,
                    resumeFromMask = item.completedPartsMask
                )
                return
            }

            item = item.copy(status = DownloadStatus.CONNECTING, speedBytesPerSec = 0L)
            ClintDownloadManager.persistDownload(item)
            ClintDownloadManager.publish(item)
            DownloadNotificationHelper.showProgressNotification(context, item)

            val socketHolder = SocketHolder()
            val probesRange = !isResumingFile && !restartsWithoutRanges && source is DownloadSource.Http
            val request = DownloadRequestHeaders.apply(Request.Builder(), item)
                .tag(ClintDownloadManager.CallTag::class.java, ClintDownloadManager.CallTag(item.id))
                .tag(SocketHolder::class.java, socketHolder)
                .apply {
                    if (isResumingFile) {
                        source.applyRange(this, item.url, item.bytesDownloaded, null, item.totalBytes)
                        source.applyValidator(this, item)
                    } else {
                        url(item.url)
                        if (probesRange) header("Range", "bytes=0-")
                    }
                }
                .build()
            val requestUrl = request.url.toString()

            if (ClintDownloadManager.isRemoved(item.id)) throw CancellationException("removed")

            DownloadLog.i(item.id, "HTTP") { "GET $requestUrl" + (request.header("Range")?.let { " \u00B7 Range $it" } ?: "") }
            val requestStartedAt = System.currentTimeMillis()
            var call = singleConnectionClient.newCall(request)
            var response = withContext(DownloadDispatchers.network) {
                runInterruptible { call.execute() }
            }
            if (probesRange && response.code == 416) {
                DownloadLog.w(item.id, "HTTP") { "Server rejected the range probe (HTTP 416); requesting the whole file" }
                response.close()
                call = singleConnectionClient.newCall(request.newBuilder().removeHeader("Range").build())
                response = withContext(DownloadDispatchers.network) {
                    runInterruptible { call.execute() }
                }
            }
            if (isResumingFile && response.code == 200 && request.header("If-Range") != null && !source.changedOnServer(response, item)) {
                DownloadLog.w(item.id, "RESUME") { "Server did not accept the resume check; asking again without it" }
                response.close()
                call = singleConnectionClient.newCall(request.newBuilder().removeHeader("If-Range").build())
                response = withContext(DownloadDispatchers.network) {
                    runInterruptible { call.execute() }
                }
            }
            var throughBrowser = false
            if (source is DownloadSource.Http && BrowserDownloads.isAvailable && (response.code in REFUSED_CODES || sentPageInstead(item, response))) {
                DownloadLog.w(item.id, "HTTP") { "The site answered ${response.code} ${response.header("Content-Type").orEmpty()} instead of the file; asking again through the browser" }
                val browserCall = BrowserDownloads.newCall(item, request)
                fetchThroughBrowser(item, browserCall)?.let {
                    response.close()
                    call = browserCall
                    response = it
                    item = item.copy(splitParts = 1)
                    throughBrowser = true
                }
            }
            DownloadLog.i(item.id, "HTTP") {
                buildString {
                    append("Response ${response.code} ${response.message} \u00B7 ${response.protocol.displayName} \u00B7 ${System.currentTimeMillis() - requestStartedAt} ms")
                    if (response.request.url.toString() != item.url) append("\nFinal URL: ${response.request.url}")
                    listOf("Content-Length", "Content-Range", "Content-Type", "Accept-Ranges", "Content-Disposition", "ETag", "Last-Modified", "Server")
                        .forEach { name -> response.header(name)?.let { append("\n$name: $it") } }
                }
            }
            if (retriesRange && (response.isSuccessful || response.code == 416)) rangeRetryIds.remove(item.id)

            if (ClintDownloadManager.isRemoved(item.id)) {
                response.close()
                throw CancellationException("removed")
            }

            if (DownloadLifecycle.isStopping(item.id)) {
                response.close()
                DownloadLifecycle.settleStopped(context, item)
                return
            }

            if (!response.isSuccessful) {
                if (response.code == 416 && isResumingFile) {
                    val remoteTotal = ContentRangeInfo.parseUnsatisfiedTotal(response.header("Content-Range"))
                    response.close()
                    val localLength = withContext(Dispatchers.IO) { existingTarget.length(context) }
                    if (remoteTotal != null && remoteTotal > 0L && localLength == remoteTotal &&
                        (item.totalBytes <= 0L || item.totalBytes == remoteTotal) && item.bytesDownloaded >= remoteTotal
                    ) {
                        DownloadLog.i(item.id, "RESUME") { "Server reports the file is already complete (${DownloadLog.formatBytes(remoteTotal)})" }
                        finishDownloaded(context, item.copy(totalBytes = remoteTotal, bytesDownloaded = remoteTotal), safMode)
                    } else {
                        DownloadLog.w(item.id, "RESUME") { "Server rejected the resume position (HTTP 416); restarting from the beginning" }
                        restartFromScratch(context, item)
                    }
                    return
                }
                DownloadLog.e(item.id, "HTTP") { "Server refused the request with ${response.code} ${response.message}" }
                response.close()
                DownloadLifecycle.fail(context, item, source.limitFailure(context, response.code) ?: source.failure(response.code))
                return
            }

            item = item.copy(protocol = if (throughBrowser) "" else response.protocol.displayName)
            val serverAcceptedRange = isResumingFile && source.acceptedResume(response, item.bytesDownloaded, item.totalBytes)
            val changedOnServer = isResumingFile && source.changedOnServer(response, item)

            if (serverAcceptedRange && changedOnServer) {
                DownloadLog.w(item.id, "RESUME") { "The file changed on the server since the download started; restarting from the beginning" }
                response.close()
                restartFromScratch(context, item)
                return
            }

            if (isResumingFile && serverAcceptedRange &&
                !contentRangeMatches(response.header("Content-Range"), item.bytesDownloaded, item.totalBytes)
            ) {
                DownloadLog.w(item.id, "RESUME") {
                    "Server answered with a different range or file size (${response.header("Content-Range")}); restarting from the beginning"
                }
                response.close()
                restartFromScratch(context, item)
                return
            }

            if (retriesRange && serverAcceptedRange) {
                DownloadLog.i(item.id, "RESUME") { "Server continued from byte ${item.bytesDownloaded}; the download can now be paused and resumed" }
                item = item.copy(resumable = true)
            }

            val body = response.body
            val rawStream = body.byteStream()
            var peekedBytes: ByteArray? = null

            if (isResumingFile && !serverAcceptedRange) {
                val contentType = response.header("Content-Type")?.substringBefore(";")?.trim()?.lowercase()
                val head = withContext(DownloadDispatchers.network) {
                    runInterruptible { DownloadFilenameResolver.readHead(rawStream) }
                }
                peekedBytes = head
                if (looksLikeErrorPage(item, contentType) ||
                    (!source.keepsFilename && DownloadFilenameResolver.looksLikePlaceholder(item.filename, contentType, head))
                ) {
                    DownloadLog.e(item.id, "RESUME") {
                        "Server ignored the range request and returned ${contentType ?: "an unknown type"} instead of the file; the link has probably expired. The downloaded part is kept"
                    }
                    response.close()
                    DownloadLifecycle.fail(context, item, context.getString(R.string.download_error_link_expired))
                    return
                }
                DownloadLog.w(item.id, "RESUME") {
                    if (changedOnServer) "The file changed on the server since the download started; restarting from the beginning"
                    else "Server ignored the range request (HTTP ${response.code}); restarting from the beginning"
                }
                item = item.copy(bytesDownloaded = 0L, resumable = false, file = null, contentUri = null)
                withContext(Dispatchers.IO) { existingTarget.delete(context) }
            }

            val effectiveResume = isResumingFile && serverAcceptedRange

            var writeStartPos = item.bytesDownloaded
            var outputTarget: DownloadTarget

            if (effectiveResume) {
                outputTarget = checkNotNull(existingTarget)
            } else {
                val beforeProbe = item
                val probedRange = ContentRangeInfo.parse(response.header("Content-Range"))?.takeIf { response.code == 206 && it.start == 0L }
                val contentLength = response.header("Content-Length")?.toLongOrNull()
                val checkedRange = if (probedRange == null && source is DownloadSource.Http && response.code == 200 && !throughBrowser) {
                    servesByteRanges(item, response.request.url.toString(), contentLength)
                } else null
                val advertised = response.header("Accept-Ranges") == "bytes"
                DownloadLog.i(item.id, "HTTP") {
                    when {
                        probedRange != null -> "Server answered the range probe with 206; the download can resume"
                        checkedRange != null -> "Server sent the whole file for bytes=0- but answered bytes=1-1 with 206; the download can resume"
                        advertised -> "Server advertises Accept-Ranges but did not send a byte range; downloading with one connection"
                        else -> "Server does not send byte ranges; downloading with one connection"
                    }
                }
                item = item.copy(
                    resumable = source.alwaysResumable || probedRange != null || checkedRange != null,
                    totalBytes = probedRange?.total ?: contentLength ?: checkedRange?.total ?: -1L,
                    bytesDownloaded = 0L,
                    etag = response.header("ETag"),
                    lastModified = response.header("Last-Modified"),
                    partMap = "",
                    completedPartsMask = 0L,
                    partOffsets = ""
                )
                writeStartPos = 0L
                ClintDownloadManager.publish(item)

                val peeked = peekedBytes ?: withContext(DownloadDispatchers.network) {
                    runInterruptible { DownloadFilenameResolver.readHead(rawStream) }
                }
                peekedBytes = peeked

                if (beforeProbe.totalBytes > 0L && !source.keepsFilename &&
                    DownloadFilenameResolver.looksLikePlaceholder(beforeProbe.filename, response.header("Content-Type"), peeked)
                ) {
                    DownloadLog.e(item.id, "HTTP") {
                        "Expected ${DownloadLog.formatBytes(beforeProbe.totalBytes)} for ${beforeProbe.filename} but the server sent " +
                            "${response.header("Content-Type") ?: "an unknown type"} instead; the link has probably expired"
                    }
                    response.close()
                    DownloadLifecycle.fail(context, beforeProbe, context.getString(R.string.download_error_link_expired))
                    return
                }

                val finalFilename = if (source.keepsFilename) item.filename else DownloadFilenameResolver.refine(
                    item.filename,
                    response.header("Content-Type"),
                    peeked
                )
                item = item.copy(filename = finalFilename)

                val planned = item
                val (createdTarget, createdName) = withContext(Dispatchers.IO) {
                    val existing = DownloadTarget.of(planned)
                    if (existing != null && planned.totalBytes > 0 && existing.length(context) == planned.totalBytes) {
                        existing to when (existing) {
                            is DownloadTarget.Local -> DownloadFileHelper.finalNameOf(existing.file)
                            is DownloadTarget.Document -> initialItem.filename
                        }
                    } else {
                        if (existing != null) ignoreErrors { existing.delete(context) }
                        val document = if (safMode) SafDirectWriter.createPart(context, planned, finalFilename) else null
                        if (document != null) {
                            DownloadTarget.Document(document.uri) to document.finalName
                        } else {
                            val file = placement.reserve(finalFilename)
                            DownloadTarget.Local(file) to DownloadFileHelper.finalNameOf(file)
                        }
                    }
                }
                outputTarget = createdTarget
                item = when (createdTarget) {
                    is DownloadTarget.Local -> item.copy(filename = createdName, file = createdTarget.file, contentUri = null)
                    is DownloadTarget.Document -> item.copy(filename = createdName, file = null, contentUri = createdTarget.uri.toString())
                }
                DownloadLog.i(item.id, "FILE") {
                    "Saving to ${createdTarget.location} \u00B7 size ${DownloadLog.formatBytes(item.totalBytes)} \u00B7 resumable ${item.resumable}"
                }

                if (item.totalBytes > 0) {
                    val free = withContext(Dispatchers.IO) { createdTarget.availableBytes(context) }
                    if (free >= 0L && free < item.totalBytes + SPACE_MARGIN_BYTES) {
                        DownloadLog.e(item.id, "STORAGE") { "Not enough space: needs ${DownloadLog.formatBytes(item.totalBytes)}, ${DownloadLog.formatBytes(free)} free" }
                        response.close()
                        DownloadLifecycle.fail(
                            context, item,
                            context.getString(R.string.download_error_not_enough_space, formatFileSize(item.totalBytes), formatFileSize(free)),
                            scheduleRetry = false
                        )
                        return
                    }
                    val allocated = preAllocateFile(context, item, createdTarget)
                    if (allocated == null) return
                    item = allocated

                    if (DownloadLifecycle.isStopping(item.id)) {
                        DownloadLifecycle.settleStopped(context, item)
                        return
                    }

                    val effectiveParts = DownloadAutoTuner.plannedParts(context, item, item.url.toHttpUrlOrNull()?.host.orEmpty(), MIN_PART_BYTES)
                    if (item.resumable && effectiveParts > 1 && !item.parallelRateLimited) {
                        DownloadLog.i(item.id, "PARTS") { "Server supports ranges; switching to $effectiveParts parts with ${if (DownloadAutoTuner.isAuto(item.multithreadingParts)) "auto" else item.multithreadingParts} connections" }
                        response.close()
                        item = item.copy(status = DownloadStatus.DOWNLOADING, activeStartedAt = System.currentTimeMillis())
                        ClintDownloadManager.persistDownload(item)
                        ClintDownloadManager.publish(item)
                        runParallelDownload(
                            context, item, createdTarget, effectiveParts, item.multithreadingParts, safMode,
                            speedLimiter = speedLimiter,
                            resolvedUrl = response.request.url.toString().takeIf { source.followsResolvedUrl }
                        )
                        return
                    }
                }
            }

            val inputStream = if (effectiveResume) {
                rawStream
            } else {
                SequenceInputStream(ByteArrayInputStream(peekedBytes ?: ByteArray(0)), rawStream)
            }

            if (!item.resumable) extendReadTimeout(response, socketHolder)

            item = item.copy(status = DownloadStatus.DOWNLOADING, activeStartedAt = System.currentTimeMillis())
            ClintDownloadManager.persistDownload(item)
            ClintDownloadManager.publish(item)
            DownloadLog.i(item.id, "TRANSFER") {
                "Single connection transfer from byte $writeStartPos" + when {
                    !item.resumable -> " \u00B7 server does not advertise ranges, so a stalled connection gets ${NON_RESUMABLE_STALL_MS / 1000} to ${MAX_NON_RESUMABLE_STALL_MS / 1000} s before reconnecting and asking to continue anyway"
                    item.parallelRateLimited -> " \u00B7 parallel mode disabled after rate limiting"
                    item.totalBytes <= 0L -> " \u00B7 size unknown"
                    else -> ""
                }
            }

            val copyResult = copyToFile(
                context, item, call, inputStream, outputTarget, writeStartPos, TransferMeter(item.id, speedLimiter), source.cipher()
            ) { transferredBytes = it }
            item = copyResult.item

            if (copyResult.reconnect) {
                if (!item.resumable) rangeRetryIds.add(item.id)
                val reconnecting = item.withClockStopped().copy(speedBytesPerSec = 0L).resetRetriesIfProgressed(initialItem.bytesDownloaded)
                ClintDownloadManager.persistDownload(reconnecting)
                ClintDownloadManager.publish(reconnecting)
                ClintDownloadManager.requestNextAttempt(reconnecting)
                return
            }

            if (!copyResult.completed) {
                DownloadLifecycle.settleStopped(context, item)
                return
            }

            if (item.totalBytes > 0L && item.bytesDownloaded != item.totalBytes) {
                DownloadLog.e(item.id, "VERIFY") { "Size check failed: received ${item.bytesDownloaded} of ${item.totalBytes} bytes" }
                DownloadLifecycle.fail(
                    context, item.resetRetriesIfProgressed(initialItem.bytesDownloaded),
                    context.getString(R.string.download_error_size_mismatch, formatFileSize(item.bytesDownloaded), formatFileSize(item.totalBytes))
                )
                return
            }
            DownloadLog.i(item.id, "VERIFY") { "Size check passed: ${DownloadLog.formatBytes(item.bytesDownloaded)}" }
            if (item.totalBytes <= 0L) item = item.copy(totalBytes = item.bytesDownloaded)

            finishDownloaded(context, item, safMode)
        } catch (e: Throwable) {
            val failedItem = if (transferredBytes > item.bytesDownloaded) {
                item.copy(bytesDownloaded = transferredBytes, speedBytesPerSec = 0L)
            } else item
            handleAttemptFailure(context, failedItem.resetRetriesIfProgressed(initialItem.bytesDownloaded), e)
            if (e is CancellationException) throw e
        }
    }

    private suspend fun refreshMegaLink(context: Context, item: DownloadItem): DownloadItem? {
        val source = item.mega ?: return item
        DownloadLog.i(item.id, "MEGA") { "Requesting a fresh download link for MEGA file ${source.handle}" }
        val info = try {
            withContext(DownloadDispatchers.network) {
                runInterruptible { MegaApi.fileInfo(source, item.userAgent) }
            }
        } catch (e: MegaException) {
            DownloadLog.e(item.id, "MEGA") { "MEGA refused the link request (code ${e.code})" }
            DownloadLifecycle.fail(
                context, item, MegaErrors.message(context, e),
                kind = if (e.isPermanent) FailureKind.NEEDS_USER_ACTION else FailureKind.TRANSIENT
            )
            return null
        }
        if (item.totalBytes > 0L && info.size > 0L && info.size != item.totalBytes) {
            DownloadLog.w(item.id, "MEGA") { "MEGA reports ${info.size} bytes but ${item.totalBytes} were expected" }
        }
        if (info.downloadUrl != item.url) ClintDownloadManager.updateResolvedUrl(item.id, info.downloadUrl)
        return item.copy(url = info.downloadUrl)
    }

    private suspend fun handleAttemptFailure(context: Context, item: DownloadItem, e: Throwable) {
        val cancelled = e is CancellationException || !currentCoroutineContext().isActive
        if (!cancelled && item.status != DownloadStatus.PAUSED && DownloadLifecycle.isStopping(item.id)) {
            DownloadLog.i(item.id, "USER") { "Connection closed for pause" }
            DownloadLifecycle.settleStopped(context, item)
            return
        }
        if (cancelled) {
            DownloadLog.i(item.id, "CANCEL") { "Attempt cancelled (${e.message ?: "no reason"})" }
        } else {
            DownloadLog.error(item.id, "ERROR", "Attempt failed: ${e.javaClass.simpleName}: ${e.message}", e)
        }
        suspend fun cleanup() {
            if (item.status != DownloadStatus.PAUSED) {
                if (cancelled) {
                    if (ClintDownloadManager.isRemoved(item.id)) {
                        withContext(Dispatchers.IO) { DownloadTarget.of(item)?.delete(context) }
                    }
                } else {
                    DownloadLifecycle.fail(context, item, e.message ?: context.getString(R.string.download_error_unknown))
                }
            }
        }
        if (cancelled) {
            withContext(NonCancellable) { cleanup() }
        } else {
            cleanup()
        }
    }

    private class CopyResult(val item: DownloadItem, val completed: Boolean, val reconnect: Boolean)

    private suspend fun copyToFile(
        context: Context,
        item: DownloadItem,
        call: Call,
        inputStream: InputStream,
        target: DownloadTarget,
        writeStartPos: Long,
        meter: TransferMeter,
        cipher: ChunkCipher?,
        onProgress: (Long) -> Unit
    ): CopyResult {
        val id = item.id
        val downloaded = AtomicLong(item.bytesDownloaded)
        val sampler = SpeedSampler(SPEED_WINDOW_MS, downloaded.get(), item.speedBytesPerSec)
        var reachedEof = false
        var lastPublishAt = 0L
        val transferStartedAt = System.currentTimeMillis()
        val lastDataAt = AtomicLong(transferStartedAt)
        val stalled = AtomicBoolean(false)
        val networkChanged = AtomicBoolean(false)
        val networkEpoch = DownloadNetworkMonitor.networkEpoch
        var reconnect = false
        val writer = withContext(Dispatchers.IO) { DownloadFileWriter(target.openChannel(context), COPY_BUFFER_BYTES, context.getString(R.string.download_error_storage_not_responding)) }

        fun snapshot(): DownloadItem = item.copy(bytesDownloaded = downloaded.get(), speedBytesPerSec = sampler.speed)

        try {
            coroutineScope {
                val pauseWatcher = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
                    try {
                        var idlePublished = false
                        var writerBusyAt = 0L
                        var lastCheckpointAt = System.currentTimeMillis()
                        while (!DownloadLifecycle.isStopping(id)) {
                            delay(MONITOR_TICK_MS)
                            val now = System.currentTimeMillis()
                            if (item.resumable && now - lastCheckpointAt >= PROGRESS_CHECKPOINT_INTERVAL_MS) {
                                lastCheckpointAt = now
                                val committed = downloaded.get()
                                runInterruptible { writer.awaitQueued() }
                                if (writer.failure == null) {
                                    ClintDownloadManager.checkpointProgress(id, committed, 0L, "", generation = item.generation)
                                }
                            }
                            if (item.resumable && DownloadNetworkMonitor.networkEpoch != networkEpoch) {
                                DownloadLog.i(id, "NETWORK") { "The network changed; reconnecting from byte ${downloaded.get()}" }
                                networkChanged.set(true)
                                break
                            }
                            if (writer.hasPending) writerBusyAt = now
                            val networkIdleMs = now - maxOf(lastDataAt.get(), writerBusyAt)
                            val stallLimitMs = if (item.resumable) RESUMABLE_STALL_MS
                            else (now - transferStartedAt).coerceIn(NON_RESUMABLE_STALL_MS, MAX_NON_RESUMABLE_STALL_MS)
                            if (networkIdleMs >= stallLimitMs) {
                                DownloadLog.w(id, "STALL") { "No data received for ${networkIdleMs / 1000}s; reconnecting" }
                                stalled.set(true)
                                break
                            }
                            val idleMs = now - lastDataAt.get()
                            if (idleMs < IDLE_SPEED_RESET_MS) {
                                idlePublished = false
                            } else if (!idlePublished) {
                                idlePublished = true
                                val idle = item.copy(bytesDownloaded = downloaded.get(), speedBytesPerSec = 0L)
                                DownloadNotificationHelper.showProgressNotificationThrottled(context, idle)
                                ClintDownloadManager.publish(idle)
                            }
                        }
                    } finally {
                        call.cancel()
                        ignoreErrors { inputStream.close() }
                    }
                }
                try {
                    withContext(DownloadDispatchers.network) {
                        runInterruptible {
                            var position = writeStartPos
                            inputStream.use { input ->
                                val reader = BatchedReader(input, ByteArray(COPY_BUFFER_BYTES))
                                while (true) {
                                    if (ClintDownloadManager.isRemoved(id)) throw CancellationException("removed")
                                    if (DownloadLifecycle.isStopping(id)) break
                                    val read = try {
                                        reader.fill(meter.batch(COPY_BUFFER_BYTES))
                                    } catch (e: IOException) {
                                        if (ClintDownloadManager.isRemoved(id)) throw CancellationException("removed")
                                        if (DownloadLifecycle.isStopping(id)) break else throw e
                                    }
                                    if (read == -1) {
                                        if (DownloadLifecycle.isStopping(id)) break
                                        reachedEof = true
                                        break
                                    }
                                    cipher?.process(position, reader.buffer, 0, read)
                                    writer.write(position, reader.buffer, 0, read)
                                    position += read
                                    val total = downloaded.addAndGet(read.toLong())
                                    lastDataAt.set(System.currentTimeMillis())
                                    meter.record(read)
                                    val now = System.currentTimeMillis()
                                    lastDataAt.set(now)
                                    sampler.sample(total, now)
                                    if (now - lastPublishAt >= PUBLISH_INTERVAL_MS) {
                                        lastPublishAt = now
                                        val current = snapshot()
                                        DownloadNotificationHelper.showProgressNotificationThrottled(context, current)
                                        ClintDownloadManager.publish(current)
                                    }
                                }
                            }
                        }
                    }
                } catch (e: IOException) {
                    if (writer.failure != null) throw e
                    val delivered = downloaded.get() > item.bytesDownloaded
                    when {
                        networkChanged.get() -> reconnect = true
                        stalled.get() && delivered -> reconnect = true
                        stalled.get() -> throw ConnectionStalledException(context.getString(R.string.download_error_connection_stalled))
                        !item.resumable && delivered -> {
                            DownloadLog.w(id, "NETWORK") { "The connection dropped at byte ${downloaded.get()} (${e.javaClass.simpleName}: ${e.message}); reconnecting" }
                            reconnect = true
                        }
                        else -> throw e
                    }
                } finally {
                    pauseWatcher.cancel()
                }
            }
        } finally {
            val writeError = withContext(NonCancellable + Dispatchers.IO) { writer.finish() }
            onProgress(writeStartPos + writer.writtenBytes)
            if (writeError != null) throw writeError
        }
        return CopyResult(snapshot(), reachedEof && !reconnect, reconnect)
    }

    internal suspend fun moveTempToSaf(context: Context, initialItem: DownloadItem) {
        var item = initialItem
        val treeUri = DownloadFileHelper.getSafTreeUri(context, item)
        val tempFile = item.file

        if (treeUri == null || tempFile == null) {
            DownloadLifecycle.complete(context, item)
            return
        }

        item = item.copy(status = DownloadStatus.COPYING_TEMP, copyProgress = 0)
        ClintDownloadManager.persistDownload(item)
        ClintDownloadManager.publish(item)
        DownloadNotificationHelper.showCopyingTempNotification(context, item)

        var createdDoc: DocumentFile? = null
        var copied = false
        try {
            var lastNotifiedProgress = 0
            item = withContext(Dispatchers.IO) {
                runInterruptible {
                    val docDir = DocumentFile.fromTreeUri(context, treeUri)
                        ?: throw SafAccessException(context.getString(R.string.download_error_saf_no_access))
                    if (!docDir.canWrite()) throw SafAccessException(context.getString(R.string.download_error_saf_not_writable))

                    val targetDir = MegaPaths.safDir(DownloadCategories.resolveSafDir(item.categorizeEnabled, docDir, item.filename), item)
                    val finalName = DownloadFileHelper.uniqueSafName(targetDir, item.filename)
                    val docFile = targetDir.createFile("application/octet-stream", finalName)
                        ?: throw SafAccessException(context.getString(R.string.download_error_saf_create_failed))
                    createdDoc = docFile

                    var working = item.copy(filename = docFile.name ?: item.filename)

                    val totalBytes = tempFile.length()
                    var bytesCopied = 0L
                    val buffer = ByteArray(SAF_COPY_BUFFER_BYTES)

                    val output = context.contentResolver.openOutputStream(docFile.uri)
                        ?: throw SafAccessException(context.getString(R.string.download_error_saf_no_stream))
                    output.use { out ->
                        tempFile.inputStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                out.write(buffer, 0, read)
                                bytesCopied += read
                                if (totalBytes > 0) {
                                    val newProgress = ((bytesCopied * 100) / totalBytes).toInt()
                                    if (newProgress != working.copyProgress) {
                                        working = working.copy(copyProgress = newProgress)
                                        DownloadNotificationHelper.showCopyingTempNotificationThrottled(context, working)
                                        ClintDownloadManager.publish(working)
                                        lastNotifiedProgress = newProgress
                                    }
                                }
                            }
                        }
                    }

                    working.copy(file = null, contentUri = docFile.uri.toString(), copyProgress = 100)
                }
            }
            copied = true

            item = item.copy(status = DownloadStatus.DELETING_TEMP)
            ClintDownloadManager.persistDownload(item)
            ClintDownloadManager.publish(item)
            DownloadNotificationHelper.showDeletingTempNotification(context, item)
            withContext(Dispatchers.IO) { tempFile.delete() }

            DownloadLifecycle.complete(context, item)
        } catch (e: Throwable) {
            if (copied) {
                ignoreErrors { tempFile.delete() }
            } else {
                createdDoc?.let { doc -> ignoreErrors { doc.delete() } }
            }
            if (e is CancellationException) {
                if (ClintDownloadManager.isRemoved(initialItem.id)) ignoreErrors { tempFile.delete() }
                throw e
            }
            if (item.status != DownloadStatus.PAUSED) {
                DownloadLog.e(item.id, "SAF") {
                    "Copying to the chosen folder failed (${e.javaClass.simpleName}: ${e.message})" +
                        if (copied) "" else "; the downloaded file is kept so only the copy is retried"
                }
                DownloadLifecycle.fail(
                    context, item, e.message ?: context.getString(R.string.download_error_unknown),
                    kind = if (copied) null else safFailureKind(e)
                )
            }
        }
    }

    private suspend fun preAllocateFile(context: Context, initialItem: DownloadItem, target: DownloadTarget): DownloadItem? {
        var item = initialItem.copy(status = DownloadStatus.ALLOCATING, allocationProgress = 0)
        ClintDownloadManager.persistDownload(item)
        ClintDownloadManager.publish(item)
        DownloadNotificationHelper.showAllocationNotification(context, item)

        if (ClintDownloadManager.isRemoved(item.id)) {
            withContext(Dispatchers.IO) { target.delete(context) }
            ClintDownloadManager.persistDownload(item)
            ClintDownloadManager.publish(item)
            return null
        }

        return try {
            val length = item.totalBytes
            withContext(Dispatchers.IO) {
                runInterruptible { target.setLength(context, length) }
            }
            item = item.copy(allocationProgress = 100)
            ClintDownloadManager.publish(item)
            DownloadNotificationHelper.showAllocationNotification(context, item)
            item
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            withContext(Dispatchers.IO) { target.delete(context) }
            DownloadLifecycle.fail(context, item, e.message ?: context.getString(R.string.download_error_unknown), scheduleRetry = false)
            null
        }
    }

    private suspend fun runParallelDownload(
        context: Context,
        initialItem: DownloadItem,
        target: DownloadTarget,
        totalParts: Int,
        simultaneousParts: Int,
        safMode: Boolean,
        speedLimiter: SpeedLimiter,
        resolvedUrl: String?,
        resumeFromMask: Long = 0L
    ) {
        val seeded = if (resumeFromMask != 0L && initialItem.completedPartsMask == 0L) initialItem.copy(completedPartsMask = resumeFromMask) else initialItem
        val outcome = ParallelDownloader.download(context, seeded, target, totalParts, simultaneousParts, speedLimiter, resolvedUrl)
        if (ClintDownloadManager.isStale(outcome.item)) {
            DownloadLog.i(initialItem.id, "CANCEL") { "A newer attempt took over; this one stopped" }
            return
        }
        when (outcome) {
            is ParallelOutcome.Completed -> finishDownloaded(context, outcome.item, safMode)
            is ParallelOutcome.Paused -> DownloadLifecycle.settleStopped(context, outcome.item)
            is ParallelOutcome.FallbackSingle -> {
                val item = outcome.item.copy(parallelRateLimited = true, speedBytesPerSec = 0L).withClockStopped()
                ClintDownloadManager.persistDownload(item)
                ClintDownloadManager.publish(item)
                if (outcome.waitMs > 0L) delay(outcome.waitMs)
                ClintDownloadManager.requestNextAttempt(item)
            }
            is ParallelOutcome.Restart -> {
                val restarts = outcome.item.restarts + 1
                val singleConnection = restarts >= MAX_PARALLEL_RESTARTS
                DownloadLog.w(outcome.item.id, "RESUME") {
                    "Restarting from the beginning: ${outcome.reason}" +
                        if (singleConnection) " · repeated restarts, continuing with one connection" else ""
                }
                withContext(Dispatchers.IO) { target.delete(context) }
                val item = outcome.item.withClockStopped().copy(
                    bytesDownloaded = 0L, partMap = "", completedPartsMask = 0L, partOffsets = "",
                    partProgress = emptyList(), etag = null, lastModified = null, speedBytesPerSec = 0L,
                    restarts = restarts, parallelRateLimited = outcome.item.parallelRateLimited || singleConnection
                )
                ClintDownloadManager.persistDownload(item)
                ClintDownloadManager.publish(item)
                ClintDownloadManager.requestNextAttempt(item)
            }
            is ParallelOutcome.Failed -> DownloadLifecycle.fail(
                context,
                outcome.item.withClockStopped().resetRetriesIfProgressed(initialItem.bytesDownloaded),
                outcome.failure
            )
        }
    }
}
