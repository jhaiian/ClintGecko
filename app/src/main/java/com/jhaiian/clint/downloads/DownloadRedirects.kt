package com.jhaiian.clint.downloads

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.ProtocolException

internal object DownloadRedirects : Interceptor {

    private const val MAX_REDIRECTS = 20
    private val FOLLOWED_CODES = setOf(301, 302, 303, 307, 308)

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var response = chain.proceed(request)
        var hops = 0
        while (response.code in FOLLOWED_CODES) {
            val target = response.header("Location")?.let(request.url::resolve) ?: return response
            response.close()
            if (chain.call().isCanceled()) throw IOException("Canceled")
            if (++hops > MAX_REDIRECTS) throw ProtocolException("Too many redirects: $hops")
            val previous = request
            request = follow(previous, response.code, target)
            DownloadLog.d(request.tag(ClintDownloadManager.CallTag::class.java)?.id ?: DownloadLog.GLOBAL_ID, "HTTP") {
                "Redirect ${response.code} to $target" +
                    if (previous.header("Cookie") != null && request.header("Cookie") == null) " · cookies not sent to the new site" else ""
            }
            response = chain.proceed(request)
        }
        return response
    }

    private fun follow(request: Request, code: Int, target: HttpUrl): Request {
        val builder = request.newBuilder().url(target)
        if (code == 303 || ((code == 301 || code == 302) && request.method == "POST")) {
            builder.method(if (request.method == "HEAD") "HEAD" else "GET", null)
            builder.removeHeader("Content-Type").removeHeader("Content-Length")
        }
        val downgrade = request.url.isHttps && !target.isHttps
        if (downgrade || site(request.url) != site(target)) builder.removeHeader("Cookie")
        if (downgrade || request.url.host != target.host) builder.removeHeader("Authorization")
        if (downgrade) builder.removeHeader("Referer")
        return builder.build()
    }

    private fun site(url: HttpUrl): String = url.topPrivateDomain() ?: url.host
}
