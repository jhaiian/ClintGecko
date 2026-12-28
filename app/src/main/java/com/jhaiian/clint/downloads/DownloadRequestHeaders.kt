package com.jhaiian.clint.downloads

import com.jhaiian.clint.util.LocaleHelper
import okhttp3.Request
import okhttp3.Response
import java.util.Locale

internal object DownloadRequestHeaders {

    private const val FALLBACK_LANGUAGE = "en-US,en;q=0.9"

    @Volatile private var cached: Pair<Locale, String>? = null

    fun apply(builder: Request.Builder, item: DownloadItem): Request.Builder = builder
        .header("User-Agent", item.userAgent)
        .header("Accept", "*/*")
        .header("Accept-Language", acceptLanguage())
        .header("Accept-Encoding", "identity")
        .apply {
            if (item.referer.isNotEmpty()) header("Referer", item.referer)
            if (item.cookies.isNotEmpty()) header("Cookie", item.cookies)
        }

    private fun acceptLanguage(): String {
        val context = ClintDownloadManager.appContext ?: return FALLBACK_LANGUAGE
        val locale = runCatching { LocaleHelper.resolveEffectiveLocale(context) }.getOrNull() ?: return FALLBACK_LANGUAGE
        cached?.takeIf { it.first == locale }?.let { return it.second }
        val tag = locale.toLanguageTag()
        val languages = linkedSetOf(tag, tag.substringBefore('-'), "en").filter { it.isNotBlank() && it != "und" }
        val header = languages.mapIndexed { index, language ->
            if (index == 0) language else "$language;q=${"%.1f".format(Locale.ROOT, 1.0 - index / 10.0)}"
        }.joinToString(",").ifEmpty { FALLBACK_LANGUAGE }
        cached = locale to header
        return header
    }

    fun strongEtag(etag: String?): String? = etag?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("W/") }

    fun applyValidator(builder: Request.Builder, item: DownloadItem) {
        val validator = strongEtag(item.etag) ?: item.lastModified?.trim()?.takeIf { it.isNotEmpty() } ?: return
        builder.header("If-Range", validator)
    }

    fun changedOnServer(response: Response, item: DownloadItem): Boolean {
        val savedEtag = strongEtag(item.etag)
        val etag = strongEtag(response.header("ETag"))
        val savedModified = item.lastModified?.trim()?.takeIf { it.isNotEmpty() }
        val modified = response.header("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() }
        val modifiedDiffers = savedModified != null && modified != null && savedModified != modified
        return if (savedEtag != null && etag != null) {
            savedEtag != etag && (savedModified == null || modified == null || modifiedDiffers)
        } else {
            modifiedDiffers
        }
    }
}
