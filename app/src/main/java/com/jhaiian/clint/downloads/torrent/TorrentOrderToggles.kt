package com.jhaiian.clint.downloads.torrent

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadDialogToggle

@Composable
internal fun TorrentOrderToggles(order: TorrentPieceOrder, onChange: (TorrentPieceOrder) -> Unit) {
    DownloadDialogToggle(
        title = stringResource(R.string.torrent_sequential_title),
        summary = stringResource(R.string.torrent_sequential_summary),
        checked = order.sequential,
        onToggle = { onChange(order.copy(sequential = !order.sequential)) }
    )
    DownloadDialogToggle(
        title = stringResource(R.string.torrent_edges_first_title),
        summary = stringResource(R.string.torrent_edges_first_summary),
        checked = order.edgesFirst,
        onToggle = { onChange(order.copy(edgesFirst = !order.edgesFirst)) }
    )
}
