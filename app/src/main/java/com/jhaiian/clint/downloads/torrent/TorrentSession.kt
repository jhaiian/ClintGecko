package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.wifi.WifiManager
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.libtorrent4j.AlertListener
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionHandle
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.Vectors
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.FileErrorAlert
import org.libtorrent4j.swig.add_torrent_params
import org.libtorrent4j.swig.address
import org.libtorrent4j.swig.byte_vector
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.int_string_map
import org.libtorrent4j.swig.int_vector
import org.libtorrent4j.swig.ip_filter
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.settings_pack
import org.libtorrent4j.swig.string_vector
import org.libtorrent4j.swig.tcp_endpoint
import org.libtorrent4j.swig.torrent_handle
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

internal class TorrentPeer(
    val address: String,
    val client: String,
    val progressPercent: Int,
    val downloadBytesPerSec: Long,
    val uploadBytesPerSec: Long,
    val receivedBytes: Long,
    val sentBytes: Long
) {
    val host: String get() = address.substringBeforeLast(':').trim('[', ']').substringBefore('%')
}

internal enum class TorrentTrackerState { WORKING, CONTACTING, WAITING, FAILED }

internal class TorrentTracker(
    val url: String,
    val state: TorrentTrackerState,
    val seeders: Int,
    val leechers: Int,
    val message: String
)

internal class TorrentStats(val copiesAvailable: Float, val fullCopySeenAt: Long, val wastedBytes: Long)

internal class TorrentDetails(
    val peers: List<TorrentPeer>,
    val trackers: List<TorrentTracker>,
    val fileProgress: LongArray,
    val stats: TorrentStats
)

internal val TorrentStatus.isChecking: Boolean
    get() = state() == TorrentStatus.State.CHECKING_FILES || state() == TorrentStatus.State.CHECKING_RESUME_DATA

internal class TorrentSession private constructor(private val context: Context) {

    private class MetadataFetch(val handle: TorrentHandle, val folder: File?) {
        var users = 0
    }

    private val manager = SessionManager(false)
    private val randomPort = Random.nextInt(FIRST_PORT, LAST_PORT)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val multicastLock = context.getSystemService(WifiManager::class.java)
        ?.createMulticastLock("clint:torrents")
        ?.apply { setReferenceCounted(false) }
    private val fileErrors = ConcurrentHashMap<String, String>()
    private val fetches = HashMap<String, MetadataFetch>()
    private val fetchLock = Mutex()
    private val trackerLock = Any()
    private var applied = TorrentEngineSettings.read(context, randomPort)
    private var extraTrackers = TorrentTrackers.extras(context)
    private val relay = TorrentTrackerRelay(context)
    private val peerFilter = TorrentPeerFilter(context)

    private val fileErrorListener = object : AlertListener {
        override fun types(): IntArray = intArrayOf(AlertType.FILE_ERROR.swig())

        override fun alert(alert: Alert<*>) {
            val fileError = alert as FileErrorAlert
            fileErrors[fileError.handle().infoHash().toHex()] = fileError.error().message
        }
    }

    private fun open() {
        val params = savedParams()
        params.setPosixDiskIO()
        params.settings = applied.toPack()
        manager.addListener(fileErrorListener)
        manager.start(params)
        refreshPeerFilter()
        manager.applySettings(SettingsPack().setInteger(settings_pack.int_types.alert_mask.swigValue(), ALERTS.to_int()))
        updateMulticastLock()
        scope.launch { followSettings() }
        scope.launch { followTrackerList() }
    }

    private fun savedParams(): SessionParams {
        val state = TorrentStore.readState(context) ?: return SessionParams()
        return try {
            SessionParams(state)
        } catch (_: IllegalArgumentException) {
            SessionParams()
        }
    }

    suspend fun stop() {
        scope.coroutineContext.job.cancelAndJoin()
        ignoreErrors { manager.swig().set_ip_filter(ip_filter()) }
        ignoreErrors { manager.saveState()?.let { TorrentStore.writeState(context, it) } }
        manager.stop()
        relay.close()
        multicastLock?.release()
    }

    private suspend fun followSettings() {
        while (true) {
            delay(SETTINGS_CHECK_MS)
            shareNewTrackers()
            ignoreErrors(::refreshPeerFilter)
            val current = TorrentEngineSettings.read(context, randomPort)
            if (current != applied) switchTo(current)
        }
    }

    private suspend fun switchTo(next: TorrentEngineSettings) {
        val previous = applied
        val isRerouted = next.proxy != previous.proxy || next.encryption != previous.encryption
        val isMoved = isRerouted || next.networkEpoch != previous.networkEpoch || next.listenInterfaces != previous.listenInterfaces
        if (isRerouted) manager.pause()
        synchronized(trackerLock) {
            applied = next
            if ((next.proxy == null) != (previous.proxy == null)) forEachTorrent(::rerouteTrackers)
        }
        manager.applySettings(next.toPack().setBoolean(settings_pack.bool_types.enable_dht.swigValue(), !isMoved))
        updateMulticastLock()
        if (!isMoved) return
        delay(DHT_RESTART_MS)
        manager.applySettings(next.toPack())
        if (isRerouted) manager.resume()
        reconnect()
    }

