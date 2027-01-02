package com.jhaiian.clint.downloads

import android.os.SystemClock
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.util.ignoreErrors
import okhttp3.Call
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.buffer
import okio.source
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeoutException

internal object BrowserDownloads : Interceptor {

    private const val ANSWER_TIMEOUT_MS = 30_000L
    private const val IDLE_TIMEOUT_MS = 120_000L
    private const val POLL_MS = 500L
    private const val GECKO_TIMEOUT_MESSAGE = "Timed out"
    private val FORWARDED_HEADERS = listOf("Range", "If-Range")

    private val client: OkHttpClient by lazy {
        ClintDownloadManager.httpClient.newBuilder().addInterceptor(this).build()
    }

    val isAvailable: Boolean get() = ClintGecko.isRuntimeReady()

    fun newCall(item: DownloadItem, request: Request): Call =
        client.newCall(request.newBuilder().tag(DownloadItem::class.java, item).build())

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val item = request.tag(DownloadItem::class.java) ?: throw IOException("Missing download")
        val usesOwnCookies = !item.isIncognito && item.profileId != WebProfiles.DEFAULT_ID
        val flags = when {
            item.isIncognito -> GeckoWebExecutor.FETCH_FLAGS_PRIVATE
            usesOwnCookies -> GeckoWebExecutor.FETCH_FLAGS_ANONYMOUS
            else -> GeckoWebExecutor.FETCH_FLAGS_NONE
        }
        val builder = WebRequest.Builder(request.url.toString())
            .cacheMode(WebRequest.CACHE_MODE_NO_STORE)
            .header("Accept-Encoding", "identity")
        if (item.userAgent.isNotEmpty()) builder.header("User-Agent", item.userAgent)
        if (item.referer.isNotEmpty()) builder.referrer(item.referer)
        if (usesOwnCookies && item.cookies.isNotEmpty()) builder.header("Cookie", item.cookies)
        FORWARDED_HEADERS.forEach { name -> request.header(name)?.let { builder.header(name, it) } }
        val answer = await(GeckoWebExecutor(ClintGecko.runtime).fetch(builder.build(), flags), chain.call())
        return toResponse(request, answer, chain.call())
    }

    private fun await(result: GeckoResult<WebResponse>, call: Call): WebResponse {
        val deadline = SystemClock.elapsedRealtime() + ANSWER_TIMEOUT_MS
        while (true) {
            if (call.isCanceled()) throw IOException("Canceled")
            try {
                return result.poll(POLL_MS) ?: throw IOException("Empty answer")
            } catch (e: TimeoutException) {
                if (SystemClock.elapsedRealtime() >= deadline) throw IOException("No answer in time", e)
            } catch (e: WebRequestError) {
                throw IOException("Request failed with code ${e.code}", e)
            }
        }
    }

    private fun toResponse(request: Request, answer: WebResponse, call: Call): Response {
        val headers = Headers.Builder().apply {
            answer.headers.forEach { (name, value) -> ignoreErrors { addUnsafeNonAscii(name, value) } }
            if (!(get("Content-Encoding") ?: "identity").equals("identity", true)) removeAll("Content-Length")
        }.build()
        val stream = answer.body?.let { BrowserStream(it, answer, call) } ?: ByteArrayInputStream(ByteArray(0))
        return Response.Builder()
            .request(request.newBuilder().url(answer.uri.toHttpUrlOrNull() ?: request.url).build())
            .protocol(Protocol.HTTP_2)
            .code(answer.statusCode)
            .message("")
            .headers(headers)
            .body(
                stream.source().buffer().asResponseBody(
                    headers["Content-Type"]?.toMediaTypeOrNull(),
                    headers["Content-Length"]?.toLongOrNull() ?: -1L
                )
            )
            .build()
    }

    private class BrowserStream(
        private val body: InputStream,
        answer: WebResponse,
        private val call: Call
    ) : InputStream() {

        @Volatile
        private var closed = false

        init {
            answer.setReadTimeoutMillis(POLL_MS)
        }

        override fun read(): Int {
            val single = ByteArray(1)
            return if (read(single, 0, 1) < 0) -1 else single[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            val deadline = SystemClock.elapsedRealtime() + IDLE_TIMEOUT_MS
            while (true) {
                if (closed || call.isCanceled()) throw IOException("Canceled")
                try {
                    return body.read(b, off, len)
                } catch (e: IOException) {
                    if (e.message != GECKO_TIMEOUT_MESSAGE || SystemClock.elapsedRealtime() >= deadline) throw e
                }
            }
        }

        override fun close() {
            closed = true
            body.close()
        }
    }
}
