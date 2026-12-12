package com.jhaiian.clint.grabber

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jhaiian.clint.downloads.ClintDownloadManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit

internal object GrabberThumbnails {

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "jfif", "avif", "svg")
    private const val CACHE_ENTRIES = 96
    private const val MAX_BYTES = 2L * 1024 * 1024
    private const val TARGET_PIXELS = 160
    private const val CONCURRENCY = 3
    private const val CALL_TIMEOUT_SECONDS = 10L

    private val cache = LruCache<String, ImageBitmap>(CACHE_ENTRIES)
    private val permits = Semaphore(CONCURRENCY)
    private val client = ClintDownloadManager.httpClient.newBuilder()
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    fun supports(link: GrabberLink): Boolean =
        link.extension in IMAGE_EXTENSIONS || (link.extension.isEmpty() && link.hint == GrabberFileType.IMAGE)

    fun cached(url: String): ImageBitmap? = cache.get(url)

    suspend fun load(session: GrabberSession, url: String, referer: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        return permits.withPermit {
            cache.get(url) ?: withContext(Dispatchers.IO) { fetch(session, url, referer) }?.also { cache.put(url, it) }
        }
    }

    private suspend fun fetch(session: GrabberSession, rawUrl: String, referer: String): ImageBitmap? {
        val url = rawUrl.toHttpUrlOrNull() ?: return null
        return try {
            val request = session.request(url, referer, accept = "image/*").build()
            val bytes = client.newCall(request).awaitResponse().use { response ->
                if (!response.isSuccessful) return@use null
                val source = response.body.source()
                source.request(MAX_BYTES + 1)
                if (source.buffer.size > MAX_BYTES) null else source.buffer.readByteArray()
            } ?: return null
            decode(bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun decode(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return GrabberSvg.render(bytes, TARGET_PIXELS)?.asImageBitmap()
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= TARGET_PIXELS && bounds.outHeight / (sample * 2) >= TARGET_PIXELS) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }
}

@Composable
internal fun rememberGrabberThumbnail(session: GrabberSession, link: GrabberLink, referer: String): ImageBitmap? {
    if (!GrabberThumbnails.supports(link)) return null
    val bitmap by produceState(GrabberThumbnails.cached(link.url), link.url) {
        if (value == null) value = GrabberThumbnails.load(session, link.url, referer)
    }
    return bitmap
}
