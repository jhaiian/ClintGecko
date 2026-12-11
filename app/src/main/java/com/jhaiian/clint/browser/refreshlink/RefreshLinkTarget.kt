package com.jhaiian.clint.browser.refreshlink

import android.content.Context
import android.content.Intent
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.util.registeredDomain
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class RefreshLinkTarget(
    val downloadId: Int,
    val filename: String,
    val originalUrl: String,
    val originalReferer: String,
    val pageUrl: String
) {
    fun startUrl(homepageUrl: String): String =
        pageUrl.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: originalReferer.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: originalUrl.ifEmpty { homepageUrl }

    fun isRelated(downloadUrl: String, downloadPageUrl: String): Boolean {
        val originalDomains = setOfNotNull(domainOf(originalUrl), domainOf(originalReferer), domainOf(pageUrl))
        if (originalDomains.isEmpty()) return true
        return domainOf(downloadUrl) in originalDomains || domainOf(downloadPageUrl) in originalDomains
    }

    fun intent(context: Context): Intent = Intent(context, MainActivity::class.java)
        .putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        .putExtra(EXTRA_FILENAME, filename)
        .putExtra(EXTRA_ORIGINAL_URL, originalUrl)
        .putExtra(EXTRA_ORIGINAL_REFERER, originalReferer)
        .putExtra(EXTRA_PAGE_URL, pageUrl)

    companion object {
        private const val EXTRA_DOWNLOAD_ID = "extra_refresh_link_download_id"
        private const val EXTRA_FILENAME = "extra_refresh_link_filename"
        private const val EXTRA_ORIGINAL_URL = "extra_refresh_link_original_url"
        private const val EXTRA_ORIGINAL_REFERER = "extra_refresh_link_original_referer"
        private const val EXTRA_PAGE_URL = "extra_refresh_link_page_url"

        fun of(item: DownloadItem) = RefreshLinkTarget(
            downloadId = item.id,
            filename = item.filename,
            originalUrl = item.url,
            originalReferer = item.referer,
            pageUrl = item.pageUrl.ifBlank { item.streamPageUrl }
        )

        fun from(intent: Intent): RefreshLinkTarget? {
            val downloadId = intent.getIntExtra(EXTRA_DOWNLOAD_ID, -1).takeIf { it != -1 } ?: return null
            return RefreshLinkTarget(
                downloadId = downloadId,
                filename = intent.getStringExtra(EXTRA_FILENAME).orEmpty(),
                originalUrl = intent.getStringExtra(EXTRA_ORIGINAL_URL).orEmpty(),
                originalReferer = intent.getStringExtra(EXTRA_ORIGINAL_REFERER).orEmpty(),
                pageUrl = intent.getStringExtra(EXTRA_PAGE_URL).orEmpty()
            )
        }

        private fun domainOf(url: String): String? = url.toHttpUrlOrNull()?.host?.let(::registeredDomain)
    }
}

class RefreshLinkSession(val target: RefreshLinkTarget, val previousTabIndex: Int)
