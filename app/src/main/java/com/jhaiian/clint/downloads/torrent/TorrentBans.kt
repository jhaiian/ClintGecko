package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

internal class TorrentPeerAddress private constructor(val host: String, val port: Int) {

    companion object {
        private val PORTS = 1..65_535

        fun parse(text: String): TorrentPeerAddress? {
            val entry = text.trim()
            val host = entry.substringBeforeLast(':', "")
            val port = entry.substringAfterLast(':').toIntOrNull()?.takeIf { it in PORTS } ?: return null
            val isValid =
                if (host.startsWith('[') && host.endsWith(']')) TorrentIpText.ipv6(host.trim('[', ']')) != null
                else TorrentIpText.ipv4(host) != TorrentIpText.INVALID
            return if (isValid) TorrentPeerAddress(host.trim('[', ']'), port) else null
        }
    }
}

internal object TorrentBans {

    private val SEPARATORS = Regex("[\\n,]+")

    fun list(context: Context): List<String> =
        parse(PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_BANNED_PEERS])

    @Synchronized
    fun save(context: Context, entries: List<String>) {
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_BANNED_PEERS] = entries.joinToString("\n")
        TorrentEngine.refreshPeerFilter()
    }

    @Synchronized
    fun add(context: Context, address: String) = save(context, (list(context) + address).distinct())

    fun parse(text: String): List<String> = text.split(SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun firstInvalid(text: String): String? {
        val checker = TorrentIpRanges.Builder()
        return parse(text).firstOrNull { !checker.addRange(it) }
    }

    fun ranges(entries: Collection<String>): TorrentIpRanges =
        TorrentIpRanges.Builder().apply { entries.forEach { addRange(it) } }.build()
}
