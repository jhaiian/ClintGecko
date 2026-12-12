package com.jhaiian.clint.grabber

import android.net.Uri
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.util.Locale

internal object GrabberLinkParser {

    private val PAGE_EXTENSIONS = setOf(
        "htm", "html", "xhtml", "shtml", "php", "asp", "aspx", "jsp", "jspx", "cfm", "cgi", "do", "action"
    )
    private val tagRegex = Regex(
        "<(a|area|img|video|audio|source|track|iframe|frame|embed|object|link|meta)\\b([^>]*)>",
        RegexOption.IGNORE_CASE
    )
    private val attributeRegex = Regex(
        "([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))"
    )
    private val cssUrlRegex = Regex("url\\(\\s*['\"]?([^'\")]+)['\"]?\\s*\\)", RegexOption.IGNORE_CASE)
    private val baseRegex = Regex("<base\\b[^>]*?href\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE)
    private val srcSetSplit = Regex(",\\s+")

    fun parseSnapshot(raw: String?): GrabberPageSnapshot? {
        val json = raw?.takeIf { it.isNotBlank() && it != "null" }
            ?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        val array = json.optJSONArray("l") ?: return null
        val links = ArrayList<GrabberRawLink>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONArray(index) ?: continue
            links += GrabberRawLink(item.optString(0), item.optString(1))
        }
        return GrabberPageSnapshot(json.optString("u"), json.optString("t"), links)
    }

    fun parseHtml(html: String, pageUrl: HttpUrl): List<GrabberRawLink> {
        val base = baseRegex.find(html)
            ?.let { match -> match.groupValues[1].ifEmpty { match.groupValues[2] } }
            ?.let { pageUrl.resolve(decodeEntities(it)) }
            ?: pageUrl
        val out = ArrayList<GrabberRawLink>()
        for (match in tagRegex.findAll(html)) {
            collect(match.groupValues[1].lowercase(Locale.ROOT), readAttributes(match.groupValues[2]), base, out)
        }
        return out
    }

    fun fileOf(raw: GrabberRawLink): GrabberLink? {
        val url = raw.url.toHttpUrlOrNull() ?: return null
        val segment = url.pathSegments.lastOrNull().orEmpty()
        val extension = segment.substringAfterLast('.', "").lowercase(Locale.ROOT)
            .takeIf { it.length in 1..8 && it.all { char -> char.isLetterOrDigit() } }
            .orEmpty()
        val hint = when (raw.kind) {
            GrabberKind.IMAGE -> GrabberFileType.IMAGE
            GrabberKind.VIDEO -> GrabberFileType.VIDEO
            GrabberKind.AUDIO -> GrabberFileType.AUDIO
            GrabberKind.SUBTITLE -> GrabberFileType.SUBTITLE
            else -> null
        }
        val isFile = hint != null || raw.kind == GrabberKind.MEDIA ||
            (extension.isNotEmpty() && extension !in PAGE_EXTENSIONS)
        if (!isFile) return null
        return GrabberLink(
            url = raw.url,
            name = segment.ifBlank { url.host },
            extension = extension,
            hint = hint,
            host = url.host,
            location = url.host + Uri.decode(url.encodedPath)
        )
    }

    fun isPageRef(raw: GrabberRawLink): Boolean =
        (raw.kind == GrabberKind.LINK || raw.kind == GrabberKind.FRAME) && fileOf(raw) == null

    fun pageKey(url: HttpUrl): String = url.newBuilder().fragment(null).build().toString()

    fun sameSite(a: HttpUrl, b: HttpUrl): Boolean = a.host.removePrefix("www.") == b.host.removePrefix("www.")

    private fun collect(tag: String, attrs: Map<String, String>, base: HttpUrl, out: MutableList<GrabberRawLink>) {
        fun add(raw: String?, kind: String) {
            resolve(raw, base)?.let { out += GrabberRawLink(it, kind) }
        }
        fun addSrcSet(raw: String?) {
            if (raw.isNullOrBlank() || raw.trimStart().startsWith("data:")) return
            raw.split(srcSetSplit).forEach { add(it.trim().substringBefore(' '), GrabberKind.IMAGE) }
        }
        when (tag) {
            "a", "area" -> add(attrs["href"], GrabberKind.LINK)
            "img" -> {
                add(attrs["src"], GrabberKind.IMAGE)
                add(attrs["data-src"], GrabberKind.IMAGE)
                add(attrs["data-original"], GrabberKind.IMAGE)
                add(attrs["data-lazy-src"], GrabberKind.IMAGE)
                addSrcSet(attrs["srcset"])
                addSrcSet(attrs["data-srcset"])
            }
            "video" -> {
                add(attrs["src"], GrabberKind.VIDEO)
                add(attrs["poster"], GrabberKind.IMAGE)
            }
            "audio" -> add(attrs["src"], GrabberKind.AUDIO)
            "source" -> {
                val type = attrs["type"].orEmpty().lowercase(Locale.ROOT)
                val kind = when {
                    type.startsWith("video/") -> GrabberKind.VIDEO
                    type.startsWith("audio/") -> GrabberKind.AUDIO
                    type.startsWith("image/") -> GrabberKind.IMAGE
                    else -> GrabberKind.MEDIA
                }
                add(attrs["src"], kind)
                addSrcSet(attrs["srcset"])
            }
            "track" -> add(attrs["src"], GrabberKind.SUBTITLE)
            "iframe", "frame" -> add(attrs["src"], GrabberKind.FRAME)
            "embed" -> add(attrs["src"], GrabberKind.MEDIA)
            "object" -> add(attrs["data"], GrabberKind.MEDIA)
            "link" -> {
                val rel = attrs["rel"].orEmpty().lowercase(Locale.ROOT)
                if ("icon" in rel || "image_src" in rel) add(attrs["href"], GrabberKind.IMAGE)
            }
            "meta" -> {
                val key = (attrs["property"] ?: attrs["name"]).orEmpty().lowercase(Locale.ROOT)
                when {
                    key.startsWith("og:image") || key.startsWith("twitter:image") -> add(attrs["content"], GrabberKind.IMAGE)
                    key.startsWith("og:video") || key.startsWith("twitter:player:stream") -> add(attrs["content"], GrabberKind.VIDEO)
                    key.startsWith("og:audio") -> add(attrs["content"], GrabberKind.AUDIO)
                }
            }
        }
        attrs["style"]?.let { style ->
            cssUrlRegex.findAll(style).forEach { add(it.groupValues[1], GrabberKind.IMAGE) }
        }
    }

    private fun readAttributes(raw: String): Map<String, String> {
        val out = HashMap<String, String>()
        for (match in attributeRegex.findAll(raw)) {
            val value = match.groupValues[2].ifEmpty { match.groupValues[3].ifEmpty { match.groupValues[4] } }
            out.putIfAbsent(match.groupValues[1].lowercase(Locale.ROOT), decodeEntities(value))
        }
        return out
    }

    private fun resolve(raw: String?, base: HttpUrl): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty() || value.startsWith("#")) return null
        val resolved = base.resolve(value) ?: return null
        return resolved.newBuilder().fragment(null).build().toString()
    }

    private fun decodeEntities(value: String): String =
        if ('&' !in value) value
        else value.replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&#x2F;", "/").replace("&#47;", "/")
            .replace("&amp;", "&")
}
