package com.jhaiian.clint.lucky

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.mediacapture.DetectedMedia
import com.jhaiian.clint.mediacapture.download.StreamRequestHeaders
import com.jhaiian.clint.mediacapture.resolveMediaPreviewUserAgent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

object LuckyHandoff {
    const val RELEASES_URL = "https://github.com/jhaiian/Lucky/releases/latest"

    private val PACKAGES = listOf("com.jhaiian.lucky", "com.jhaiian.lucky.debug")

    private const val EXTRA_TITLE = "com.jhaiian.lucky.extra.TITLE"
    private const val EXTRA_USER_AGENT = "com.jhaiian.lucky.extra.USER_AGENT"
    private const val EXTRA_REFERER = "com.jhaiian.lucky.extra.REFERER"
    private const val EXTRA_HEADERS = "com.jhaiian.lucky.extra.HEADERS"
    private const val EXTRA_POSITION = "com.jhaiian.lucky.extra.POSITION"
    private const val EXTRA_SOURCE = "com.jhaiian.lucky.extra.SOURCE"

    private const val MIME_HLS = "application/vnd.apple.mpegurl"
    private const val MIME_DASH = "application/dash+xml"
    private const val MIME_VIDEO = "video/*"

    private val SKIPPED_HEADERS = setOf(
        "user-agent", "referer", "range", "if-range", "host", "content-length", "connection",
        "accept-encoding", "if-modified-since", "if-none-match", "transfer-encoding", "upgrade"
    )
    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "3gp", "3g2", "avi", "flv", "wmv", "mpg", "mpeg", "ts", "m2ts", "mts", "ogv"
    )
    private val MANIFEST_EXTENSIONS = setOf("m3u8", "mpd")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun installedPackage(context: Context): String? = PACKAGES.firstOrNull { isInstalled(context, it) }

    fun isVideoLink(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return false
        val extension = extensionOf(uri)
        return extension in VIDEO_EXTENSIONS || extension in MANIFEST_EXTENSIONS
    }

    fun playStream(
        context: Context,
        url: String,
        title: String?,
        userAgent: String,
        referer: String,
        cookies: String = "",
        headers: Map<String, String> = emptyMap(),
        mimeType: String? = null,
        positionMs: Long = 0L
    ) {
        val target = installedPackage(context)
        if (target == null) {
            LuckyPromptActivity.show(context, LuckyPromptActivity.REASON_INSTALL)
            return
        }
        scope.launch {
            val built = withContext(Dispatchers.IO) {
                runCatching { StreamRequestHeaders.buildMap(url, referer, cookies, userAgent, headers) }.getOrDefault(emptyMap())
            }
            val agent = built.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value ?: userAgent
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(url), streamMime(url, mimeType))
                setPackage(target)
                putExtra(EXTRA_SOURCE, context.packageName)
                title?.takeIf { it.isNotBlank() }?.let {
                    putExtra(EXTRA_TITLE, it)
                    putExtra(Intent.EXTRA_TITLE, it)
                }
                if (agent.isNotBlank()) putExtra(EXTRA_USER_AGENT, agent)
                if (referer.isNotBlank()) putExtra(EXTRA_REFERER, referer)
                headerBlock(built)?.let { putExtra(EXTRA_HEADERS, it) }
                if (positionMs > 0L) putExtra(EXTRA_POSITION, positionMs)
            }
            startLucky(context, intent)
        }
    }

    fun playMedia(context: Context, media: DetectedMedia, audio: DetectedMedia? = null, title: String? = null, positionMs: Long = 0L) {
        val format = media.format.uppercase(Locale.ROOT)
        val url = when {
            format == "DASH" -> media.groupUrl ?: media.url
            format == "HLS" && ((audio != null && audio.url != media.url) || media.hasAudio == false) -> media.groupUrl ?: media.url
            else -> media.url
        }
        val mime = when (format) {
            "HLS" -> MIME_HLS
            "DASH" -> MIME_DASH
            else -> media.mimeType
        }
        val fallbackAgent = runCatching { ClintGecko.defaultUserAgent() }.getOrNull().orEmpty()
        playStream(
            context = context,
            url = url,
            title = title ?: media.label,
            userAgent = resolveMediaPreviewUserAgent(media, fallbackAgent),
            referer = media.pageUrl,
            headers = media.requestHeaders,
            mimeType = mime,
            positionMs = positionMs
        )
    }

    fun playFile(context: Context, uri: Uri, title: String?, mimeType: String?) {
        val target = installedPackage(context)
        if (target == null) {
            LuckyPromptActivity.show(context, LuckyPromptActivity.REASON_INSTALL)
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType?.takeIf { it.startsWith("video/") } ?: MIME_VIDEO)
            setPackage(target)
            clipData = ClipData.newRawUri(title.orEmpty(), uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(EXTRA_SOURCE, context.packageName)
            title?.takeIf { it.isNotBlank() }?.let {
                putExtra(EXTRA_TITLE, it)
                putExtra(Intent.EXTRA_TITLE, it)
            }
        }
        startLucky(context, intent)
    }

    private fun startLucky(context: Context, intent: Intent) {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            LuckyPromptActivity.show(context, LuckyPromptActivity.REASON_UPDATE)
            return
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            LuckyPromptActivity.show(context, LuckyPromptActivity.REASON_UPDATE)
        } catch (_: SecurityException) {
            LuckyPromptActivity.show(context, LuckyPromptActivity.REASON_UPDATE)
        }
    }

    private fun headerBlock(headers: Map<String, String>): String? {
        val block = headers.entries
            .filter { (name, value) ->
                name.isNotBlank() && value.isNotBlank() && name.lowercase(Locale.ROOT) !in SKIPPED_HEADERS &&
                    !name.contains(':') && !name.contains('\n') && !value.contains('\n') && !value.contains('\r')
            }
            .joinToString("\n") { (name, value) -> "${name.trim()}: ${value.trim()}" }
        return block.ifBlank { null }
    }

    private fun streamMime(url: String, mimeType: String?): String {
        val lower = mimeType?.lowercase(Locale.ROOT).orEmpty()
        val extension = runCatching { extensionOf(Uri.parse(url)) }.getOrDefault("")
        return when {
            lower.contains("mpegurl") || extension == "m3u8" -> MIME_HLS
            lower.contains("dash") || extension == "mpd" -> MIME_DASH
            lower.startsWith("video/") -> lower
            else -> MIME_VIDEO
        }
    }

    private fun extensionOf(uri: Uri): String =
        (uri.path ?: "").substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.ROOT)

    private fun isInstalled(context: Context, packageName: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
