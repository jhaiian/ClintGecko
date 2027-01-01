package com.jhaiian.clint.downloads

import com.jhaiian.clint.ui.listscreen.SelectionState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.ui.listscreen.ListSortOrder
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig

enum class DownloadSortKey { NAME, DATE, SIZE, STATUS }

enum class DownloadsSection { QUEUE, LIBRARY }

class DownloadsUiState : SelectionState<Int>() {
    var section by mutableStateOf(DownloadsSection.QUEUE)
    var sectionInitialized by mutableStateOf(false)
    internal var libraryFilter by mutableStateOf<LibraryFilter?>(null)
    var libraryViewMode by mutableStateOf(LibraryViewMode.Default)
    var appearance by mutableStateOf(DownloadAppearance())
    var libraryViewModeDialogOpen by mutableStateOf(false)
    var expandedIds by mutableStateOf<Set<Int>>(emptySet())
    var sheetItemId by mutableStateOf<Int?>(null)
    var logViewerId by mutableStateOf<Int?>(null)
    var torrentCreatorOpen by mutableStateOf(false)
    var torrentDetailsId by mutableStateOf<Int?>(null)
    var selectionSheetOpen by mutableStateOf(false)

    var searchQuery by mutableStateOf("")
    var isSearchMode by mutableStateOf(false)
    var sortKey by mutableStateOf(DownloadSortKey.DATE)
    var sortOrder by mutableStateOf(ListSortOrder.DESCENDING)

    var sortMenuOpen by mutableStateOf(false)
    var overflowMenuOpen by mutableStateOf(false)
    var selectionOptionsMenuOpen by mutableStateOf(false)
    var multiItemOptionsMenuOpen by mutableStateOf(false)

    var deleteConfirmItems by mutableStateOf<List<DownloadItem>?>(null)

    var deleteProgress by mutableStateOf<DeleteProgress?>(null)

    var renameItem by mutableStateOf<DownloadItem?>(null)
    var propertiesItem by mutableStateOf<DownloadItem?>(null)
    var changeSettingsItem by mutableStateOf<DownloadItem?>(null)
    var updateLinkItem by mutableStateOf<DownloadItem?>(null)
    var manualDownloadDialogOpen by mutableStateOf(false)
    var manualDownloadPrefillUrl by mutableStateOf<String?>(null)
    var manualDownloadSession by mutableStateOf<IncomingDownloadSession?>(null)

    var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)
    var conflictDialogRequest by mutableStateOf<DownloadConflictDialogRequest?>(null)

    fun openManualDownload(url: String, session: IncomingDownloadSession? = null) {
        manualDownloadPrefillUrl = url
        manualDownloadSession = session
        manualDownloadDialogOpen = true
    }

    fun closeManualDownload() {
        manualDownloadDialogOpen = false
        manualDownloadPrefillUrl = null
        manualDownloadSession = null
    }

    fun toggleExpanded(id: Int) {
        expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
    }
}

data class DeleteProgress(val done: Int, val total: Int)
