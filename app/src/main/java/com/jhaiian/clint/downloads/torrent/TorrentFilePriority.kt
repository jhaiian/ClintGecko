package com.jhaiian.clint.downloads.torrent

import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadStatus

internal enum class TorrentFilePriority(val level: Byte, @StringRes val label: Int) {
    SKIP(0, R.string.torrent_priority_skip),
    NORMAL(4, R.string.torrent_priority_normal),
    HIGH(6, R.string.torrent_priority_high),
    MAXIMUM(7, R.string.torrent_priority_maximum)
}

internal fun TorrentSource.filePriorities(count: Int): List<TorrentFilePriority> {
    val selected = TorrentSelection.decode(selection, count)
    val high = TorrentSelection.parse(highFiles, count)
    val maximum = TorrentSelection.parse(maximumFiles, count)
    return List(count) {
        when {
            !selected[it] -> TorrentFilePriority.SKIP
            maximum[it] -> TorrentFilePriority.MAXIMUM
            high[it] -> TorrentFilePriority.HIGH
            else -> TorrentFilePriority.NORMAL
        }
    }
}

internal fun TorrentSource.withFilePriorities(priorities: List<TorrentFilePriority>): TorrentSource {
    fun filesAt(priority: TorrentFilePriority) = TorrentSelection.ranges(BooleanArray(priorities.size) { priorities[it] == priority })
    return copy(
        selection = TorrentSelection.encode(BooleanArray(priorities.size) { priorities[it] != TorrentFilePriority.SKIP }),
        selectedCount = priorities.count { it != TorrentFilePriority.SKIP },
        highFiles = filesAt(TorrentFilePriority.HIGH),
        maximumFiles = filesAt(TorrentFilePriority.MAXIMUM)
    )
}

internal val DownloadItem.canPrioritizeFiles: Boolean
    get() = torrent != null && torrent.hasMetadata && !torrent.downloaded && torrent.fileCount > 1 &&
        status != DownloadStatus.COMPLETE && status !in DownloadStatus.PROCESSING_PHASE

internal fun DownloadItem.withFilePriority(
    files: List<TorrentFileProgress>,
    file: TorrentFileProgress,
    priority: TorrentFilePriority
): DownloadItem {
    val source = torrent?.takeIf { canPrioritizeFiles && it.fileCount == files.size } ?: return this
    val priorities = source.filePriorities(files.size).toMutableList()
    priorities[files.indexOf(file)] = priority
    val chosen = files.filterIndexed { position, _ -> priorities[position] != TorrentFilePriority.SKIP }
    if (chosen.isEmpty()) return this
    return copy(
        torrent = source.withFilePriorities(priorities),
        totalBytes = chosen.sumOf { it.size },
        bytesDownloaded = chosen.sumOf { it.savedBytes }
    )
}
