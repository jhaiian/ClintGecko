package com.jhaiian.clint.grabber

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.blocker.WebsiteBlocker
import com.jhaiian.clint.downloads.ClintDownloadManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Response
import java.util.concurrent.TimeUnit

internal data class GrabberScanRequest(
    val url: String,
    val depth: Int,
    val snapshot: GrabberPageSnapshot?
)

internal data class GrabberScanUpdate(
    val links: List<GrabberLink>,
    val pagesScanned: Int,
    val pagesTotal: Int,
    val finished: Boolean,
    val failed: Boolean = false
)

internal class GrabberScanner(context: Context, private val session: GrabberSession) {

    private val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
    private val client = ClintDownloadManager.httpClient.newBuilder()
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    fun scan(request: GrabberScanRequest): Flow<GrabberScanUpdate> = channelFlow {
        val root = request.url.toHttpUrlOrNull()
        if (root == null) {
            send(GrabberScanUpdate(emptyList(), 0, 0, finished = true, failed = true))
            return@channelFlow
        }
        val depth = request.depth.coerceIn(GrabberPrefs.MIN_DEPTH, GrabberPrefs.MAX_DEPTH)
        val liveLinks = request.snapshot
            ?.takeIf { it.links.isNotEmpty() && it.url.toHttpUrlOrNull()?.let(GrabberLinkParser::pageKey) == GrabberLinkParser.pageKey(root) }
            ?.links
        val files = LinkedHashMap<String, GrabberLink>()
        val seenPages = hashSetOf(GrabberLinkParser.pageKey(root))
        val mutex = Mutex()
        val permits = Semaphore(CONCURRENCY)
        var scanned = 0
        var queued = 1
        var loadedAny = false
        var frontier = listOf(root)

        for (level in 1..depth) {
            if (frontier.isEmpty()) break
            val next = ArrayList<HttpUrl>()
            coroutineScope {
                frontier.map { page ->
                    async {
                        val raws = if (level == 1 && liveLinks != null) liveLinks else permits.withPermit { fetch(page) }
                        mutex.withLock {
                            scanned++
                            if (raws != null) {
                                loadedAny = true
                                for (raw in raws) {
                                    val file = GrabberLinkParser.fileOf(raw)
                                    if (file != null) {
                                        if (files.size < MAX_LINKS && !isBlocked(file.host)) files.merge(file.url, file) { old, new ->
                                            if (old.hint == null && new.hint != null) new else old
                                        }
                                    } else if (level < depth && queued < MAX_PAGES && GrabberLinkParser.isPageRef(raw)) {
                                        val target = raw.url.toHttpUrlOrNull()
                                        if (target != null && GrabberLinkParser.sameSite(root, target) && !isBlocked(target.host) &&
                                            seenPages.add(GrabberLinkParser.pageKey(target))
                                        ) {
                                            next += target
                                            queued++
                                        }
                                    }
                                }
                            }
                            send(GrabberScanUpdate(files.values.toList(), scanned, queued, finished = false))
                        }
                    }
                }.awaitAll()
            }
            frontier = next
        }
        send(GrabberScanUpdate(files.values.toList(), scanned, queued, finished = true, failed = !loadedAny))
    }.flowOn(Dispatchers.IO)

    private fun isBlocked(host: String): Boolean = WebsiteBlocker.shouldBlock(prefs, host)

    private suspend fun fetch(page: HttpUrl): List<GrabberRawLink>? {
        if (isBlocked(page.host)) return null
        return try {
            val request = session.request(page, accept = HTML_ACCEPT).build()
            client.newCall(request).awaitResponse().use { readPage(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun readPage(response: Response): List<GrabberRawLink>? {
        if (!response.isSuccessful) return null
        val body = response.body
        val type = body.contentType()
        val subtype = type?.subtype.orEmpty()
        if (type != null && !subtype.contains("html") && !subtype.contains("xml")) {
            return listOf(GrabberRawLink(response.request.url.toString(), GrabberKind.MEDIA))
        }
        val source = body.source()
        source.request(MAX_BODY_BYTES)
        val text = source.buffer.readString(minOf(source.buffer.size, MAX_BODY_BYTES), type?.charset() ?: Charsets.UTF_8)
        return GrabberLinkParser.parseHtml(text, response.request.url)
    }

    private companion object {
        const val MAX_PAGES = 50
        const val MAX_LINKS = 5000
        const val MAX_BODY_BYTES = 3L * 1024 * 1024
        const val CONCURRENCY = 4
        const val CALL_TIMEOUT_SECONDS = 25L
        const val HTML_ACCEPT = "text/html,application/xhtml+xml,*/*;q=0.8"
    }
}
