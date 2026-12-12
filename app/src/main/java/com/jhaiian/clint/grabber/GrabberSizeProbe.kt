package com.jhaiian.clint.grabber

import com.jhaiian.clint.downloads.ClintDownloadManager
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit

internal class GrabberSizeProbe(private val session: GrabberSession) {

    private val client = ClintDownloadManager.httpClient.newBuilder()
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    suspend fun sizeOf(link: GrabberLink, referer: String): Long {
        val url = link.url.toHttpUrlOrNull() ?: return UNKNOWN
        return try {
            val head = session.request(url, referer).head().build()
            val headSize = client.newCall(head).awaitResponse().use { response ->
                if (response.isSuccessful) response.body.contentLength().takeIf { it > 0L } else null
            }
            headSize ?: rangedSize(link.url, referer)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            UNKNOWN
        }
    }

    private suspend fun rangedSize(rawUrl: String, referer: String): Long {
        val url = rawUrl.toHttpUrlOrNull() ?: return UNKNOWN
        val request = session.request(url, referer).header("Range", "bytes=0-0").build()
        return client.newCall(request).awaitResponse().use { response ->
            when (response.code) {
                206 -> response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull() ?: UNKNOWN
                200 -> response.body.contentLength()
                else -> UNKNOWN
            }
        }
    }

    companion object {
        const val UNKNOWN = -1L
        private const val CALL_TIMEOUT_SECONDS = 8L
    }
}
