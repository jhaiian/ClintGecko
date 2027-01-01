package com.jhaiian.clint.downloads
import com.jhaiian.clint.ui.ClintDropdownMenu
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile

import com.jhaiian.clint.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.listscreen.ListSortOrder
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.material.icons.Icons

@Composable
fun DownloadsSortMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    sortKey: DownloadSortKey,
    sortOrder: ListSortOrder,
    onSortByName: () -> Unit,
    onSortByDate: () -> Unit,
    onSortBySize: () -> Unit,
    onSortByStatus: () -> Unit,
    onSortAscending: () -> Unit,
    onSortDescending: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.Abc, stringResource(R.string.downloads_sort_by_name), sortKey == DownloadSortKey.NAME) {
            onDismiss(); onSortByName()
        }
        ListMenuItem(Icons.Filled.DateRange, stringResource(R.string.downloads_sort_by_date), sortKey == DownloadSortKey.DATE) {
            onDismiss(); onSortByDate()
        }
        ListMenuItem(Icons.Filled.FormatSize, stringResource(R.string.downloads_sort_by_size), sortKey == DownloadSortKey.SIZE) {
            onDismiss(); onSortBySize()
        }
        ListMenuItem(Icons.Filled.SwapVert, stringResource(R.string.downloads_sort_by_status), sortKey == DownloadSortKey.STATUS) {
            onDismiss(); onSortByStatus()
        }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.ArrowUpward, stringResource(R.string.history_sort_ascending), sortOrder == ListSortOrder.ASCENDING) {
            onDismiss(); onSortAscending()
        }
        ListMenuItem(Icons.Filled.ArrowDownward, stringResource(R.string.history_sort_descending), sortOrder == ListSortOrder.DESCENDING) {
            onDismiss(); onSortDescending()
        }
    }
}

@Composable
fun DownloadsOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onResumeAll: () -> Unit,
    onPauseAll: () -> Unit,
    onSettings: () -> Unit,
    onGrabber: () -> Unit,
    onFeeds: (() -> Unit)? = null,
    onCreateTorrent: (() -> Unit)? = null,
    onDownloadLog: (() -> Unit)? = null
) {
    val colors = LocalClintColors.current
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.PlayArrow, stringResource(R.string.downloads_resume_all), false) { onDismiss(); onResumeAll() }
        ListMenuItem(Icons.Filled.Pause, stringResource(R.string.downloads_pause_all), false) { onDismiss(); onPauseAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.TravelExplore, stringResource(R.string.menu_grabber), false) { onDismiss(); onGrabber() }
        if (onFeeds != null) {
            ListMenuItem(Icons.Filled.RssFeed, stringResource(R.string.torrent_feeds_title), false) { onDismiss(); onFeeds() }
        }
        if (onCreateTorrent != null) {
            ListMenuItem(Icons.Filled.UploadFile, stringResource(R.string.torrent_create_title), false) { onDismiss(); onCreateTorrent() }
        }
        if (onDownloadLog != null) {
            ListMenuItem(Icons.Filled.BugReport, stringResource(R.string.download_log_title), false) { onDismiss(); onDownloadLog() }
        }
        ListMenuItem(Icons.Filled.Settings, stringResource(R.string.download_settings_title), false) { onDismiss(); onSettings() }
    }
}

data class DownloadItemActions(
    val onOpen: (DownloadItem) -> Unit,
    val onShare: (DownloadItem) -> Unit,
    val onOpenFolder: (DownloadItem) -> Unit,
    val onRename: (DownloadItem) -> Unit,
    val onRedownload: (DownloadItem) -> Unit,
    val onRedownloadOptions: (DownloadItem) -> Unit,
    val onChangeSettings: (DownloadItem) -> Unit,
    val onUpdateLink: (DownloadItem) -> Unit,
    val onUpdateLinkInBrowser: (DownloadItem) -> Unit,
    val onRemove: (DownloadItem) -> Unit,
    val onCopyLink: (DownloadItem) -> Unit,
    val onCopyFilename: (DownloadItem) -> Unit,
    val onCopyPath: (DownloadItem) -> Unit,
    val onProperties: (DownloadItem) -> Unit,
    val onPlayWithLucky: (DownloadItem) -> Unit = {},
    val onTorrentDetails: (DownloadItem) -> Unit = {}
)

@Composable
fun DownloadItemOptionsMenu(
    expanded: Boolean,
    item: DownloadItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onOpenFolder: () -> Unit,
    onRename: () -> Unit,
    onRedownload: () -> Unit,
    onRedownloadOptions: () -> Unit,
    onChangeSettings: () -> Unit,
    onUpdateLink: () -> Unit,
    onUpdateLinkInBrowser: () -> Unit,
    onRemove: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyFilename: () -> Unit,
    onCopyPath: () -> Unit,
    onProperties: () -> Unit
) {
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.action_open), false) { onDismiss(); onOpen() }
        ListMenuItem(Icons.Filled.Share, stringResource(R.string.download_menu_share), false) { onDismiss(); onShare() }
        ListMenuItem(Icons.Filled.Folder, stringResource(R.string.download_menu_open_folder), false) { onDismiss(); onOpenFolder() }
        if (item.status == DownloadStatus.COMPLETE) {
            ListMenuItem(Icons.Filled.Edit, stringResource(R.string.download_menu_rename), false) { onDismiss(); onRename() }
        }
        ListMenuItem(Icons.Filled.Refresh, stringResource(R.string.download_menu_redownload), false) { onDismiss(); onRedownload() }
        ListMenuItem(Icons.Filled.Download, stringResource(R.string.download_menu_redownload_options), false) { onDismiss(); onRedownloadOptions() }
        if (item.status in DownloadStatus.NOT_FINISHED) {
            ListMenuItem(Icons.Filled.Tune, stringResource(R.string.download_menu_change_settings), false) { onDismiss(); onChangeSettings() }
        }
        if (item.status != DownloadStatus.COMPLETE && item.mega == null) {
            ListMenuItem(Icons.Filled.Link, stringResource(R.string.download_menu_update_link), false) { onDismiss(); onUpdateLink() }
            ListMenuItem(Icons.Filled.Language, stringResource(R.string.download_menu_update_link_in_browser), false) { onDismiss(); onUpdateLinkInBrowser() }
        }
        ListMenuItem(Icons.Filled.Delete, stringResource(R.string.download_menu_remove), false) { onDismiss(); onRemove() }
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.download_menu_copy_link), false) { onDismiss(); onCopyLink() }
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.download_menu_copy_filename), false) { onDismiss(); onCopyFilename() }
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.download_menu_copy_path), false) { onDismiss(); onCopyPath() }
        ListMenuItem(Icons.Filled.Info, stringResource(R.string.download_menu_properties), false) { onDismiss(); onProperties() }
    }
}

@Composable
fun DownloadsMultiItemOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRedownload: () -> Unit,
    onRemove: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyFilename: () -> Unit,
    onCopyPath: () -> Unit
) {
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.Refresh, stringResource(R.string.download_menu_redownload), false) { onDismiss(); onRedownload() }
        ListMenuItem(Icons.Filled.Delete, stringResource(R.string.download_menu_remove), false) { onDismiss(); onRemove() }
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.download_menu_copy_link), false) { onDismiss(); onCopyLink() }
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.download_menu_copy_filename), false) { onDismiss(); onCopyFilename() }
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.download_menu_copy_path), false) { onDismiss(); onCopyPath() }
    }
}
