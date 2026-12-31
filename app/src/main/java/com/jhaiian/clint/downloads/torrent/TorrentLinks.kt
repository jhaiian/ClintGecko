package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import androidx.preference.PreferenceManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import java.util.Locale

internal class TorrentMagnet(val link: String, val infoHash: String, val name: String)

internal object TorrentLinks {

    const val MIME_TYPE = "application/x-bittorrent"
    private const val FILE_EXTENSION = ".torrent"
    private const val SCHEME = "magnet:"
    private const val V1_TOPIC = "urn:btih:"
    private const val V2_TOPIC = "urn:btmh:1220"
    private const val HASH_LENGTH = 40
    private const val V2_HASH_LENGTH = 64
    private const val BASE32_HASH_LENGTH = 32
    private const val BASE32_ALPHABET = "abcdefghijklmnopqrstuvwxyz234567"
    private val MAGNET_IN_TEXT = Regex("magnet:\\?[^\\s\"<>]+", RegexOption.IGNORE_CASE)

    fun isMagnet(link: String): Boolean = link.trimStart().startsWith(SCHEME, ignoreCase = true)

    fun isTorrentFile(filename: String, mimeType: String? = null): Boolean =
        mimeType?.substringBefore(';')?.trim().equals(MIME_TYPE, ignoreCase = true) ||
            filename.endsWith(FILE_EXTENSION, ignoreCase = true)

    fun opensInClint(context: Context): Boolean =
        TorrentEngine.isSupported && PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_OPEN_IN_CLINT]

    fun findMagnet(text: String): TorrentMagnet? {
        val link = MAGNET_IN_TEXT.find(text)?.value ?: return null
        val parameters = link.substringAfter('?').split('&').map { parameter ->
            val key = parameter.substringBefore('=').substringBefore('.').lowercase(Locale.ROOT)
            key to Uri.decode(parameter.substringAfter('=', "").replace('+', ' '))
        }
        val topics = parameters.filter { it.first == "xt" }.map { it.second.lowercase(Locale.ROOT) }
        val infoHash = topics.firstNotNullOfOrNull(::v2Hash) ?: topics.firstNotNullOfOrNull(::v1Hash) ?: return null
        val name = parameters.firstOrNull { it.first == "dn" }?.second.orEmpty()
        return TorrentMagnet(link, infoHash, name.ifBlank { infoHash })
    }

    private fun v2Hash(topic: String): String? =
        topic.takeIf { it.startsWith(V2_TOPIC) }
            ?.removePrefix(V2_TOPIC)
            ?.takeIf { it.length == V2_HASH_LENGTH && isHex(it) }
            ?.take(HASH_LENGTH)

    private fun v1Hash(topic: String): String? {
        if (!topic.startsWith(V1_TOPIC)) return null
        val hash = topic.removePrefix(V1_TOPIC)
        return when (hash.length) {
            HASH_LENGTH -> hash.takeIf(::isHex)
            BASE32_HASH_LENGTH -> fromBase32(hash)
            else -> null
        }
    }

    private fun isHex(text: String): Boolean = text.all { it in '0'..'9' || it in 'a'..'f' }

    private fun fromBase32(text: String): String? {
        val values = text.map { BASE32_ALPHABET.indexOf(it) }
        if (values.any { it < 0 }) return null
        return values.joinToString("") { it.toString(2).padStart(5, '0') }
            .chunked(4)
            .joinToString("") { it.toInt(2).toString(16) }
    }
}