    private fun rerouteTrackers(torrent: TorrentHandle) =
        torrent.replaceTrackers(torrent.trackers().mapNotNull { trackerEntry(relay.original(it.url()), it.tier()) })

    private fun trackerEntry(url: String, position: Int): AnnounceEntry? =
        route(url)?.let { address -> AnnounceEntry(address).apply { tier(position.toShort()) } }

    private fun route(tracker: String): String? = relay.wrap(tracker, usesProxy = applied.proxy != null)

    private suspend fun followTrackerList() {
        while (true) {
            TorrentTrackerList.refresh(context)
            TorrentBlocklist.refresh(context)
            delay(TRACKER_LIST_CHECK_MS)
        }
    }

    private fun shareNewTrackers() {
        val current = TorrentTrackers.extras(context)
        val added = current - extraTrackers.toSet()
        extraTrackers = current
        if (added.isEmpty()) return
        forEachTorrent { torrent ->
            if (torrent.torrentFile()?.isPrivate == true) return@forEachTorrent
            val source = ClintDownloadManager.findActiveTorrent(torrent.infoHash().toHex())?.torrent
            addTrackers(torrent, added - source?.removedTrackers.orEmpty().toSet())
        }
    }

    private fun addTrackers(torrent: TorrentHandle, urls: List<String>) = synchronized(trackerLock) {
        val firstFreeTier = (torrent.trackers().maxOfOrNull { it.tier() } ?: -1) + 1
        urls.mapIndexedNotNull { index, url -> trackerEntry(url, firstFreeTier + index) }.forEach(torrent::addTracker)
    }

    private fun updateMulticastLock() {
        if (applied.localDiscovery) multicastLock?.acquire() else multicastLock?.release()
    }

    private fun reconnect() {
        manager.reopenNetworkSockets()
        forEachTorrent {
            it.forceReannounce()
            it.forceDHTAnnounce()
        }
    }

    private inline fun forEachTorrent(action: (TorrentHandle) -> Unit) =
        SessionHandle(manager.swig()).torrents().forEach { ignoreErrors { action(it) } }

    suspend fun fetchMetadata(magnet: TorrentMagnet, onSwarm: (TorrentSwarm) -> Unit): TorrentMetadata {
        val fetch = fetchLock.withLock { fetches.getOrPut(magnet.infoHash) { startFetch(magnet) }.also { it.users++ } }
        try {
            while (true) {
                val status = fetch.handle.status(true)
                if (status.hasMetadata()) return exportMetadata(fetch.handle, magnet)
                val error = status.errorCode()
                if (error.isError) throw IOException(error.message)
                onSwarm(TorrentSwarm.of(status))
                delay(METADATA_CHECK_MS)
            }
        } finally {
            withContext(NonCancellable) { endFetch(magnet.infoHash, fetch) }
        }
    }

    private fun startFetch(magnet: TorrentMagnet): MetadataFetch {
        manager.find(Sha1Hash.parseHex(magnet.infoHash))?.let { return MetadataFetch(it, null) }
        val folder = File(context.cacheDir, "torrent_metadata/${magnet.infoHash}")
        val params = parseMagnet(magnet)
        params.save_path = folder.absolutePath
        params.flags = METADATA_FLAGS
        val trackers = TorrentTrackers.forTorrent(context, params.tieredTrackers(), isPrivate = false)
        return MetadataFetch(addNow(params, trackers), folder)
    }

    private suspend fun endFetch(infoHash: String, fetch: MetadataFetch) = fetchLock.withLock {
        fetch.users--
        if (fetch.users == 0) {
            fetches.remove(infoHash)
            if (fetch.folder != null) {
                remove(fetch.handle)
                fetch.folder.deleteRecursively()
            }
        }
    }

    private fun exportMetadata(handle: TorrentHandle, magnet: TorrentMagnet): TorrentMetadata {
        val received = handle.swig().get_resume_data(torrent_handle.save_info_dict)
        val params = parseMagnet(magnet)
        params.info_hashes = received.info_hashes
        params.set_ti(received.ti_ptr())
        received.delete()
        val bytes = Vectors.byte_vector2bytes(libtorrent.write_resume_data_buf_ex(params))
        return TorrentMetadata.parse(bytes) ?: throw TorrentException(context, R.string.torrent_error_invalid_magnet)
    }

