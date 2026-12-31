package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadStatus
import java.io.File

internal class TorrentFileProgress(
    val path: String,
    val size: Long,
    val savedBytes: Long,
    val file: File,
    val priority: TorrentFilePriority?
) {
    val name: String get() = path.substringAfterLast('/')
    val folder: String get() = TorrentStorage.insideRoot(path).substringBeforeLast('/', "")
    val isDone: Boolean get() = savedBytes >= size
}

internal class TorrentSnapshot(
    val files: List<TorrentFileProgress> = emptyList(),
    val peers: List<TorrentPeer> = emptyList(),
    val trackers: List<TorrentTracker> = emptyList(),
    val about: TorrentAbout? = null,
    val stats: TorrentStats? = null
) {
    val isRunning: Boolean get() = stats != null
}

internal class TorrentInspector(private val context: Context) {

    private var metadata: TorrentMetadata? = null

    fun inspect(download: DownloadItem): TorrentSnapshot {
        val source = download.torrent ?: return TorrentSnapshot()
        val known = metadata ?: TorrentStore.readMetadata(context, source.infoHash).also { metadata = it }
        val live = TorrentEngine.details(source.infoHash)
        return TorrentSnapshot(
            files = known?.let { files(download, source, it, live?.fileProgress) }.orEmpty(),
            peers = live?.peers.orEmpty().sortedByDescending { it.downloadBytesPerSec + it.uploadBytesPerSec },
            trackers = (live?.trackers ?: known?.let { idleTrackers(source, it) }).orEmpty().sortedBy { it.state },
            about = known?.about,
            stats = live?.stats
        )
    }

    private fun idleTrackers(source: TorrentSource, metadata: TorrentMetadata): List<TorrentTracker> =
        TorrentTrackers.forTorrent(context, metadata.trackers, metadata.about.isPrivate, source)
            .map { (url, _) -> TorrentTracker(url, TorrentTrackerState.WAITING, seeders = -1, leechers = -1, message = "") }

    fun openable(download: DownloadItem, file: TorrentFileProgress): DownloadItem {
        val finished = download.copy(status = DownloadStatus.COMPLETE, filename = file.name, torrent = null, torrentLive = null)
        val moved = download.contentUri ?: return finished.copy(file = file.file)
        if (download.torrent?.multiFile != true) return finished
        val document = runCatching { SafFolder(context, Uri.parse(moved)).find(TorrentStorage.insideRoot(file.path)) }.getOrNull()
        return finished.copy(file = null, contentUri = document?.toString())
    }

    private fun files(download: DownloadItem, source: TorrentSource, metadata: TorrentMetadata, live: LongArray?): List<TorrentFileProgress> {
        val isDownloaded = download.status == DownloadStatus.COMPLETE || source.downloaded
        val saved = if (isDownloaded || live != null) emptyMap() else savedProgress(download.id, metadata)
        val placed = source.copy(rootName = rootName(download, source, metadata))
        val priorities = if (download.canPrioritizeFiles) source.filePriorities(metadata.files.size) else emptyList()
        val listed = if (download.canPrioritizeFiles) TorrentStorage.allFiles(placed, metadata) else TorrentStorage.files(placed, metadata)
        return listed.mapIndexed { position, stored ->
            val bytes = when {
                isDownloaded -> stored.size
                live != null -> live.getOrElse(stored.index) { 0L }
                else -> saved[stored.index] ?: 0L
            }
            TorrentFileProgress(stored.path, stored.size, bytes, stored.file, priorities.getOrNull(position))
        }
    }

    private fun savedProgress(id: Int, metadata: TorrentMetadata): Map<Int, Long> =
        TorrentStore.readResume(context, id)?.let { metadata.savedProgress(it) }.orEmpty()

    private fun rootName(download: DownloadItem, source: TorrentSource, metadata: TorrentMetadata): String = when {
        !source.multiFile -> download.filename
        source.isPlaced -> source.rootName
        else -> TorrentPaths.rootName(metadata)
    }
}
