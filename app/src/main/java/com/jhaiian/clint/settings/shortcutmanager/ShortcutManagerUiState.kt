package com.jhaiian.clint.settings.shortcutmanager

import com.jhaiian.clint.ui.listscreen.SelectionState
import com.jhaiian.clint.browser.dialogs.CreateShortcutRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ListSortOrder

enum class ShortcutSortKey(val key: String) {
    CUSTOM("custom"), NAME("name"), CREATED("created"), LAST_OPENED("last_opened");

    companion object {
        fun of(key: String?): ShortcutSortKey = entries.firstOrNull { it.key == key } ?: CREATED
    }
}

class ShortcutManagerUiState : SelectionState<String>() {
    var shortcuts by mutableStateOf<List<WebAppShortcut>>(emptyList())
    var pinnedIds by mutableStateOf<Set<String>>(emptySet())
    var pinSupported by mutableStateOf(true)
    var iconRevision by mutableStateOf(0)
    var confirmDialog by mutableStateOf<ConfirmDialogConfig?>(null)

    var searchQuery by mutableStateOf("")
    var isSearchMode by mutableStateOf(false)
    var sortKey by mutableStateOf(ShortcutSortKey.CREATED)
    var sortOrder by mutableStateOf(ListSortOrder.DESCENDING)
    var sortMenuOpen by mutableStateOf(false)
    var overflowMenuOpen by mutableStateOf(false)

    var folderFilter by mutableStateOf<String?>(null)
    var moveToFolderIds by mutableStateOf<List<String>?>(null)
    var renamingFolder by mutableStateOf<String?>(null)
    var createRequest by mutableStateOf<CreateShortcutRequest?>(null)

    var selectionOptionsMenuOpen by mutableStateOf(false)
    var deleteConfirm by mutableStateOf<ConfirmDialogConfig?>(null)

    val folders: List<String>
        get() = shortcuts.mapNotNull { it.folder }.distinct().sortedBy { it.lowercase() }

    val missingFromHomeScreen: List<WebAppShortcut>
        get() = if (pinSupported) shortcuts.filter { it.id !in pinnedIds } else emptyList()

    fun closeSearch() {
        isSearchMode = false
        searchQuery = ""
    }
}
