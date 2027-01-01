package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.preference.PreferenceManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal object TorrentFolderWatcher {

    private const val WORK_NAME = "torrent_folder_check"
    private const val CHECK_INTERVAL_MINUTES = 15L
    private const val SETTLE_MS = 1_000L
    private const val TORRENT_SUFFIX = ".torrent"
    private val COLUMNS =
        arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)

    private val lock = Mutex()
    private var observing: Job? = null
    private val _isUnavailable = MutableStateFlow(false)
    val isUnavailable: StateFlow<Boolean> = _isUnavailable.asStateFlow()

    fun folder(context: Context): Uri? =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_WATCH_FOLDER]
            .takeIf { it.isNotEmpty() }?.let(Uri::parse)

    fun watch(context: Context, folder: Uri) = change(context) {
        it.putString(DownloadSettingsKeys.TORRENT_WATCH_FOLDER.key, folder.toString())
            .putBoolean(DownloadSettingsKeys.TORRENT_WATCH_ENABLED.key, true)
            .remove(DownloadSettingsKeys.PREF_TORRENT_WATCH_SEEN)
    }

    fun stop(context: Context) = change(context) { it.putBoolean(DownloadSettingsKeys.TORRENT_WATCH_ENABLED.key, false) }

    private fun change(context: Context, edit: (SharedPreferences.Editor) -> SharedPreferences.Editor) {
        val app = context.applicationContext
        ClintDownloadManager.applicationScope.launch {
            ClintDownloadManager.init(app).join()
            lock.withLock { edit(PreferenceManager.getDefaultSharedPreferences(app).edit()).apply() }
            start(app)
        }
    }

    @Synchronized
    fun start(context: Context) {
        val app = context.applicationContext
        observing?.cancel()
        val folder = activeFolder(app)
        if (folder == null) {
            observing = null
            _isUnavailable.value = false
            WorkManager.getInstance(app).cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<TorrentFolderWorker>(CHECK_INTERVAL_MINUTES, TimeUnit.MINUTES).build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        observing = ClintDownloadManager.applicationScope.launch { observe(app, folder) }
    }

    suspend fun check(context: Context) {
        val folder = activeFolder(context) ?: return
        withContext(Dispatchers.IO) { scan(context, folder) }
        start(context)
    }

    private fun activeFolder(context: Context): Uri? {
        val isEnabled = PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_WATCH_ENABLED]
        return if (isEnabled && TorrentEngine.isSupported) folder(context) else null
    }

    private suspend fun observe(context: Context, folder: Uri) {
        val changes = Channel<Unit>(Channel.CONFLATED)
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                changes.trySend(Unit)
            }
        }
        while (scan(context, folder, observer) { changes.receive() }) delay(SETTLE_MS)
    }

    private suspend fun scan(
        context: Context,
        folder: Uri,
        observer: ContentObserver? = null,
        awaitChange: suspend () -> Unit = {}
    ): Boolean {
        val client = runCatching { context.contentResolver.acquireUnstableContentProviderClient(folder) }.getOrNull()
        client?.use {
            val cursor = runCatching {
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
                client.query(children, COLUMNS, null, null, null)
            }.getOrNull()
            cursor?.use {
                _isUnavailable.value = false
                if (observer != null) cursor.registerContentObserver(observer)
                addNew(context, folder, cursor)
                awaitChange()
                return true
            }
        }
        _isUnavailable.value = true
        return false
    }

    private suspend fun addNew(context: Context, folder: Uri, cursor: Cursor) {
        lock.withLock { addNewLocked(context, folder, cursor) }
    }

    private suspend fun addNewLocked(context: Context, folder: Uri, cursor: Cursor) {
        if (activeFolder(context) != folder) return
        val files = runCatching { torrentFiles(folder, cursor) }.getOrNull() ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val seen = prefs.getStringSet(DownloadSettingsKeys.PREF_TORRENT_WATCH_SEEN, null)
        if (seen == null) {
            prefs.edit().putStringSet(DownloadSettingsKeys.PREF_TORRENT_WATCH_SEEN, files.keys.toSet()).apply()
            return
        }
        val handled = seen.filterTo(mutableSetOf<String>()) { it in files }
        val added = mutableSetOf<String>()
        for ((key, uri) in files) {
            if (key in seen) continue
            val metadata = try {
                TorrentOriginReader.read(context, TorrentOrigin.Document(uri)) {}
            } catch (_: TorrentException) {
                continue
            }
            handled += key
            prefs.edit().putStringSet(DownloadSettingsKeys.PREF_TORRENT_WATCH_SEEN, handled.toSet()).apply()
            val request = TorrentAutoAdd.requestFor(context, metadata)
            val infoHash = request.source.infoHash
            if (added.add(infoHash) && !TorrentAutoAdd.isListed(infoHash)) {
                TorrentAutoAdd.enqueue(context, request, ActiveProfile.id(context))
            }
        }
    }

    private fun torrentFiles(folder: Uri, cursor: Cursor): Map<String, Uri>? {
        if (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING)) return null
        val files = LinkedHashMap<String, Uri>()
        while (cursor.moveToNext()) {
            val id = cursor.getString(0) ?: continue
            val name = cursor.getString(1) ?: continue
            if (name.startsWith(".") || !name.endsWith(TORRENT_SUFFIX, ignoreCase = true)) continue
            files["$id|${cursor.getLong(2)}|${cursor.getLong(3)}"] = DocumentsContract.buildDocumentUriUsingTree(folder, id)
        }
        return files
    }
}

class TorrentFolderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        ClintDownloadManager.init(applicationContext).join()
        TorrentFolderWatcher.check(applicationContext)
        return Result.success()
    }
}
