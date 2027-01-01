package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import okhttp3.HttpUrl

internal data class TorrentProxy(val host: String, val port: Int, val username: String, val password: String) {

    val address: String get() = if (':' in host) "[$host]:$port" else "$host:$port"

    companion object {
        val PORTS = 1..65_535

        fun active(context: Context): TorrentProxy? =
            if (PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_PROXY_ENABLED]) saved(context) else null

        fun saved(context: Context): TorrentProxy? {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val host = prefs[DownloadSettingsKeys.TORRENT_PROXY_HOST].ifEmpty { return null }
            return TorrentProxy(
                host,
                prefs[DownloadSettingsKeys.TORRENT_PROXY_PORT],
                prefs[DownloadSettingsKeys.TORRENT_PROXY_USERNAME],
                prefs[DownloadSettingsKeys.TORRENT_PROXY_PASSWORD]
            )
        }

        fun save(context: Context, proxy: TorrentProxy) = PreferenceManager.getDefaultSharedPreferences(context).edit {
            putString(DownloadSettingsKeys.TORRENT_PROXY_HOST.key, proxy.host)
            putInt(DownloadSettingsKeys.TORRENT_PROXY_PORT.key, proxy.port)
            putString(DownloadSettingsKeys.TORRENT_PROXY_USERNAME.key, proxy.username)
            putString(DownloadSettingsKeys.TORRENT_PROXY_PASSWORD.key, proxy.password)
        }

        fun hostOf(text: String): String? =
            runCatching { HttpUrl.Builder().scheme("http").host(text.trim()).build().host }.getOrNull()?.ifEmpty { null }
    }
}
