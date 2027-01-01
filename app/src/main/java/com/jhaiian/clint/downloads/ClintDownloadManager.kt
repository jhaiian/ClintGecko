package com.jhaiian.clint.downloads

import android.app.NotificationManager
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import android.util.AtomicFile
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.mega.MegaPaths
import com.jhaiian.clint.downloads.mega.MegaSource
import com.jhaiian.clint.downloads.torrent.TorrentDownloadJob
import com.jhaiian.clint.downloads.torrent.TorrentFolderWatcher
import com.jhaiian.clint.downloads.torrent.TorrentIntents
import com.jhaiian.clint.downloads.torrent.TorrentMetadata
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentPieceOrder
import com.jhaiian.clint.downloads.torrent.TorrentSeeding
import com.jhaiian.clint.downloads.torrent.TorrentSource
import com.jhaiian.clint.downloads.torrent.TorrentStorage
import com.jhaiian.clint.downloads.torrent.TorrentStore
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedMonitor
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.ignoreErrors
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import android.content.SharedPreferences
import com.jhaiian.clint.mediacapture.download.STREAM_FORMAT_HLS_SUBTITLE
import com.jhaiian.clint.mediacapture.download.StreamContainerFormat
import com.jhaiian.clint.mediacapture.download.StreamDownloadJob
import com.jhaiian.clint.mediacapture.download.StreamDownloadRequest
import com.jhaiian.clint.mediacapture.download.StreamOutputNaming
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.util.PREF_MEASUREMENT_SYSTEM
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Protocol
import com.jhaiian.clint.util.get

object ClintDownloadManager {

    internal const val CHANNEL_ID = "clint_downloads"
    internal const val EVENT_CHANNEL_ID = "clint_download_events_v2"
    internal const val SEEDING_CHANNEL_ID = "clint_torrent_seeding"

