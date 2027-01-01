package com.jhaiian.clint.downloads.torrent.feeds

import android.util.Xml
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.util.Locale

internal object TorrentFeedParser {

    private const val MAX_ITEMS = 1000
    private const val RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed"
    private val ROOTS = setOf("rss", "feed", "rdf")
    private val ITEMS = setOf("item", "entry")

    fun parse(bytes: ByteArray, charset: String?, url: String): TorrentFeedPage? {
        val base = url.toHttpUrlOrNull()
        val items = mutableListOf<TorrentFeedItem>()
        val text = StringBuilder()
        var title = ""
        var draft: TorrentFeedDraft? = null
        var isFeed = false
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            parser.setFeature(RELAXED, true)
            parser.setInput(ByteArrayInputStream(bytes), charset)
            while (items.size < MAX_ITEMS) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> {
                        val name = localName(parser)
                        if (!isFeed && name !in ROOTS) return null
                        isFeed = true
                        if (name in ITEMS) draft = TorrentFeedDraft() else draft?.open(name, parser)
                        text.setLength(0)
                    }
                    XmlPullParser.TEXT -> text.append(parser.text)
                    XmlPullParser.END_TAG -> {
                        val name = localName(parser)
                        val value = text.toString().trim()
                        when {
                            name in ITEMS -> {
                                draft?.build(base)?.let(items::add)
                                draft = null
                            }
                            draft != null -> draft.close(name, value)
                            name == "title" && title.isEmpty() -> title = value
                        }
                        text.setLength(0)
                    }
                    XmlPullParser.END_DOCUMENT -> break
                }
            }
        } catch (_: Exception) {
            if (items.isEmpty()) return null
        }
        return if (isFeed) TorrentFeedPage(title, items.distinctBy { it.key }) else null
    }

    private fun localName(parser: XmlPullParser): String = parser.name.substringAfterLast(':').lowercase(Locale.ROOT)
}

private class TorrentFeedDraft {

    private var title = ""
    private var page = ""
    private var enclosure = ""
    private var magnet = ""
    private var id = ""
    private var infoHash = ""
    private var publishedAt = 0L
    private var sizeBytes = -1L

    fun open(name: String, parser: XmlPullParser) {
        fun attribute(key: String): String = parser.getAttributeValue(null, key).orEmpty().trim()
        when (name) {
            "enclosure" -> addEnclosure(attribute("url"), attribute("type"), attribute("length"))
            "link" -> {
                val address = attribute("href")
                if (attribute("rel") == "enclosure") addEnclosure(address, attribute("type"), attribute("length"))
                else if (page.isEmpty()) page = address
            }
            "attr" -> close(attribute("name").lowercase(Locale.ROOT), attribute("value"))
        }
    }

    fun close(name: String, value: String) {
        if (value.isEmpty()) return
        if (magnet.isEmpty()) magnet = TorrentLinks.findMagnet(value.replace("&amp;", "&"))?.link.orEmpty()
        when (name) {
            "title" -> if (title.isEmpty()) title = value
            "link" -> if (page.isEmpty()) page = value
            "guid", "id" -> if (id.isEmpty()) id = value
            "infohash" -> if (HASH.matches(value)) infoHash = value.lowercase(Locale.ROOT)
            "pubdate", "published", "updated", "date" -> if (publishedAt == 0L) publishedAt = dateOf(value)
            "contentlength", "size" -> if (sizeBytes <= 0L) sizeBytes = sizeOf(value)
        }
    }

    fun build(base: HttpUrl?): TorrentFeedItem? {
        val link = magnet.ifEmpty {
            val address = enclosure.ifEmpty { page }
            if (address.isEmpty()) "" else base?.resolve(address)?.toString() ?: address
        }
        if (link.isEmpty()) return null
        val linked = TorrentLinks.findMagnet(magnet)
        val hash = linked?.infoHash ?: infoHash
        return TorrentFeedItem(
            key = hash.ifEmpty { id.ifEmpty { link } },
            title = title.ifEmpty { linked?.name ?: link },
            link = link,
            infoHash = hash,
            sizeBytes = sizeBytes,
            publishedAt = publishedAt
        )
    }

    private fun addEnclosure(address: String, type: String, length: String) {
        if (enclosure.isNotEmpty() || MEDIA_TYPES.any { type.startsWith(it, ignoreCase = true) }) return
        enclosure = address
        if (sizeBytes <= 0L) sizeBytes = length.toLongOrNull() ?: -1L
        if (magnet.isEmpty()) magnet = TorrentLinks.findMagnet(address)?.link.orEmpty()
    }

    private fun dateOf(text: String): Long =
        runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: DATE_PATTERNS.firstNotNullOfOrNull { SimpleDateFormat(it, Locale.US).parse(text, ParsePosition(0))?.time }
            ?: 0L

    private fun sizeOf(text: String): Long {
        text.toLongOrNull()?.let { return it }
        val (amount, unit) = SIZE.find(text)?.destructured ?: return -1L
        val power = SIZE_UNITS.indexOf(unit.lowercase(Locale.ROOT)) + 1
        return (amount.toDouble() * (1L shl (10 * power))).toLong()
    }

    private companion object {
        val HASH = Regex("[0-9a-fA-F]{40}")
        val SIZE = Regex("(\\d+(?:\\.\\d+)?)\\s*([KMGT])i?B", RegexOption.IGNORE_CASE)
        val SIZE_UNITS = listOf("k", "m", "g", "t")
        val MEDIA_TYPES = listOf("image/", "audio/", "video/")
        val DATE_PATTERNS = listOf("EEE, d MMM yyyy HH:mm:ss z", "EEE, d MMM yyyy HH:mm z", "d MMM yyyy HH:mm:ss z", "yyyy-MM-dd HH:mm:ss")
    }
}
