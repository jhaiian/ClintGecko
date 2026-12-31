package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

internal object TorrentTrackers {

    private val SCHEMES = listOf("udp://", "http://", "https://")
    private val SEPARATORS = Regex("[\\s,]+")

    val DEFAULTS = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.stealth.si:80/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://open.demonii.com:1337/announce",
        "udp://open.tracker.cl:1337/announce",
        "udp://exodus.desync.com:6969/announce",
        "udp://tracker.qu.ax:6969/announce",
        "udp://tracker.theoks.net:6969/announce",
        "udp://tracker-udp.gbitt.info:80/announce",
        "udp://tracker.corpscorp.online:80/announce",
        "udp://tracker.bittor.pw:1337/announce",
        "udp://tracker.dler.org:6969/announce",
        "udp://explodie.org:6969/announce",
        "udp://tracker.ixuexi.click:6969/announce",
        "http://tracker.dler.com:6969/announce",
        "http://tracker.mywaifu.best:6969/announce",
        "http://tracker.renfei.net:8080/announce",
        "https://tracker.aburaya.live:443/announce",
        "https://1.tracker.eu.org:443/announce"
    )

    fun list(context: Context): List<String> =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_TRACKERS]
            .takeIf { it.isNotBlank() }
            ?.let(::parse)
            ?: DEFAULTS

    fun save(context: Context, trackers: List<String>) {
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_TRACKERS] =
            if (trackers == DEFAULTS) "" else trackers.joinToString("\n")
    }

    fun extras(context: Context): List<String> =
        if (!PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_ADD_TRACKERS]) emptyList()
        else (list(context) + TorrentTrackerList.trackers(context)).distinct()

    fun forTorrent(
        context: Context,
        own: List<Pair<String, Int>>,
        isPrivate: Boolean,
        source: TorrentSource? = null
    ): List<Pair<String, Int>> {
        val shared = if (isPrivate) emptyList() else extras(context)
        val further = (source?.addedTrackers.orEmpty() + shared).distinct() - own.map { (url, _) -> url }.toSet()
        val firstFreeTier = (own.maxOfOrNull { (_, tier) -> tier } ?: -1) + 1
        val removed = source?.removedTrackers.orEmpty().toSet()
        return (own + further.mapIndexed { index, url -> url to firstFreeTier + index }).filterNot { (url, _) -> url in removed }
    }

    fun parse(text: String): List<String> =
        text.split(SEPARATORS).filter(::isTracker).distinct()

    fun firstInvalid(text: String): String? =
        text.split(SEPARATORS).firstOrNull { it.isNotEmpty() && !isTracker(it) }

    private fun isTracker(url: String): Boolean =
        SCHEMES.any { url.startsWith(it, ignoreCase = true) && url.length > it.length }
}
