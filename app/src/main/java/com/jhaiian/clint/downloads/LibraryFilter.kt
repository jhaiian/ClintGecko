package com.jhaiian.clint.downloads

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R

internal sealed interface LibraryFilter {

    fun matches(item: DownloadItem): Boolean

    data object Seeding : LibraryFilter {
        override fun matches(item: DownloadItem) = item.torrent?.seeding == true
    }

    data object Torrents : LibraryFilter {
        override fun matches(item: DownloadItem) = item.isTorrent
    }

    data class Kind(val kind: DownloadFileKind) : LibraryFilter {
        override fun matches(item: DownloadItem) = downloadFileKind(item) == kind
    }

    companion object {
        val all: List<LibraryFilter> = listOf<LibraryFilter>(Seeding, Torrents) + DownloadFileKind.values().map(::Kind)

        fun counts(items: List<DownloadItem>): Map<LibraryFilter, Int> = buildMap {
            put(Seeding, items.count(Seeding::matches))
            put(Torrents, items.count(Torrents::matches))
            items.groupingBy { downloadFileKind(it) }.eachCount().forEach { (kind, count) -> put(Kind(kind), count) }
        }
    }
}

@Composable
internal fun libraryFilterLabel(filter: LibraryFilter): String = when (filter) {
    LibraryFilter.Seeding -> stringResource(R.string.torrent_status_seeding)
    LibraryFilter.Torrents -> stringResource(R.string.torrent_settings_title)
    is LibraryFilter.Kind -> kindLabel(filter.kind)
}

internal fun libraryFilterIcon(filter: LibraryFilter): ImageVector = when (filter) {
    LibraryFilter.Seeding -> Icons.Filled.Upload
    LibraryFilter.Torrents -> Icons.Filled.Hub
    is LibraryFilter.Kind -> downloadKindIcon(filter.kind)
}
