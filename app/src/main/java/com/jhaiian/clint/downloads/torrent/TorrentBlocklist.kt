package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.SystemClock
import android.util.AtomicFile
import androidx.documentfile.provider.DocumentFile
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
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

internal data class TorrentBlocklistLoad(val isRunning: Boolean = false, val hasFailed: Boolean = false, val finishedAt: Long = 0L)

internal class TorrentBlocklistInfo(val url: String, val fileName: String, val rangeCount: Int, val updatedAt: Long) {
    val isLoaded: Boolean get() = updatedAt > 0L
}

internal object TorrentBlocklist {

    const val NO_LIST = 0L
    private const val MAX_RANGES = 1_000_000
    private const val MAX_CHARACTERS = 128L * 1024L * 1024L
    private const val TIMEOUT_MINUTES = 5L
    private const val MAGIC_BYTES = 2
    private const val GZIP_MAGIC = 0x1F8B
    private const val ZIP_MAGIC = 0x504B
    private val LIFETIME_MS = TimeUnit.DAYS.toMillis(7)
    private val RETRY_MS = TimeUnit.HOURS.toMillis(1)

    private val lock = Mutex()
    private var triedAt = 0L
    private val _lastLoad = MutableStateFlow(TorrentBlocklistLoad())
    val lastLoad: StateFlow<TorrentBlocklistLoad> = _lastLoad.asStateFlow()

    private val client: OkHttpClient by lazy {
        ClintDownloadManager.transferClient.newBuilder().callTimeout(TIMEOUT_MINUTES, TimeUnit.MINUTES).build()
    }

    private fun file(context: Context) = File(context.noBackupFilesDir, "torrent_blocklist")

    fun isValidUrl(text: String): Boolean = text.isBlank() || text.trim().toHttpUrlOrNull() != null

    fun info(context: Context): TorrentBlocklistInfo {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return TorrentBlocklistInfo(
            url = prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_URL],
            fileName = prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_FILE],
            rangeCount = prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_COUNT],
            updatedAt = updatedAt(context, prefs)
        )
    }

    fun version(context: Context): Long {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return if (prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_ENABLED]) updatedAt(context, prefs) else NO_LIST
    }

    private fun updatedAt(context: Context, prefs: SharedPreferences): Long =
        if (file(context).exists()) prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_UPDATED_AT] else NO_LIST

    fun read(context: Context): TorrentIpRanges = try {
        DataInputStream(BufferedInputStream(AtomicFile(file(context)).openRead())).use { TorrentIpRanges.read(it) }
    } catch (_: IOException) {
        TorrentIpRanges.NONE
    }

    fun useUrl(context: Context, text: String) = change(context) { app, prefs ->
        val url = text.trim().toHttpUrlOrNull()?.toString().orEmpty()
        if (url != prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_URL]) {
            prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_URL] = url
            if (url.isNotEmpty() || prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_FILE].isEmpty()) clear(app, prefs)
        }
        if (url.isNotEmpty()) load(app, prefs) { download(app, url) }
    }

    fun useFile(context: Context, uri: Uri) = change(context) { app, prefs ->
        val isLoaded = load(app, prefs) {
            app.contentResolver.openInputStream(uri)?.use(::parse) ?: throw IOException("The file can't be opened")
        }
        if (isLoaded) {
            prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_URL] = ""
            prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_FILE] =
                runCatching { DocumentFile.fromSingleUri(app, uri)?.name }.getOrNull() ?: uri.lastPathSegment.orEmpty()
            finish(hasFailed = false)
        }
    }

    fun refresh(context: Context) = change(context) { app, prefs ->
        val url = prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_URL]
        if (url.isNotEmpty() && prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_ENABLED] && isDue(app, prefs)) {
            load(app, prefs) { download(app, url) }
        }
    }

    private fun change(context: Context, action: (Context, SharedPreferences) -> Unit) {
        val app = context.applicationContext
        ClintDownloadManager.applicationScope.launch {
            lock.withLock { action(app, PreferenceManager.getDefaultSharedPreferences(app)) }
        }
    }

    private fun isDue(context: Context, prefs: SharedPreferences): Boolean {
        val sinceTry = SystemClock.elapsedRealtime() - triedAt
        if (triedAt > 0L && sinceTry < RETRY_MS) return false
        return System.currentTimeMillis() - updatedAt(context, prefs) !in 0L until LIFETIME_MS
    }

    private fun load(context: Context, prefs: SharedPreferences, read: () -> TorrentIpRanges): Boolean {
        _lastLoad.value = TorrentBlocklistLoad(isRunning = true)
        val isLoaded = try {
            store(context, prefs, read())
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
        finish(hasFailed = !isLoaded)
        return isLoaded
    }

    private fun finish(hasFailed: Boolean) {
        _lastLoad.value = TorrentBlocklistLoad(hasFailed = hasFailed, finishedAt = System.currentTimeMillis())
    }

    private fun download(context: Context, url: String): TorrentIpRanges {
        triedAt = SystemClock.elapsedRealtime()
        if (TorrentNetwork.lacksVpn(context)) throw IOException("No VPN is connected")
        return TorrentRoute.current(context).client(client, context).newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.byteStream().use(::parse)
        }
    }

    private fun parse(stream: InputStream): TorrentIpRanges {
        val ranges = TorrentIpRanges.Builder()
        var characters = 0L
        unpack(BufferedInputStream(stream)).bufferedReader(Charsets.ISO_8859_1).forEachLine { line ->
            characters += line.length + 1
            if (characters > MAX_CHARACTERS || ranges.size > MAX_RANGES) throw IOException("The list is too long")
            ranges.addListLine(line)
        }
        if (ranges.size == 0) throw IOException("No addresses in the list")
        return ranges.build()
    }

    private fun unpack(stream: BufferedInputStream): InputStream {
        stream.mark(MAGIC_BYTES)
        val magic = (stream.read() shl 8) or stream.read()
        stream.reset()
        return when (magic) {
            GZIP_MAGIC -> GZIPInputStream(stream)
            ZIP_MAGIC -> ZipInputStream(stream).also { it.nextEntry }
            else -> stream
        }
    }

    private fun store(context: Context, prefs: SharedPreferences, ranges: TorrentIpRanges) {
        val target = AtomicFile(file(context))
        val stream = target.startWrite()
        try {
            DataOutputStream(BufferedOutputStream(stream)).apply {
                ranges.write(this)
                flush()
            }
            target.finishWrite(stream)
        } catch (e: IOException) {
            target.failWrite(stream)
            throw e
        }
        prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_COUNT] = ranges.size
        prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_UPDATED_AT] = System.currentTimeMillis()
    }

    private fun clear(context: Context, prefs: SharedPreferences) {
        AtomicFile(file(context)).delete()
        prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_FILE] = ""
        prefs[DownloadSettingsKeys.TORRENT_BLOCKLIST_UPDATED_AT] = NO_LIST
        finish(hasFailed = false)
    }
}
