package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

internal data class TorrentTrackerListRefresh(val isRunning: Boolean = false, val hasFailed: Boolean = false, val finishedAt: Long = 0L)

internal object TorrentTrackerList {

    private const val MAX_TRACKERS = 500
    private const val MAX_BYTES = 1024L * 1024L
    private const val TIMEOUT_SECONDS = 30L
    private val LIFETIME_MS = TimeUnit.DAYS.toMillis(1)

    private val lock = Mutex()
    private val _lastRefresh = MutableStateFlow(TorrentTrackerListRefresh())
    val lastRefresh: StateFlow<TorrentTrackerListRefresh> = _lastRefresh.asStateFlow()

    private val client: OkHttpClient by lazy {
        ClintDownloadManager.transferClient.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
    }

    fun trackers(context: Context): List<String> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return if (isUsed(prefs)) TorrentTrackers.parse(prefs[DownloadSettingsKeys.TORRENT_LOADED_TRACKERS]) else emptyList()
    }

    fun isValidUrl(text: String): Boolean = text.isBlank() || text.toHttpUrlOrNull() != null

    fun useUrl(context: Context, text: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val url = text.toHttpUrlOrNull()?.toString() ?: DownloadSettingsKeys.TORRENT_LIST_URL.default
        if (url != prefs[DownloadSettingsKeys.TORRENT_LIST_URL]) {
            prefs[DownloadSettingsKeys.TORRENT_LIST_URL] = url
            store(prefs, emptyList(), updatedAt = 0L)
        }
        refresh(context, force = true)
    }

    fun refresh(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        ClintDownloadManager.applicationScope.launch {
            lock.withLock {
                val prefs = PreferenceManager.getDefaultSharedPreferences(app)
                if (isUsed(prefs) && (force || isDue(prefs)) && !TorrentNetwork.lacksVpn(app)) update(app, prefs)
            }
        }
    }

    private fun update(context: Context, prefs: SharedPreferences) {
        _lastRefresh.value = TorrentTrackerListRefresh(isRunning = true)
        val url = prefs[DownloadSettingsKeys.TORRENT_LIST_URL]
        val hasFailed = try {
            val trackers = download(context, url)
            if (url == prefs[DownloadSettingsKeys.TORRENT_LIST_URL]) store(prefs, trackers, System.currentTimeMillis())
            false
        } catch (_: IOException) {
            true
        }
        _lastRefresh.value = TorrentTrackerListRefresh(hasFailed = hasFailed, finishedAt = System.currentTimeMillis())
    }

    private fun download(context: Context, url: String): List<String> =
        TorrentRoute.current(context).client(client, context).newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val source = response.body.source()
            source.request(MAX_BYTES)
            val text = source.buffer.readUtf8(minOf(source.buffer.size, MAX_BYTES))
            TorrentTrackers.parse(text).take(MAX_TRACKERS).ifEmpty { throw IOException("No trackers in the list") }
        }

    private fun store(prefs: SharedPreferences, trackers: List<String>, updatedAt: Long) {
        prefs[DownloadSettingsKeys.TORRENT_LOADED_TRACKERS] = trackers.joinToString("\n")
        prefs[DownloadSettingsKeys.TORRENT_LIST_UPDATED_AT] = updatedAt
    }

    private fun isUsed(prefs: SharedPreferences): Boolean =
        prefs[DownloadSettingsKeys.TORRENT_ADD_TRACKERS] && prefs[DownloadSettingsKeys.TORRENT_LOAD_LIST]

    private fun isDue(prefs: SharedPreferences): Boolean =
        System.currentTimeMillis() - prefs[DownloadSettingsKeys.TORRENT_LIST_UPDATED_AT] !in 0L until LIFETIME_MS
}