    internal val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(32, 5, TimeUnit.MINUTES))
        .build()

    internal val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val transferClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(DownloadRedirects)
            .dns(DownloadDns)
            .build()
    }

    internal val rangedHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(DownloadRedirects)
            .dns(DownloadDns)
            .build()
    }

    internal val slotLock = Any()

    internal val globalSpeedLimiter = SpeedLimiter(0L)
    private var globalLimitListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private val publishLock = Any()
    private val pendingProgress = HashMap<Int, DownloadItem>()
    private val progressFlushScheduled = AtomicBoolean(false)
    private const val PROGRESS_FLUSH_MS = 250L
    private const val CONCURRENT_LIMIT_DEBOUNCE_MS = 400L
    private const val SUPERSEDE_WAIT_ATTEMPTS = 50
    private const val MAX_SCANNED_FILES = 2000

    private val launchGenerations: MutableMap<Int, Long> = ConcurrentHashMap()
    private val generationCounter = AtomicLong(0L)
    private val pendingAttempts: MutableMap<Int, DownloadItem> = ConcurrentHashMap()

    internal val lastActivityAt: MutableMap<Int, Long> = ConcurrentHashMap()

    internal fun noteActivity(id: Int) {
        val now = System.currentTimeMillis()
        val last = lastActivityAt[id]
        if (last == null || now - last >= 1000L) lastActivityAt[id] = now
    }

    internal fun requestNextAttempt(item: DownloadItem) {
        if (item.generation == 0L || isStale(item)) return
        pendingAttempts[item.id] = item
    }

    internal fun isStale(item: DownloadItem): Boolean = isStaleGeneration(item.id, item.generation)

    private fun isStaleGeneration(id: Int, generation: Long): Boolean =
        generation != 0L && launchGenerations[id] != generation

    private fun mergeOwned(current: DownloadItem, incoming: DownloadItem): DownloadItem =
        if (incoming.generation == 0L) incoming
        else incoming.copy(
            url = current.url,
            referer = current.referer,
            pageUrl = current.pageUrl,
            cookies = current.cookies,
            streamVideoUrl = current.streamVideoUrl,
            streamAudioUrl = current.streamAudioUrl,
            retryEnabled = current.retryEnabled,
            unmeteredOnly = current.unmeteredOnly,
            speedLimitBytesPerSec = current.speedLimitBytesPerSec,
            torrent = incoming.torrent?.withChoicesOf(current.torrent),
            queueOrder = current.queueOrder,
            generation = 0L
        )

    private fun currentItemLocked(id: Int): DownloadItem? =
        pendingProgress[id] ?: _downloads.value.firstOrNull { it.id == id }

    internal fun latestItem(id: Int): DownloadItem? = synchronized(publishLock) { currentItemLocked(id) }

    private fun isProgressOnly(before: DownloadItem, after: DownloadItem): Boolean =
        before.status == after.status && before.copy(
            bytesDownloaded = after.bytesDownloaded,
            totalBytes = after.totalBytes,
            speedBytesPerSec = after.speedBytesPerSec,
            partProgress = after.partProgress,
            partMap = after.partMap,
            segmentsCompleted = after.segmentsCompleted,
            segmentsTotal = after.segmentsTotal,
            streamSegDone = after.streamSegDone,
            streamSegTotal = after.streamSegTotal,
            streamSegBytes = after.streamSegBytes,
            muxProgress = after.muxProgress,
            copyProgress = after.copyProgress,
            allocationProgress = after.allocationProgress,
            activeElapsedMs = after.activeElapsedMs,
            activeStartedAt = after.activeStartedAt,
            activeConnections = after.activeConnections,
            torrent = after.torrent,
            torrentLive = after.torrentLive
        ) == after

    private fun flushProgress() {
        synchronized(publishLock) {
            progressFlushScheduled.set(false)
            if (pendingProgress.isEmpty()) return
            val batch = HashMap(pendingProgress)
            pendingProgress.clear()
            _downloads.update { list -> list.map { batch[it.id] ?: it } }
        }
    }

    private fun refreshGlobalSpeedLimit(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val amount = prefs[DownloadSettingsKeys.TOTAL_SPEED_LIMIT_AMOUNT]
        val unit = prefs[DownloadSettingsKeys.TOTAL_SPEED_LIMIT_UNIT]
        globalSpeedLimiter.updateLimit(resolveSpeedLimitBytesPerSec(context, amount, unit))
    }

    private val idCounter = AtomicInteger(1)
    @Volatile private var idSeeded = false

    private fun raiseIdFloor(maxId: Int) {
        idCounter.updateAndGet { maxOf(it, maxId + 1) }
    }

    private fun nextId(context: Context): Int {
        if (!idSeeded) {
            synchronized(idCounter) {
                if (!idSeeded) {
                    raiseIdFloor(runCatching { DownloadPersistence.maxId(context) }.getOrDefault(0))
                    idSeeded = true
                }
            }
        }
        return idCounter.getAndIncrement()
    }

    internal val activeJobs: MutableMap<Int, Job> = ConcurrentHashMap()

    internal class CallTag(val id: Int)

    internal val jobRegistry: MutableMap<Int, MutableSet<Job>> = ConcurrentHashMap()

    internal fun registerJob(id: Int, job: Job) {
        jobRegistry.getOrPut(id) { ConcurrentHashMap.newKeySet() }.add(job)
        job.invokeOnCompletion {
            jobRegistry[id]?.let { set ->
                set.remove(job)
                if (set.isEmpty()) jobRegistry.remove(id, set)
            }
        }
    }

    internal fun cancelCalls(id: Int) {
        val dispatcher = httpClient.dispatcher
        (dispatcher.runningCalls() + dispatcher.queuedCalls()).forEach { call ->
            if (call.request().tag(CallTag::class.java)?.id == id) call.cancel()
        }
    }

    internal fun isRemoved(id: Int): Boolean = id in removedIds

    internal val activeSpeedLimiters: MutableMap<Int, SpeedLimiter> = ConcurrentHashMap()

    fun resumeTimeoutPaused(context: Context) {
        val appCtx = context.applicationContext
        applicationScope.launch { DownloadLifecycle.resumeSystemPaused(appCtx) }
    }

    internal val removedIds: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    @Volatile internal var appContext: Context? = null
    private val initLock = Any()
    @Volatile private var initJob: Job? = null
    @Volatile private var initStartedAt = 0L

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloadsFlow: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    @Volatile var incognitoSource: (() -> Boolean)? = null
    private val unrecordedItems: MutableMap<Int, DownloadItem> = ConcurrentHashMap()

    private fun startedInIncognito(): Boolean = incognitoSource?.invoke() == true

    private fun startedInProfile(): String = ActiveProfile.current()

    fun removeProfileDownloads(context: Context, profileId: String) {
        downloadsFlow.value.filter { it.profileId == profileId }.forEach { remove(context, it.id, false) }
        ignoreErrors { DownloadPersistence.deleteProfile(context, profileId) }
    }

    fun reassignProfile(context: Context, profileId: String) {
        ignoreErrors { DownloadPersistence.reassignProfile(context, profileId) }
        downloadsFlow.value.filter { it.profileId == profileId }.forEach { item ->
            updateItem(item.id) { it.copy(profileId = "default") }
        }
    }

    fun recordsHistory(context: Context, isIncognito: Boolean): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return if (isIncognito) {
            prefs[DownloadSettingsKeys.HISTORY_INCOGNITO]
        } else {
            prefs[DownloadSettingsKeys.HISTORY_NORMAL]
        }
    }

    fun findItem(id: Int): DownloadItem? = downloadsFlow.value.find { it.id == id } ?: unrecordedItems[id]

    internal fun findActiveTorrent(infoHash: String, exceptId: Int? = null): DownloadItem? = downloadsFlow.value.firstOrNull {
        it.id != exceptId && it.torrent?.infoHash == infoHash && (it.status in DownloadStatus.NOT_FINISHED || it.torrent.seeding)
    }

    private fun scanCompletedFile(context: Context, item: DownloadItem) {
        val path = item.file?.absolutePath ?: run {
            val uriStr = item.contentUri ?: return
            val uri = Uri.parse(uriStr)
            if (!DocumentsContract.isDocumentUri(context, uri)) return
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return
            val parts = docId.split(":")
            if (parts.size != 2 || parts[0] != "primary") return
            File(Environment.getExternalStorageDirectory(), parts[1]).absolutePath
        }
        val scansFolders = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val paths = if (item.isTorrentFolder && !scansFolders) {
            File(path).walkTopDown().filter { it.isFile }.take(MAX_SCANNED_FILES).map { it.path }.toList().toTypedArray()
        } else {
            arrayOf(path)
        }
        ignoreErrors { MediaScannerConnection.scanFile(context, paths, null, null) }
    }

    internal fun onDownloadCompleted(context: Context, item: DownloadItem) {
        scanCompletedFile(context, item)
        DownloadNotificationHelper.showCompleteNotification(context, item)
        dropUnrecorded(context, item)
    }

    internal fun dropUnrecorded(context: Context, item: DownloadItem) {
        if (item.torrent?.seeding == true || recordsHistory(context, item.isIncognito)) return
        DownloadLog.i(item.id, "HISTORY") { "Finished download not kept in the list" }
        unrecordedItems[item.id] = item
        removedIds.add(item.id)
        _downloads.update { list -> list.filterNot { it.id == item.id } }
        DownloadLog.deleteItemLog(item.id)
        applicationScope.launch { deletePersistedDownload(item.id) }
    }

    private fun addNew(item: DownloadItem) {
        DownloadLog.section(item.id, "Download added") { DownloadLog.describe(item) }
        _downloads.update { listOf(item) + it }
    }

    internal fun publish(item: DownloadItem) {
        synchronized(publishLock) {
            if (isStale(item)) return
            val current = currentItemLocked(item.id)
            val next = DownloadLifecycle.holdStopping(if (current != null) mergeOwned(current, item) else item.copy(generation = 0L))
            if (DownloadLog.enabled) DownloadLog.observe(current, next)
            DownloadEta.observe(next)
            if (current != null && isProgressOnly(current, next)) {
                pendingProgress[item.id] = next
                if (progressFlushScheduled.compareAndSet(false, true)) {
                    applicationScope.launch {
                        kotlinx.coroutines.delay(PROGRESS_FLUSH_MS)
                        flushProgress()
                    }
                }
                return
            }
            pendingProgress.remove(item.id)
            _downloads.update { list -> list.map { if (it.id == item.id) next else it } }
        }
    }

    @Volatile private var concurrentLimitJob: Job? = null

    fun applyConcurrentLimit(context: Context) {
        val appContext = context.applicationContext
        concurrentLimitJob?.cancel()
        concurrentLimitJob = applicationScope.launch {
            kotlinx.coroutines.delay(CONCURRENT_LIMIT_DEBOUNCE_MS)
            applyConcurrentLimitNow(appContext)
        }
    }

    private fun applyConcurrentLimitNow(context: Context) {
        requeueExcess(context, torrents = false)
        requeueExcess(context, torrents = true)
        tryDequeueNext(context)
    }

    private fun requeueExcess(context: Context, torrents: Boolean) {
        val excess = activeCount(torrents) - concurrentLimit(context, torrents)
        if (excess <= 0) return
        downloadsFlow.value
            .filter {
                it.isTorrent == torrents && it.status in DownloadStatus.ON_NETWORK && !DownloadLifecycle.isStopping(it.id) &&
                    (it.resumable || it.bytesDownloaded == 0L)
            }
            .sortedWith(compareByDescending<DownloadItem> { it.queueOrder }.thenByDescending { it.id })
            .take(excess)
            .forEach { requeue(context, it) }
    }

    private fun requeue(context: Context, item: DownloadItem) {
        val id = item.id
        DownloadLog.i(id, "QUEUE") { "Moved back to the queue after the download limit changed" }
        if (item.status == DownloadStatus.DOWNLOADING) {
            DownloadLifecycle.requestRequeue(id)
            publish(item.withClockStopped().copy(status = DownloadStatus.QUEUED, speedBytesPerSec = 0L))
            cancelCalls(id)
            DownloadNotificationHelper.showQueuedNotification(context, item.copy(status = DownloadStatus.QUEUED))
            return
        }
        stopWorker(id)
        val updated = item.withClockStopped().copy(
            status = DownloadStatus.QUEUED, retryDelaySec = 0, retryAttempt = 0, speedBytesPerSec = 0L
        )
        publish(updated)
        persistLater(updated)
        DownloadNotificationHelper.showQueuedNotification(context, updated)
    }

    internal fun updateItem(id: Int, transform: (DownloadItem) -> DownloadItem) {
        synchronized(publishLock) {
            val pending = pendingProgress.remove(id)
            val before = pending ?: _downloads.value.firstOrNull { it.id == id }
            _downloads.update { list -> list.map { if (it.id == id) transform(pending ?: it) else it } }
            val after = _downloads.value.firstOrNull { it.id == id }
            after?.let(DownloadEta::observe)
            if (DownloadLog.enabled && before != null) after?.let { DownloadLog.observe(before, it) }
        }
    }

    private fun mergedForPersist(item: DownloadItem): Pair<DownloadItem, Long> = synchronized(publishLock) {
        DownloadLifecycle.holdStopping(currentItemLocked(item.id)?.let { mergeOwned(it, item) } ?: item) to DownloadPersistence.nextSequence()
    }

    internal suspend fun persistDownload(item: DownloadItem) {
        if (isStale(item)) return
        val ctx = appContext ?: return
        val (merged, sequence) = mergedForPersist(item)
        DownloadPersistence.persistDownload(ctx, merged, removedIds, sequence)
    }

    internal fun persistLater(item: DownloadItem) {
        if (isStale(item)) return
        val ctx = appContext ?: return
        val (merged, sequence) = mergedForPersist(item)
        applicationScope.launch { DownloadPersistence.persistDownload(ctx, merged, removedIds, sequence) }
    }

    internal fun checkpointProgress(
        id: Int,
        bytesDownloaded: Long,
        completedPartsMask: Long,
        partOffsets: String,
        partMap: String = "",
        generation: Long = 0L
    ) {
        if (id in removedIds || isStaleGeneration(id, generation)) return
        val ctx = appContext ?: return
        DownloadPersistence.checkpointProgress(ctx, id, bytesDownloaded, completedPartsMask, partOffsets, partMap)
    }

    private fun persistCurrent(id: Int) {
        val item = downloadsFlow.value.find { it.id == id } ?: return
        persistLater(item)
    }

    private suspend fun deletePersistedDownload(id: Int) {
        val ctx = appContext ?: return
        DownloadPersistence.deletePersistedDownload(ctx, id)
    }

    fun createNotificationChannel(context: Context) {
        DownloadNotificationHelper.createNotificationChannel(context)
    }

    fun init(context: Context): Job {
        initJob?.let { return it }
        synchronized(initLock) {
            initJob?.let { return it }
            initStartedAt = System.currentTimeMillis()
            val appCtx = context.applicationContext
            appContext = appCtx
            DownloadLog.init(appCtx)
            DownloadNotificationHelper.createNotificationChannel(appCtx)
            refreshGlobalSpeedLimit(appCtx)
            val limitListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == DownloadSettingsKeys.TOTAL_SPEED_LIMIT_AMOUNT.key || key == DownloadSettingsKeys.TOTAL_SPEED_LIMIT_UNIT.key ||
                    key == PREF_MEASUREMENT_SYSTEM
                ) refreshGlobalSpeedLimit(appCtx)
            }
            globalLimitListener = limitListener
            PreferenceManager.getDefaultSharedPreferences(appCtx).registerOnSharedPreferenceChangeListener(limitListener)
            val job = applicationScope.launch {
                deleteRetiredHttp3Data(appCtx)
                loadDownloads(appCtx)
                DownloadNetworkMonitor.register(appCtx)
                DownloadScheduleMonitor.reconcile(appCtx)
                DownloadCustomScheduleMonitor.rearmAll(appCtx)
                DownloadWifiLock.register(appCtx)
                DownloadSpeedHistory.start(applicationScope, downloadsFlow)
                tryDequeueNext(appCtx)
                TorrentSeeding.resumeAll(appCtx)
                TorrentIntents.syncAlias(appCtx)
                TorrentFeedMonitor.schedule(appCtx)
                TorrentFolderWatcher.start(appCtx)
            }
            initJob = job
            return job
        }
    }

    private fun deleteRetiredHttp3Data(context: Context) {
        File(context.noBackupFilesDir, "download_http3").deleteRecursively()
        AtomicFile(File(context.noBackupFilesDir, "download_http3_hosts")).delete()
        context.deleteSharedPreferences("clint_download_http3")
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (prefs.contains("download_http3")) prefs.edit().remove("download_http3").apply()
    }

    private suspend fun loadDownloads(context: Context) {
        val (unrecorded, kept) = DownloadPersistence.loadDownloads(context)
            .partition { it.status == DownloadStatus.COMPLETE && it.torrent?.seeding != true && !recordsHistory(context, it.isIncognito) }
        unrecorded.forEach {
            unrecordedItems[it.id] = it
            deletePersistedDownload(it.id)
        }
        raiseIdFloor(unrecorded.maxOfOrNull { it.id } ?: 0)
        val loaded = kept.map { item ->
            if (item.url == "blob:" && item.status == DownloadStatus.QUEUED) {
                val expired = item.copy(
                    status = DownloadStatus.FAILED,
                    errorMessage = context.getString(R.string.download_error_blob_expired)
                )
                DownloadPersistence.persistDownload(context, expired, removedIds)
                expired
            } else {
                item
            }
        }
        _downloads.update { current ->
            val currentIds = current.mapTo(HashSet()) { it.id }
            current + loaded.filterNot { it.id in currentIds }
        }
        val maxLoadedId = loaded.maxOfOrNull { it.id } ?: 0
        raiseIdFloor(maxLoadedId)
        idSeeded = true
        val keepIds = downloadsFlow.value.filter { it.isStream }.mapTo(HashSet()) { it.id }
        withContext(Dispatchers.IO) {
            sweepStreamWorkDirs(context, keepIds, maxLoadedId)
            sweepTempFiles(context)
            sweepTorrents(context)
        }
    }

    private fun sweepTorrents(context: Context) {
        val items = downloadsFlow.value.filter { it.isTorrent }
        val ids = items.filter { it.status != DownloadStatus.COMPLETE || it.torrent?.seeding == true }.mapTo(HashSet()) { it.id }
        TorrentStorage.sweepTempDirs(context, ids, initStartedAt)
        TorrentStore.sweep(context, items.mapNotNullTo(HashSet()) { it.torrent?.infoHash }, ids, initStartedAt)
    }

    private fun sweepTempFiles(context: Context) {
        val referenced = downloadsFlow.value.mapNotNullTo(HashSet()) { it.file?.absolutePath }
        DownloadFileHelper.tempDownloadDir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in referenced && file.lastModified() < initStartedAt) {
                ignoreErrors { file.delete() }
            }
        }
        DownloadBlobStore.sweep(context, initStartedAt)
    }

    private fun sweepStreamWorkDirs(context: Context, keepIds: Set<Int>, maxLoadedId: Int) {
        File(context.filesDir, "stream_downloads").listFiles()?.forEach { dir ->
            val id = dir.name.toIntOrNull()
            if (id == null || (id !in keepIds && id <= maxLoadedId)) ignoreErrors { dir.deleteRecursively() }
        }
    }

    internal fun concurrentLimit(context: Context, torrents: Boolean): Int {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs[if (torrents) DownloadSettingsKeys.TORRENT_CONCURRENT else DownloadSettingsKeys.CONCURRENT_DOWNLOADS]
    }

    internal fun activeCount(torrents: Boolean): Int =
        downloadsFlow.value.count { it.isTorrent == torrents && it.status in DownloadStatus.ACTIVELY_WORKING }

    fun findActiveDownloadForUrl(url: String): DownloadItem? =
        downloadsFlow.value.firstOrNull { it.url == url && it.status in DownloadStatus.NOT_FINISHED }

    internal fun tryDequeueNext(context: Context) {
        dequeueNext(context, torrents = false)
        dequeueNext(context, torrents = true)
    }

    private fun dequeueNext(context: Context, torrents: Boolean) {
        val limit = concurrentLimit(context, torrents)
        val isMetered = !DownloadNetworkMonitor.isNetworkUnmetered(context)
        val lacksVpn = torrents && TorrentNetwork.lacksVpn(context)
        val globalWindowOpen = DownloadScheduleMonitor.isWithinWindow(context)
        var dequeued: List<DownloadItem> = emptyList()
        synchronized(slotLock) {
            _downloads.update { list ->
                var active = list.count { it.isTorrent == torrents && it.status in DownloadStatus.ACTIVELY_WORKING }
                val result = list.toMutableList()
                val picked = mutableListOf<DownloadItem>()
                while (active < limit) {
                    val idx = result.withIndex()
                        .filter { (_, candidate) ->
                            candidate.isTorrent == torrents && candidate.status == DownloadStatus.QUEUED && !DownloadLifecycle.isStopping(candidate.id) &&
                                (candidate.torrent?.downloaded == true || !lacksVpn && (!candidate.unmeteredOnly || !isMetered)) &&
                                (globalWindowOpen || candidate.scheduledStartAtMillis > 0L)
                        }
                        .minWithOrNull(compareBy<IndexedValue<DownloadItem>>({ it.value.queueOrder }, { it.value.id }))
                        ?.index ?: -1
                    if (idx == -1) break
                    val updated = result[idx].copy(
                        status = DownloadStatus.CONNECTING, speedBytesPerSec = 0L, scheduledStartAtMillis = 0L
                    )
                    result[idx] = updated
                    picked += updated
                    active++
                }
                dequeued = picked
                result
            }
        }
        dequeued.forEach { updated ->
            DownloadLog.i(updated.id, "QUEUE") { "Starting from queue \u00B7 limit $limit concurrent download(s)" }
            DownloadNotificationHelper.showProgressNotification(context, updated)
            DownloadForegroundService.start(context)
            launch(context, updated)
        }
    }

    internal fun launch(context: Context, item: DownloadItem) {
        val appContext = context.applicationContext
        val generation = generationCounter.incrementAndGet()
        launchGenerations[item.id] = generation
        val owned = item.copy(generation = generation)
        val limiter = SpeedLimiter(item.speedLimitBytesPerSec)
        activeSpeedLimiters[item.id] = limiter
        val previous = activeJobs[item.id]?.takeIf { !it.isCompleted }
        val job = applicationScope.launch {
            if (previous != null) awaitSuperseded(item.id, previous)
            pendingAttempts.remove(item.id)
            persistDownload(owned)
            var attempt: DownloadItem? = owned
            while (attempt != null) {
                val torrent = attempt.torrent
                when {
                    torrent != null -> TorrentDownloadJob.run(appContext, attempt, torrent)
                    attempt.isStream -> StreamDownloadJob.run(appContext, attempt)
                    else -> DownloadWorker.run(appContext, attempt)
                }
                attempt = pendingAttempts.remove(item.id)?.takeIf { it.generation == generation && !isStale(it) }
            }
        }
        registerJob(item.id, job)
        activeJobs[item.id] = job
        job.invokeOnCompletion {
            activeJobs.remove(item.id, job)
            activeSpeedLimiters.remove(item.id, limiter)
            launchGenerations.remove(item.id, generation)
        }
    }

    private suspend fun awaitSuperseded(id: Int, previous: Job) {
        DownloadLog.i(id, "QUEUE") { "Stopping the previous attempt before starting again" }
        previous.cancel()
        var attempts = 0
        while (!previous.isCompleted && attempts < SUPERSEDE_WAIT_ATTEMPTS) {
            cancelCalls(id)
            withTimeoutOrNull(200L) { previous.join() }
            attempts++
        }
    }

    internal fun stopWorker(id: Int) {
        launchGenerations.remove(id)
        pendingAttempts.remove(id)
        DownloadLifecycle.forget(id)
        activeJobs[id]?.cancel()
        cancelCalls(id)
    }

    fun enqueueStreamFromItem(
        context: Context,
        item: DownloadItem,
        filename: String = item.filename,
        speedLimitBytesPerSec: Long = item.speedLimitBytesPerSec,
        locationMode: String = item.locationMode,
        customLocationUri: String? = item.customLocationUri,
        categorizeEnabled: Boolean = item.categorizeEnabled,
        startPaused: Boolean = false
    ) {
        val primaryUrl = item.streamVideoUrl.ifBlank { item.url }
        val request = StreamDownloadRequest(
            format = if (item.streamFormat == "DASH") StreamContainerFormat.DASH
            else StreamContainerFormat.HLS,
            videoUrl = if (item.streamPrimaryIsAudio) null else primaryUrl,
            audioUrl = if (item.streamPrimaryIsAudio) primaryUrl else item.streamAudioUrl,
            subtitleUrl = item.streamSubtitleUrl,
            pageUrl = item.streamPageUrl,
            referer = item.referer,
            cookies = item.cookies,
            userAgent = item.userAgent,
            filename = filename,
            headers = item.streamHeaders,
            estimatedTotalBytes = item.totalBytes.coerceAtLeast(0L),
            speedLimitBytesPerSec = speedLimitBytesPerSec,
            concurrentSegments = item.streamConcurrentSegments,
            isLive = item.streamIsLive,
            convertTsToMp4 = item.streamConvertTsToMp4,
            subtitleOnly = item.streamFormat == STREAM_FORMAT_HLS_SUBTITLE,
            audioLanguage = item.streamAudioLanguage,
            audioLabel = item.streamAudioLabel
        )
        enqueueStream(
            context = context,
            request = request,
            videoWidth = item.streamVideoWidth,
            videoHeight = item.streamVideoHeight,
            videoBandwidth = item.streamVideoBandwidth,
            audioBandwidth = item.streamAudioBandwidth,
            primaryIsAudio = item.streamPrimaryIsAudio,
            locationMode = locationMode.ifBlank { null },
            customLocationUri = customLocationUri,
            categorizeEnabled = categorizeEnabled,
            videoRepresentationId = item.streamVideoRepresentationId,
            audioRepresentationId = item.streamAudioRepresentationId,
            audioLanguage = item.streamAudioLanguage,
            audioLabel = item.streamAudioLabel,
            retryEnabled = item.retryEnabled,
            unmeteredOnly = item.unmeteredOnly,
            startPaused = startPaused
        )
    }

    fun redownloadItem(context: Context, item: DownloadItem) {
        DownloadLog.i(item.id, "USER") { "Redownload requested for ${item.filename}" }
        val removal = remove(context, item.id, deleteFile = true)
        if (item.isStream) {
            enqueueStreamFromItem(context, item)
            return
        }
        val torrent = item.torrent
        if (torrent != null) {
            enqueueTorrent(
                context, torrent.unplaced(), item.filename, item.totalBytes, metadata = null,
                retryEnabled = item.retryEnabled,
                unmeteredOnly = item.unmeteredOnly,
                speedLimitBytesPerSec = item.speedLimitBytesPerSec,
                locationMode = item.locationMode,
                customLocationUri = item.customLocationUri,
                categorizeEnabled = item.categorizeEnabled,
                startAfter = removal
            )
            return
        }
        val mega = item.mega
        if (mega != null) {
            enqueueMega(
                context, listOf(MegaDownloadEntry(mega, item.filename, item.totalBytes, item.url)), item.userAgent,
                retryEnabled = item.retryEnabled,
                unmeteredOnly = item.unmeteredOnly,
                splitParts = item.splitParts,
                multithreadingParts = item.multithreadingParts,
                speedLimitBytesPerSec = item.speedLimitBytesPerSec,
                locationMode = item.locationMode,
                customLocationUri = item.customLocationUri,
                categorizeEnabled = item.categorizeEnabled
            )
            return
        }
        enqueue(
            context, item.url, item.filename, item.userAgent,
            item.referer, item.cookies,
            retryEnabled = item.retryEnabled,
            unmeteredOnly = item.unmeteredOnly,
            splitParts = item.splitParts,
            multithreadingParts = item.multithreadingParts,
            speedLimitBytesPerSec = item.speedLimitBytesPerSec,
            locationMode = item.locationMode,
            customLocationUri = item.customLocationUri,
            pageUrl = item.pageUrl
        )
    }

    fun enqueueStream(
        context: Context,
        request: StreamDownloadRequest,
        videoWidth: Int?,
        videoHeight: Int?,
        videoBandwidth: Long?,
        audioBandwidth: Long?,
        primaryIsAudio: Boolean = false,
        locationMode: String? = null,
        customLocationUri: String? = null,
        categorizeEnabled: Boolean? = null,
        videoRepresentationId: String? = null,
        audioRepresentationId: String? = null,
        audioLanguage: String? = null,
        audioLabel: String? = null,
        retryEnabled: Boolean = true,
        unmeteredOnly: Boolean = false,
        scheduledStartAtMillis: Long = 0L,
        startPaused: Boolean = false
    ) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val effectiveLocationMode = locationMode
            ?: prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
        val effectiveCustomLocationUri = if (locationMode != null) customLocationUri
            else prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)
        val effectiveCategorizeEnabled = categorizeEnabled ?: DownloadCategories.isEnabled(context)
        if (DownloadDestinationGate.blocks(context, effectiveLocationMode, effectiveCustomLocationUri) { mode, uri ->
                enqueueStream(
                    context, request, videoWidth, videoHeight, videoBandwidth, audioBandwidth, primaryIsAudio, mode, uri, categorizeEnabled,
                    videoRepresentationId, audioRepresentationId, audioLanguage, audioLabel, retryEnabled, unmeteredOnly, scheduledStartAtMillis, startPaused
                )
            }
        ) return

        val id = nextId(context)
        File(context.filesDir, "stream_downloads/$id").deleteRecursively()
        val baseItem = DownloadItem(
            id = id,
            isIncognito = startedInIncognito(), profileId = startedInProfile(),
            url = request.videoUrl ?: request.audioUrl ?: "",
            filename = request.filename,
            userAgent = request.userAgent,
            startedAt = System.currentTimeMillis(),
            scheduledStartAtMillis = scheduledStartAtMillis,
            retryEnabled = retryEnabled,
            unmeteredOnly = unmeteredOnly,
            locationMode = effectiveLocationMode,
            customLocationUri = effectiveCustomLocationUri,
            categorizeEnabled = effectiveCategorizeEnabled,
            resumable = true,
            isStream = true,
            totalBytes = request.estimatedTotalBytes.takeIf { it > 0L } ?: -1L,
            streamVideoUrl = request.videoUrl ?: request.audioUrl ?: "",
            streamAudioUrl = if (request.videoUrl != null) request.audioUrl else null,
            streamSubtitleUrl = request.subtitleUrl,
            streamFormat = when {
                request.subtitleOnly -> STREAM_FORMAT_HLS_SUBTITLE
                request.format == StreamContainerFormat.DASH -> "DASH"
                else -> "HLS"
            },
            streamPageUrl = request.pageUrl,
            pageUrl = request.pageUrl,
            referer = request.referer,
            cookies = request.cookies,
            streamVideoWidth = videoWidth,
            streamVideoHeight = videoHeight,
            streamVideoBandwidth = videoBandwidth,
            streamAudioBandwidth = audioBandwidth,
            streamPrimaryIsAudio = primaryIsAudio,
            streamHeaders = request.headers,
            streamConcurrentSegments = request.concurrentSegments,
            streamIsLive = request.isLive,
            streamConvertTsToMp4 = request.convertTsToMp4,
            streamVideoRepresentationId = videoRepresentationId,
            streamAudioRepresentationId = audioRepresentationId,
            streamAudioLanguage = audioLanguage,
            streamAudioLabel = audioLabel,
            speedLimitBytesPerSec = request.speedLimitBytesPerSec
        )
        val expectedName = StreamOutputNaming.expectedName(
            request.filename,
            subtitleOnly = request.subtitleOnly,
            hasCompanionAudio = baseItem.streamAudioUrl != null,
            primaryIsAudio = primaryIsAudio,
            convertTsToMp4 = request.convertTsToMp4
        )
        val item = baseItem.copy(filename = DownloadPlacement.of(context, baseItem).previewName(expectedName))
        if (startPaused) {
            val paused = item.copy(status = DownloadStatus.PAUSED, scheduledStartAtMillis = 0L)
            DownloadLog.i(id, "USER") { "Added to the list paused" }
            addNew(paused)
            persistLater(paused)
            return
        }
        DownloadLifecycle.dispatch(context, item, ::addNew)
    }

    internal fun withLiveSettings(item: DownloadItem): DownloadItem {
        val current = downloadsFlow.value.find { it.id == item.id } ?: return item
        return item.copy(
            url = current.url,
            referer = current.referer,
            pageUrl = current.pageUrl,
            cookies = current.cookies,
            streamVideoUrl = current.streamVideoUrl,
            streamAudioUrl = current.streamAudioUrl,
            retryEnabled = current.retryEnabled,
            unmeteredOnly = current.unmeteredOnly,
            speedLimitBytesPerSec = current.speedLimitBytesPerSec,
            torrent = item.torrent?.withChoicesOf(current.torrent)
        )
    }

    fun updateDownloadSettings(
        context: Context,
        id: Int,
        retryEnabled: Boolean,
        unmeteredOnly: Boolean,
        speedLimitBytesPerSec: Long,
        torrentOrder: TorrentPieceOrder?,
        uploadLimitBytesPerSec: Long
    ) {
        val previous = downloadsFlow.value.find { it.id == id } ?: return
        updateItem(id) {
            it.copy(
                retryEnabled = retryEnabled,
                unmeteredOnly = unmeteredOnly,
                speedLimitBytesPerSec = speedLimitBytesPerSec,
                torrent = it.torrent?.let { source ->
                    source.copy(order = torrentOrder ?: source.order, uploadLimitBytesPerSec = uploadLimitBytesPerSec)
                }
            )
        }
        persistCurrent(id)
        activeSpeedLimiters[id]?.updateLimit(speedLimitBytesPerSec)
        if (previous.unmeteredOnly != unmeteredOnly) DownloadLifecycle.onUnmeteredOnlyChanged(context, id)
    }

    internal fun updateTorrent(id: Int, transform: (DownloadItem) -> DownloadItem) {
        updateItem(id, transform)
        persistCurrent(id)
    }

    fun enqueueBlob(context: Context, blob: File, filename: String, mimeType: String, startPaused: Boolean = false) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val locationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
        val customLocationUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)
        if (DownloadDestinationGate.blocks(context, locationMode, customLocationUri) { _, _ -> enqueueBlob(context, blob, filename, mimeType, startPaused) }) return
        val id = nextId(context)
        val item = DownloadItem(
            id = id, url = "blob:", filename = filename, userAgent = "",
            locationMode = locationMode, customLocationUri = customLocationUri,
            categorizeEnabled = DownloadCategories.isEnabled(context),
            startedAt = System.currentTimeMillis(), isIncognito = startedInIncognito(), profileId = startedInProfile()
        )
        if (startPaused) {
            addPausedBlob(context, item.copy(status = DownloadStatus.PAUSED, totalBytes = blob.length()), blob, mimeType)
            return
        }
        addNew(item)
        startBlobMove(context, item, blob, mimeType)
    }

    private fun addPausedBlob(context: Context, item: DownloadItem, blob: File, mimeType: String) {
        DownloadLog.i(item.id, "USER") { "Added to the list paused" }
        addNew(item)
        applicationScope.launch {
            val kept = withContext(Dispatchers.IO) { DownloadBlobStore.keepPaused(context, blob, item.id) }
            if (kept == null) {
                DownloadLifecycle.fail(context, item, context.getString(R.string.download_error_unknown), scheduleRetry = false)
                return@launch
            }
            if (isRemoved(item.id)) {
                kept.delete()
                return@launch
            }
            val head = withContext(Dispatchers.IO) { runCatching { kept.inputStream().use { DownloadFilenameResolver.readHead(it) } }.getOrNull() }
            val refined = DownloadFilenameResolver.refine(item.filename, mimeType, head)
            updateItem(item.id) { it.copy(file = kept, filename = refined) }
            persistCurrent(item.id)
        }
    }

    internal fun resumePausedBlob(context: Context, item: DownloadItem) {
        val blob = item.file?.takeIf { DownloadBlobStore.isPausedBlob(context, it) && it.exists() }
        if (blob == null) {
            applicationScope.launch {
                DownloadLifecycle.fail(context, item, context.getString(R.string.download_error_blob_expired), scheduleRetry = false)
            }
            return
        }
        val started = item.copy(status = DownloadStatus.DOWNLOADING, file = null, wait = DownloadWait.NONE)
        publish(started)
        startBlobMove(context, started, blob, "")
    }

    private fun startBlobMove(context: Context, item: DownloadItem, blob: File, mimeType: String) {
        val id = item.id
        DownloadNotificationHelper.showProgressNotification(context, item)
        DownloadForegroundService.start(context)
        val placement = DownloadPlacement.of(context, item)
        val job = applicationScope.launch {
            var current = item
            var destination: File? = null
            try {
                val head = runCatching { blob.inputStream().use { DownloadFilenameResolver.readHead(it) } }.getOrNull()
                val finalFilename = DownloadFilenameResolver.refine(current.filename, mimeType, head)
                val size = blob.length()
                val destFile = placement.reserve(finalFilename, partial = false)
                destination = destFile
                DownloadBlobStore.moveTo(blob, destFile)
                current = current.copy(
                    filename = destFile.name,
                    file = destFile,
                    totalBytes = size,
                    bytesDownloaded = size
                )
                if (placement.viaTemp) DownloadWorker.moveTempToSaf(context, current)
                else DownloadLifecycle.complete(context, current)
            } catch (e: Throwable) {
                ignoreErrors { blob.delete() }
                if (current.file == null) destination?.let { ignoreErrors { it.delete() } }
                DownloadLifecycle.fail(context, current, e.message ?: context.getString(R.string.download_error_unknown), scheduleRetry = false)
            }
        }
        registerJob(id, job)
        activeJobs[id] = job
        job.invokeOnCompletion { activeJobs.remove(id, job) }
    }

    fun enqueue(
        context: Context,
        url: String,
        filename: String,
        userAgent: String,
        referer: String = "",
        cookies: String = "",
        retryEnabled: Boolean = true,
        unmeteredOnly: Boolean = false,
        splitParts: Int = DownloadAutoTuner.AUTO,
        multithreadingParts: Int = DownloadAutoTuner.AUTO,
        speedLimitBytesPerSec: Long = 0L,
        locationMode: String = "default",
        customLocationUri: String? = null,
        scheduledStartAtMillis: Long = 0L,
        categorizeEnabled: Boolean = DownloadSettingsKeys.CATEGORIZE_DOWNLOADS.default,
        pageUrl: String = "",
        startPaused: Boolean = false,
        incognito: Boolean = startedInIncognito()
    ) {
        if (DownloadDestinationGate.blocks(context, locationMode, customLocationUri) { mode, uri ->
                enqueue(
                    context, url, filename, userAgent, referer, cookies, retryEnabled, unmeteredOnly,
                    splitParts, multithreadingParts, speedLimitBytesPerSec,
                    mode, uri, scheduledStartAtMillis, categorizeEnabled, pageUrl, startPaused, incognito
                )
            }
        ) return
        val id = nextId(context)
        val baseItem = DownloadItem(
            id = id, isIncognito = incognito, profileId = startedInProfile(), url = url, filename = filename, userAgent = userAgent, referer = referer, pageUrl = pageUrl,
            cookies = cookies, retryEnabled = retryEnabled, unmeteredOnly = unmeteredOnly,
            splitParts = splitParts, multithreadingParts = multithreadingParts,
            speedLimitBytesPerSec = speedLimitBytesPerSec,
            locationMode = locationMode, customLocationUri = customLocationUri, categorizeEnabled = categorizeEnabled,
            startedAt = System.currentTimeMillis(), scheduledStartAtMillis = scheduledStartAtMillis
        )
        val previewName = DownloadPlacement.of(context, baseItem).previewName(filename)
        if (startPaused) {
            val paused = baseItem.copy(filename = previewName, status = DownloadStatus.PAUSED, scheduledStartAtMillis = 0L)
            DownloadLog.i(id, "USER") { "Added to the list paused" }
            addNew(paused)
            persistLater(paused)
            return
        }
        DownloadLifecycle.dispatch(context, baseItem.copy(filename = previewName), ::addNew)
    }

    fun enqueueMega(
        context: Context,
        entries: List<MegaDownloadEntry>,
        userAgent: String,
        retryEnabled: Boolean = true,
        unmeteredOnly: Boolean = false,
        splitParts: Int = DownloadAutoTuner.AUTO,
        multithreadingParts: Int = DownloadAutoTuner.AUTO,
        speedLimitBytesPerSec: Long = 0L,
        locationMode: String = "default",
        customLocationUri: String? = null,
        scheduledStartAtMillis: Long = 0L,
        categorizeEnabled: Boolean = DownloadSettingsKeys.CATEGORIZE_DOWNLOADS.default,
        startPaused: Boolean = false
    ) {
        if (entries.isEmpty()) return
        if (DownloadDestinationGate.blocks(context, locationMode, customLocationUri) { mode, uri ->
                enqueueMega(
                    context, entries, userAgent, retryEnabled, unmeteredOnly, splitParts, multithreadingParts,
                    speedLimitBytesPerSec, mode, uri, scheduledStartAtMillis, categorizeEnabled, startPaused
                )
            }
        ) return
        for (entry in entries) {
            val source = entry.source.copy(path = MegaPaths.clean(entry.source.path))
            val filename = DownloadFileHelper.sanitizeFileName(entry.filename)
            val baseItem = DownloadItem(
                id = nextId(context), isIncognito = startedInIncognito(), profileId = startedInProfile(), url = entry.url.ifBlank { source.link }, filename = filename, userAgent = userAgent,
                totalBytes = entry.size, resumable = entry.size > 0L, retryEnabled = retryEnabled, unmeteredOnly = unmeteredOnly,
                splitParts = splitParts, multithreadingParts = multithreadingParts,
                speedLimitBytesPerSec = speedLimitBytesPerSec,
                locationMode = locationMode, customLocationUri = customLocationUri,
                categorizeEnabled = categorizeEnabled && source.path.isEmpty(),
                startedAt = System.currentTimeMillis(), scheduledStartAtMillis = scheduledStartAtMillis,
                mega = source
            )
            val previewName = DownloadPlacement.of(context, baseItem).previewName(filename)
            if (startPaused) {
                val paused = baseItem.copy(filename = previewName, status = DownloadStatus.PAUSED, scheduledStartAtMillis = 0L)
                DownloadLog.i(paused.id, "USER") { "Added to the list paused" }
                addNew(paused)
                persistLater(paused)
            } else {
                DownloadLifecycle.dispatch(context, baseItem.copy(filename = previewName), ::addNew)
            }
        }
    }

    internal suspend fun addCreatedTorrent(context: Context, source: TorrentSource, totalBytes: Long) {
        val now = System.currentTimeMillis()
        val item = DownloadItem(
            id = nextId(context), isIncognito = startedInIncognito(), profileId = startedInProfile(), url = source.magnet,
            filename = source.rootName, userAgent = "", file = source.root, bytesDownloaded = totalBytes, totalBytes = totalBytes,
            resumable = true, status = DownloadStatus.COMPLETE, startedAt = now, completedAt = now, torrent = source
        )
        addNew(item)
        persistDownload(item)
    }

    internal fun enqueueTorrent(
        context: Context,
        source: TorrentSource,
        name: String,
        totalBytes: Long,
        metadata: TorrentMetadata?,
        retryEnabled: Boolean,
        unmeteredOnly: Boolean,
        speedLimitBytesPerSec: Long,
        locationMode: String,
        customLocationUri: String?,
        categorizeEnabled: Boolean,
        startPaused: Boolean = false,
        startAfter: Job? = null,
        isIncognito: Boolean = startedInIncognito(),
        profileId: String = startedInProfile()
    ) {
        if (DownloadDestinationGate.blocks(context, locationMode, customLocationUri) { mode, uri ->
                enqueueTorrent(
                    context, source, name, totalBytes, metadata, retryEnabled, unmeteredOnly, speedLimitBytesPerSec,
                    mode, uri, categorizeEnabled, startPaused, startAfter, isIncognito, profileId
                )
            }
        ) return
        val appCtx = context.applicationContext
        val item = DownloadItem(
            id = nextId(context), isIncognito = isIncognito, profileId = profileId, url = source.magnet, filename = name, userAgent = "",
            totalBytes = totalBytes, resumable = true, retryEnabled = retryEnabled, unmeteredOnly = unmeteredOnly,
            speedLimitBytesPerSec = speedLimitBytesPerSec,
            locationMode = locationMode, customLocationUri = customLocationUri, categorizeEnabled = categorizeEnabled,
            startedAt = System.currentTimeMillis(), torrent = source
        )
        applicationScope.launch {
            startAfter?.join()
            if (metadata != null) ignoreErrors { TorrentStore.writeMetadata(appCtx, metadata) }
            if (startPaused) {
                val paused = item.copy(status = DownloadStatus.PAUSED)
                DownloadLog.i(paused.id, "USER") { "Added to the list paused" }
                addNew(paused)
                persistLater(paused)
            } else {
                DownloadLifecycle.dispatch(appCtx, item, ::addNew)
            }
        }
    }

    internal fun updateResolvedUrl(id: Int, url: String) {
        updateItem(id) { it.copy(url = url) }
        persistCurrent(id)
    }

    fun queuedInOrder(items: List<DownloadItem> = downloadsFlow.value): List<DownloadItem> =
        items.filter { it.status == DownloadStatus.QUEUED }.sortedWith(compareBy({ it.queueOrder }, { it.id }))

    fun moveInQueue(id: Int, offset: Int) {
        val queue = queuedInOrder().toMutableList()
        val from = queue.indexOfFirst { it.id == id }
        if (from < 0 || queue.size < 2) return
        val to = (from.toLong() + offset).coerceIn(0L, queue.lastIndex.toLong()).toInt()
        if (to == from) return
        queue.add(to, queue.removeAt(from))
        val slots = queue.map { it.queueOrder }.sorted().toMutableList()
        for (i in 1 until slots.size) {
            if (slots[i] <= slots[i - 1]) slots[i] = slots[i - 1] + 1
        }
        DownloadLog.i(id, "QUEUE") { "Moved in queue from position ${from + 1} to ${to + 1} of ${queue.size}" }
        val newOrders = queue.mapIndexed { index, item -> item.id to slots[index] }.toMap()
        _downloads.update { list -> list.map { item -> newOrders[item.id]?.let { item.copy(queueOrder = it) } ?: item } }
        val changed = downloadsFlow.value.filter { it.id in newOrders }
        applicationScope.launch { changed.forEach { persistDownload(it) } }
    }

    fun moveToFrontOfQueue(id: Int) = moveInQueue(id, Int.MIN_VALUE)

    fun cancel(context: Context, id: Int) {
        remove(context, id)
    }

    fun pauseByUser(context: Context, id: Int) {
        val item = downloadsFlow.value.find { it.id == id } ?: return
        val unsafe = item.status in DownloadStatus.ACTIVELY_WORKING && !item.resumable && item.bytesDownloaded > 0L
        if (unsafe) {
            DownloadLog.w(id, "USER") { "Pause ignored: this download cannot be resumed" }
            return
        }
        pause(context, id)
    }

    fun pause(context: Context, id: Int) = DownloadLifecycle.pause(context, id)

    fun resume(context: Context, id: Int) = DownloadLifecycle.resume(context, id)

    fun remove(context: Context, id: Int, deleteFile: Boolean = false): Job {
        DownloadLog.i(id, "USER") { "Removed from list" + if (deleteFile) " and file deleted" else "" }
        DownloadLog.deleteItemLog(id)
        removedIds.add(id)
        launchGenerations.remove(id)
        pendingAttempts.remove(id)
        lastActivityAt.remove(id)
        DownloadLifecycle.forget(id)
        DownloadEta.forget(id)
        DownloadCustomScheduleMonitor.cancel(context, id)
        val item = downloadsFlow.value.find { it.id == id }
        val jobs = (jobRegistry[id]?.toList() ?: emptyList()) + listOfNotNull(activeJobs[id])
        jobs.forEach { it.cancel() }
        cancelCalls(id)
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancel(id)
        DownloadNotificationHelper.cancelCompleteNotification(context, id)
        _downloads.update { list -> list.filterNot { it.id == id } }
        val appCtx = appContext
        return applicationScope.launch {
            jobs.forEach { j ->
                var attempts = 0
                while (!j.isCompleted && attempts < 50) {
                    cancelCalls(id)
                    withTimeoutOrNull(200L) { j.join() }
                    attempts++
                }
            }
            nm.cancel(id)
            DownloadNotificationHelper.cancelCompleteNotification(context, id)
            if (item?.isTorrent == true) {
                appCtx?.let { TorrentStorage.remove(it, item, deleteFile) }
            } else {
                deleteStoredFile(appCtx, item, deleteFile)
            }
            appCtx?.let { File(it.filesDir, "stream_downloads/$id").deleteRecursively() }
            deletePersistedDownload(id)
            removedIds.remove(id)
        }
    }

    private fun deleteStoredFile(appCtx: Context?, item: DownloadItem?, deleteFile: Boolean) {
        if (deleteFile) {
            item?.file?.delete()
            item?.contentUri?.let { uriStr ->
                ignoreErrors {
                    val ctx = appCtx ?: return@ignoreErrors
                    val docFile = DocumentFile.fromSingleUri(ctx, Uri.parse(uriStr))
                    docFile?.delete()
                }
            }
        }
        val leftover = item?.file
        if (leftover != null && appCtx != null &&
            (DownloadFileHelper.isInTempDir(appCtx, leftover) || DownloadFileHelper.isPartFile(leftover) || DownloadBlobStore.isPausedBlob(appCtx, leftover))
        ) {
            ignoreErrors { leftover.delete() }
        }
        val partialDocument = item?.takeIf { it.file == null && it.status != DownloadStatus.COMPLETE }?.contentUri
        if (partialDocument != null && appCtx != null) SafDirectWriter.deleteIfPart(appCtx, Uri.parse(partialDocument))
    }

    fun clearCompleted() {
        var cleared: List<DownloadItem> = emptyList()
        _downloads.update { list ->
            val (keep, remove) = list.partition { it.status in DownloadStatus.NOT_FINISHED || it.torrent?.seeding == true }
            cleared = remove
            keep
        }
        applicationScope.launch {
            val ctx = appContext
            cleared.forEach { item ->
                deletePersistedDownload(item.id)
                if (item.isTorrent) {
                    ctx?.let { TorrentStorage.remove(it, item, deleteFiles = false) }
                    return@forEach
                }
                ctx?.let { File(it.filesDir, "stream_downloads/${item.id}").deleteRecursively() }
                val leftover = item.file
                if (item.status == DownloadStatus.FAILED && leftover != null && ctx != null &&
                    (DownloadFileHelper.isInTempDir(ctx, leftover) || DownloadFileHelper.isPartFile(leftover))
                ) {
                    ignoreErrors { leftover.delete() }
                }
                val partialDocument = item.takeIf { it.status == DownloadStatus.FAILED && it.file == null }?.contentUri
                if (partialDocument != null && ctx != null) SafDirectWriter.deleteIfPart(ctx, Uri.parse(partialDocument))
            }
        }
    }

    fun retryFailed(context: Context, id: Int) {
        DownloadLog.i(id, "USER") { "Manual retry requested" }
        val item = downloadsFlow.value.find { it.id == id } ?: return
        if (item.status != DownloadStatus.FAILED) return
        val reset = item.copy(retryAttempt = 0, retryDelaySec = 0, errorMessage = null, speedBytesPerSec = 0L)
        DownloadLifecycle.dispatch(context, reset, ::publish)
    }

    enum class RenameResult { SUCCESS, EXISTS, MISSING, FAILED }

    suspend fun renameFile(context: Context, id: Int, newName: String): RenameResult = withContext(Dispatchers.IO) {
        val item = downloadsFlow.value.find { it.id == id }
        if (item == null || item.status != DownloadStatus.COMPLETE) return@withContext RenameResult.FAILED
        val sourceExists = when {
            item.file != null -> item.file.exists()
            item.contentUri != null -> runCatching { DocumentFile.fromSingleUri(context, Uri.parse(item.contentUri))?.exists() == true }.getOrDefault(false)
            else -> false
        }
        if (!sourceExists) return@withContext RenameResult.MISSING
        val name = DownloadFileHelper.sanitizeFileName(newName)
        val renamed: DownloadItem? = try {
            when {
                item.file != null -> {
                    val target = File(item.file.parentFile, name)
                    if (target.exists() && target.absolutePath != item.file.absolutePath) return@withContext RenameResult.EXISTS
                    if (item.file.renameTo(target)) {
                        item.copy(filename = name, file = target, torrent = item.torrent?.copy(rootName = target.name))
                    } else null
                }
                item.contentUri != null -> {
                    val newUri = DocumentsContract.renameDocument(context.contentResolver, Uri.parse(item.contentUri), name)
                    if (newUri != null) {
                        val finalName = DocumentFile.fromSingleUri(context, newUri)?.name ?: name
                        item.copy(filename = finalName, contentUri = newUri.toString())
                    } else null
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
        if (renamed == null) return@withContext RenameResult.FAILED
        updateItem(id) { renamed }
        persistDownload(renamed)
        RenameResult.SUCCESS
    }

    fun updateDownloadUrl(id: Int, newUrl: String, referer: String? = null, cookies: String? = null, pageUrl: String? = null) {
        updateItem(id) { current ->
            val withUrl = if (current.isStream) current.copy(url = newUrl, streamVideoUrl = newUrl) else current.copy(url = newUrl)
            withUrl.copy(
                referer = referer?.takeIf { it.isNotBlank() } ?: withUrl.referer,
                cookies = cookies?.takeIf { it.isNotBlank() } ?: withUrl.cookies,
                pageUrl = pageUrl?.takeIf { it.isNotBlank() } ?: withUrl.pageUrl
            )
        }
        DownloadLog.i(id, "USER") { "Download link updated" }
        persistCurrent(id)
    }

    fun updateStreamUrls(id: Int, primaryUrl: String?, audioUrl: String?) {
        updateItem(id) { current ->
            if (!current.isStream) return@updateItem current
            var next = current
            if (primaryUrl != null) next = next.copy(url = primaryUrl, streamVideoUrl = primaryUrl)
            if (audioUrl != null && next.streamAudioUrl != null && !next.streamPrimaryIsAudio) next = next.copy(streamAudioUrl = audioUrl)
            next
        }
        DownloadLog.i(id, "USER") { "Stream links updated" }
        persistCurrent(id)
    }
}

class MegaDownloadEntry(val source: MegaSource, val filename: String, val size: Long, val url: String = "")