    private fun parseMagnet(magnet: TorrentMagnet): add_torrent_params {
        val error = error_code()
        val params = libtorrent.parse_magnet_uri(magnet.link, error)
        if (error.failed()) throw TorrentException(context, R.string.torrent_error_invalid_magnet)
        return params
    }

    suspend fun add(source: TorrentSource, metadata: TorrentMetadata, resume: ByteArray?, seedOnly: Boolean = false): TorrentHandle {
        val original = TorrentMetadata.readParams(metadata.bytes) ?: throw TorrentException(context, R.string.torrent_error_invalid_file)
        val params = resume?.let { readResume(it, metadata.infoHash) } ?: original
        if (params === original) params.total_uploaded = source.uploadedBytes
        params.url_seeds = original.url_seeds
        params.save_path = source.savePath
        val trustsFiles = seedOnly && params === original
        if (trustsFiles) params.set_have_pieces(metadata.completePieces(source.selection))
        params.flags = listOfNotNull(
            TorrentFlags.UPLOAD_MODE.takeIf { seedOnly },
            TorrentFlags.SEED_MODE.takeIf { trustsFiles && source.selectedCount >= source.fileCount },
            TorrentFlags.SEQUENTIAL_DOWNLOAD.takeIf { source.order.sequential }
        ).fold(TRANSFER_FLAGS) { flags, flag -> flags.or_(flag) }
        params.upload_limit = NO_LIMIT
        params.download_limit = NO_LIMIT
        params.set_file_priorities(byte_vector(filePriorities(source, metadata)))
        params.set_piece_priorities(byte_vector(metadata.piecePriorities(source)))
        params.set_renamed_files(renamedFiles(source, metadata))
        params.set_ti(original.ti_ptr())
        if (params !== original) original.delete()
        waitUntilGone(metadata.infoHash)
        fileErrors.remove(metadata.infoHash)
        return addNow(params, TorrentTrackers.forTorrent(context, metadata.trackers, metadata.about.isPrivate, source))
    }

