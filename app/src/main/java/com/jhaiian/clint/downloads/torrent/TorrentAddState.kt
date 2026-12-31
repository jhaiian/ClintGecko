package com.jhaiian.clint.downloads.torrent

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadPlacement
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface TorrentAddPhase {
    data class Loading(val peers: SwarmCount = SwarmCount()) : TorrentAddPhase
    data object WaitingForVpn : TorrentAddPhase
    class Failed(val message: String) : TorrentAddPhase
    class AlreadyAdded(val name: String) : TorrentAddPhase
    class Ready(val metadata: TorrentMetadata, val rows: List<TorrentTreeRow>) : TorrentAddPhase
}

internal class TorrentRequest(
    val source: TorrentSource,
    val name: String,
    val totalBytes: Long,
    val biggestFileBytes: Long,
    val metadata: TorrentMetadata?
)

@Stable
internal class TorrentAddState(
    private val activity: ClintActivity,
    private val origin: TorrentOrigin,
    val replaces: DownloadItem?
) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
    private val magnet = (origin as? TorrentOrigin.Magnet)?.magnet

    val questions = TorrentQuestions()
    val categorizeEnabled = replaces?.categorizeEnabled ?: DownloadCategories.isEnabled(activity)

    var phase by mutableStateOf<TorrentAddPhase>(TorrentAddPhase.Loading())
        private set
    var attempt by mutableIntStateOf(0)
        private set
    var noticeAccepted by mutableStateOf(prefs[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN])
        private set
    var priorities by mutableStateOf(emptyList<TorrentFilePriority>())
        private set
    val selected: Set<Int> by derivedStateOf {
        priorities.indices.filterTo(HashSet()) { priorities[it] != TorrentFilePriority.SKIP }
    }
    var submitting by mutableStateOf(false)
        private set

    var locationMode by mutableStateOf(replaces?.locationMode ?: prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE])
    var customUri by mutableStateOf(
        (replaces?.customLocationUri ?: prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null))?.let { Uri.parse(it) }
    )
    var unmeteredOnly by mutableStateOf(replaces?.unmeteredOnly ?: prefs[DownloadSettingsKeys.TORRENT_UNMETERED_ONLY])

    var order by mutableStateOf(
        replaces?.torrent?.order ?: TorrentPieceOrder(
            sequential = prefs[DownloadSettingsKeys.TORRENT_SEQUENTIAL],
            edgesFirst = prefs[DownloadSettingsKeys.TORRENT_EDGES_FIRST]
        )
    )

    val ready: TorrentAddPhase.Ready? get() = phase as? TorrentAddPhase.Ready

    val canAddUnseen: Boolean
        get() = magnet != null && (phase is TorrentAddPhase.Loading || phase == TorrentAddPhase.WaitingForVpn)

    val hasOptions: Boolean get() = canAddUnseen || ready != null

    val folder: Uri? get() = customUri.takeIf { locationMode == DownloadSettingsKeys.MODE_CUSTOM }

    val canSubmit: Boolean
        get() = !submitting && (canAddUnseen || selected.isNotEmpty()) &&
            (locationMode != DownloadSettingsKeys.MODE_CUSTOM || customUri != null)

    val name: String?
        get() = when (val current = phase) {
            is TorrentAddPhase.Ready -> current.metadata.name
            is TorrentAddPhase.AlreadyAdded -> null
            else -> replaces?.filename ?: magnet?.name
        }

    suspend fun load() {
        phase = TorrentAddPhase.Loading()
        phase = try {
            magnet?.let { addedAlready(it.infoHash) } ?: read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            TorrentAddPhase.Failed(TorrentErrors.failure(activity, e).message)
        }
    }

    fun retry() {
        attempt++
    }

    fun acceptNotice(vpnOnly: Boolean) {
        prefs[DownloadSettingsKeys.TORRENT_VPN_ONLY] = vpnOnly
        prefs[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN] = true
        TorrentNetwork.reconcile(activity)
        noticeAccepted = true
    }

    fun select(positions: Iterable<Int>, value: Boolean) {
        prioritize(if (value) positions - selected else positions, if (value) TorrentFilePriority.NORMAL else TorrentFilePriority.SKIP)
    }

    fun prioritize(positions: Iterable<Int>, priority: TorrentFilePriority) {
        priorities = priorities.toMutableList().apply { positions.forEach { this[it] = priority } }
    }

    fun placement(): DownloadPlacement = DownloadPlacement.of(
        activity,
        DownloadItem(
            id = 0, url = "", filename = "", userAgent = "",
            locationMode = locationMode, customLocationUri = folder?.toString(), categorizeEnabled = categorizeEnabled
        )
    )

    fun request(): TorrentRequest? {
        val metadata = ready?.metadata
        if (metadata != null) {
            val sizes = metadata.files.filterIndexed { position, _ -> position in selected }.map { it.size }
            return TorrentRequest(metadata.source(priorities).copy(order = order), TorrentPaths.rootName(metadata), sizes.sum(), sizes.max(), metadata)
        }
        val link = magnet?.takeIf { canAddUnseen } ?: return null
        return TorrentRequest(
            source = (replaces?.torrent?.unplaced() ?: TorrentSource(infoHash = link.infoHash, magnet = link.link)).copy(order = order),
            name = replaces?.filename ?: link.name,
            totalBytes = replaces?.totalBytes ?: -1L,
            biggestFileBytes = -1L,
            metadata = null
        )
    }

    fun stopsForDuplicate(infoHash: String): Boolean {
        phase = addedAlready(infoHash) ?: return false
        return true
    }

    suspend fun submit(startPaused: Boolean): String? {
        submitting = true
        return try {
            TorrentAddFlow(activity, this).add(startPaused)
        } finally {
            submitting = false
        }
    }

    private fun addedAlready(infoHash: String): TorrentAddPhase.AlreadyAdded? =
        ClintDownloadManager.findActiveTorrent(infoHash, exceptId = replaces?.id)?.let { TorrentAddPhase.AlreadyAdded(it.filename) }

    private suspend fun read(): TorrentAddPhase {
        val metadata = TorrentOriginReader.read(activity, origin, ::showSwarm)
        addedAlready(metadata.infoHash)?.let { return it }
        priorities = initialPriorities(metadata)
        return TorrentAddPhase.Ready(metadata, withContext(Dispatchers.Default) { TorrentTree.rows(metadata) })
    }

    private fun showSwarm(swarm: TorrentSwarm) {
        phase = if (TorrentNetwork.lacksVpn(activity)) TorrentAddPhase.WaitingForVpn else TorrentAddPhase.Loading(swarm.peers)
    }

    private fun initialPriorities(metadata: TorrentMetadata): List<TorrentFilePriority> {
        val count = metadata.files.size
        return replaces?.torrent?.takeIf { it.fileCount == count }?.filePriorities(count) ?: List(count) { TorrentFilePriority.NORMAL }
    }
}
