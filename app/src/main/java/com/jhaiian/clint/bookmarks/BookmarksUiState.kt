package com.jhaiian.clint.bookmarks

import com.jhaiian.clint.ui.listscreen.SelectionState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ListSortOrder

enum class BookmarksSortKey { TITLE, LAST_VISIT, DATE_ADDED }
enum class BookmarksImportExportMode { NONE, IMPORT, EXPORT }

sealed class BookmarkEntryKey {
    data class Folder(val id: Long) : BookmarkEntryKey()
    data class Item(val url: String) : BookmarkEntryKey()
}

class BookmarksUiState : SelectionState<BookmarkEntryKey>() {
    var allBookmarks by mutableStateOf<List<Bookmark>>(emptyList())
    var allFolders by mutableStateOf<List<BookmarkFolder>>(emptyList())
    var currentFolderId by mutableStateOf<Long?>(null)
    var isLoading by mutableStateOf(true)

    var searchQuery by mutableStateOf("")
    var isSearchMode by mutableStateOf(false)
    var sortKey by mutableStateOf(BookmarksSortKey.LAST_VISIT)
    var sortOrder by mutableStateOf(ListSortOrder.DESCENDING)

    var sortMenuOpen by mutableStateOf(false)
    var selectionOptionsMenuOpen by mutableStateOf(false)
    var selectionItemOptionsMenuOpen by mutableStateOf(false)
    var moreMenuOpen by mutableStateOf(false)
    var importExportMode by mutableStateOf(BookmarksImportExportMode.NONE)

    var isFabMenuOpen by mutableStateOf(false)
    var newFolderDialogOpen by mutableStateOf(false)
    var newBookmarkDialogOpen by mutableStateOf(false)
    var renameFolderTarget by mutableStateOf<BookmarkFolder?>(null)
    var moveDialogOpen by mutableStateOf(false)
    var moveDialogTree by mutableStateOf<List<FolderTreeEntry>>(emptyList())

    var deleteConfirm by mutableStateOf<ConfirmDialogConfig?>(null)

    val selectedFolderIds get() = selectedKeys.filterIsInstance<BookmarkEntryKey.Folder>().map { it.id }.toSet()
    val selectedItemUrls get() = selectedKeys.filterIsInstance<BookmarkEntryKey.Item>().map { it.url }.toSet()

    fun navigateUp() {
        val current = currentFolderId ?: return
        currentFolderId = allFolders.find { it.id == current }?.parentId
    }
}