    private fun readResume(bytes: ByteArray, infoHash: String): add_torrent_params? {
        val error = error_code()
        val params = libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(bytes), error)
        return params.takeIf { !error.failed() && it.info_hashes.get_best().to_hex() == infoHash }
    }

    private fun relayTrackers(params: add_torrent_params, trackers: List<Pair<String, Int>>) {
        val routed = trackers.mapNotNull { (url, tier) -> route(url)?.let { it to tier } }
        params.trackers = string_vector(routed.map { (url, _) -> url })
        params.tracker_tiers = int_vector(routed.map { (_, tier) -> tier }.toIntArray())
    }

    private fun filePriorities(source: TorrentSource, metadata: TorrentMetadata): ByteArray {
        val priorities = ByteArray(metadata.entryCount)
        metadata.selected(source.selection).forEach { priorities[it.index] = Priority.DEFAULT.swig() }
        return priorities
    }

    fun applyChoices(handle: TorrentHandle, source: TorrentSource, metadata: TorrentMetadata) {
        if (source.order.sequential) handle.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD) else handle.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        handle.swig().prioritize_files_ex(byte_vector(filePriorities(source, metadata)))
    }

    fun settleChoices(handle: TorrentHandle, source: TorrentSource, metadata: TorrentMetadata): Boolean {
        val applied = Vectors.byte_vector2bytes(handle.swig().get_file_priorities_ex())
        if (!applied.contentEquals(filePriorities(source, metadata))) return false
        handle.swig().prioritize_pieces_ex(byte_vector(metadata.piecePriorities(source)))
        return true
    }

    private fun renamedFiles(source: TorrentSource, metadata: TorrentMetadata): int_string_map {
        val renamed = int_string_map()
        val paths = TorrentPaths.relativePaths(metadata, source.rootName)
        metadata.files.forEach { file ->
            val path = paths.getValue(file.index)
            if (path != file.path) renamed.put(file.index, path)
        }
        return renamed
    }

    private fun addNow(params: add_torrent_params, trackers: List<Pair<String, Int>>): TorrentHandle = synchronized(trackerLock) {
        relayTrackers(params, trackers)
        val error = error_code()
        val handle = manager.swig().add_torrent(params, error)
        if (error.failed()) throw IOException(error.message())
        TorrentHandle(handle)
    }

    suspend fun remove(handle: TorrentHandle) {
        val infoHash = handle.infoHash().toHex()
        manager.remove(handle)
        waitUntilGone(infoHash)
    }

    private suspend fun waitUntilGone(infoHash: String) {
        val hash = Sha1Hash.parseHex(infoHash)
        withTimeoutOrNull(REMOVAL_TIMEOUT_MS) {
            while (manager.find(hash) != null) delay(REMOVAL_CHECK_MS)
        }
    }

    fun resumeData(handle: TorrentHandle): ByteArray =
        Vectors.byte_vector2bytes(libtorrent.write_resume_data_buf_ex(handle.swig().get_resume_data()))

    fun takeFileError(infoHash: String): String? = fileErrors.remove(infoHash)

    fun details(infoHash: String): TorrentDetails? {
        val handle = manager.find(Sha1Hash.parseHex(infoHash)) ?: return null
        val peers = handle.peerInfo().map {
            TorrentPeer(
                it.ip().removePrefix(ENDPOINT_SCHEME), it.client(), (it.progress() * 100).toInt(), it.downSpeed().toLong(), it.upSpeed().toLong(),
                it.totalDownload(), it.totalUpload()
            )
        }
        return TorrentDetails(peers, handle.trackers().map(::tracker), handle.fileProgress(), stats(handle))
    }

    fun addTrackers(infoHash: String, urls: List<String>) {
        addTrackers(manager.find(Sha1Hash.parseHex(infoHash)) ?: return, urls)
    }

    fun removeTracker(infoHash: String, url: String) {
        val handle = manager.find(Sha1Hash.parseHex(infoHash)) ?: return
        synchronized(trackerLock) { handle.replaceTrackers(handle.trackers().filter { relay.original(it.url()) != url }) }
    }

    fun refreshPeerFilter() = peerFilter.refresh { manager.swig().set_ip_filter(it) }

    fun connectPeer(infoHash: String, peer: TorrentPeerAddress): Boolean {
        refreshPeerFilter()
        if (peerFilter.blocks(peer.host)) return false
        manager.find(Sha1Hash.parseHex(infoHash))?.swig()?.connect_peer(tcp_endpoint(address.from_string(peer.host, error_code()), peer.port))
        return true
    }

    fun reannounce(infoHash: String) {
        val handle = manager.find(Sha1Hash.parseHex(infoHash)) ?: return
        handle.forceReannounce()
        handle.forceDHTAnnounce()
        handle.forceLSDAnnounce()
    }

    private fun stats(handle: TorrentHandle): TorrentStats {
        val status = handle.status(STATS_FLAGS)
        return TorrentStats(
            copiesAvailable = status.distributedCopies(),
            fullCopySeenAt = status.lastSeenComplete(),
            wastedBytes = status.totalFailedBytes() + status.totalRedundantBytes()
        )
    }

    private fun tracker(entry: AnnounceEntry): TorrentTracker {
        val announces = entry.endpoints().flatMap { listOf(it.infohashV1(), it.infohashV2()) }
        val state = when {
            announces.any { it.updating() } -> TorrentTrackerState.CONTACTING
            announces.any { it.swig().start_sent && it.isWorking } -> TorrentTrackerState.WORKING
            announces.any { it.fails() > 0 } -> TorrentTrackerState.FAILED
            else -> TorrentTrackerState.WAITING
        }
        return TorrentTracker(
            url = relay.original(entry.url()),
            state = state,
            seeders = announces.maxOfOrNull { it.swig().scrape_complete } ?: -1,
            leechers = announces.maxOfOrNull { it.swig().scrape_incomplete } ?: -1,
            message = announces.firstNotNullOfOrNull { announce -> announce.message().ifBlank { null } }.orEmpty()
        )
    }

    companion object {
        private const val FIRST_PORT = 49_152
        private const val LAST_PORT = 65_000
        private const val NO_LIMIT = -1
        private const val ENDPOINT_SCHEME = "tcp://"
        private const val SETTINGS_CHECK_MS = 2_000L
        private const val DHT_RESTART_MS = 300L
        private const val TRACKER_LIST_CHECK_MS = 15 * 60_000L
        private const val METADATA_CHECK_MS = 500L
        private const val REMOVAL_CHECK_MS = 50L
        private const val REMOVAL_TIMEOUT_MS = 15_000L
        private val ALERTS = Alert.ERROR_NOTIFICATION.or_(Alert.STATUS_NOTIFICATION).or_(Alert.STORAGE_NOTIFICATION)
        private val ACTIVE_FLAGS = TorrentFlags.UPDATE_SUBSCRIBE.or_(TorrentFlags.APPLY_IP_FILTER).or_(TorrentFlags.DUPLICATE_IS_ERROR)
        private val TRANSFER_FLAGS = ACTIVE_FLAGS.or_(TorrentFlags.NEED_SAVE_RESUME)
        private val STATS_FLAGS = TorrentHandle.QUERY_DISTRIBUTED_COPIES.or_(TorrentHandle.QUERY_LAST_SEEN_COMPLETE)
        private val METADATA_FLAGS = ACTIVE_FLAGS.or_(TorrentFlags.UPLOAD_MODE)

        fun start(context: Context): TorrentSession {
            val session = TorrentSession(context)
            try {
                session.open()
            } catch (e: Throwable) {
                session.relay.close()
                throw e
            }
            return session
        }
    }
}
