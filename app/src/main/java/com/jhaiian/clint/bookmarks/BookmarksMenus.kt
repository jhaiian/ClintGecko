package com.jhaiian.clint.bookmarks
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import com.jhaiian.clint.ui.ClintDropdownMenu
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.SwapVert

import com.jhaiian.clint.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.listscreen.ListSortOrder
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.material.icons.Icons

@Composable
fun BookmarksSortMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    sortKey: BookmarksSortKey,
    sortOrder: ListSortOrder,
    onSortByTitle: () -> Unit,
    onSortByLastVisit: () -> Unit,
    onSortByDateAdded: () -> Unit,
    onSortAscending: () -> Unit,
    onSortDescending: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.Abc, stringResource(R.string.history_sort_by_title), sortKey == BookmarksSortKey.TITLE) {
            onDismiss(); onSortByTitle()
        }
        ListMenuItem(Icons.Filled.DateRange, stringResource(R.string.history_sort_by_last_visit), sortKey == BookmarksSortKey.LAST_VISIT) {
            onDismiss(); onSortByLastVisit()
        }
        ListMenuItem(Icons.Filled.BookmarkBorder, stringResource(R.string.bookmarks_sort_by_date_added), sortKey == BookmarksSortKey.DATE_ADDED) {
            onDismiss(); onSortByDateAdded()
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
fun BookmarksMoreMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onImportClick: () -> Unit,
    onExportClick: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.FileUpload, stringResource(R.string.bookmarks_import), checked = false) {
            onDismiss(); onImportClick()
        }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.FileDownload, stringResource(R.string.bookmarks_export), checked = false) {
            onDismiss(); onExportClick()
        }
    }
}

@Composable
fun BookmarksSelectionOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onDeselectAll: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.Check, stringResource(R.string.history_select_all), checked = false) {
            onDismiss(); onSelectAll()
        }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.SwapVert, stringResource(R.string.history_invert_selection), checked = false) {
            onDismiss(); onInvertSelection()
        }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.Close, stringResource(R.string.history_deselect_all), checked = false) {
            onDismiss(); onDeselectAll()
        }
    }
}

@Composable
fun BookmarksSelectionItemOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onMoveTo: () -> Unit,
    showRename: Boolean,
    onRename: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.AutoMirrored.Filled.DriveFileMove, stringResource(R.string.bookmarks_move_to), checked = false) {
            onDismiss(); onMoveTo()
        }
        if (showRename) {
            HorizontalDivider(color = colors.divider)
            ListMenuItem(Icons.Filled.Edit, stringResource(R.string.bookmarks_rename_folder), checked = false) {
                onDismiss(); onRename()
            }
        }
    }
}

class BookmarkRowActions(
    val openTabLabel: Int,
    val openIncognitoLabel: Int,
    val onOpen: ((incognito: Boolean) -> Unit)?,
    val onSelect: () -> Unit,
    val onEdit: () -> Unit,
    val onMove: () -> Unit,
    val onDelete: () -> Unit
)

@Composable
fun BookmarksRowMenuButton(actions: BookmarkRowActions) {
    val colors = LocalClintColors.current
    var expanded by remember { mutableStateOf(false) }
    fun pick(action: () -> Unit) {
        expanded = false
        action()
    }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.history_more_options), tint = colors.iconTint)
        }
        ClintDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            ListMenuItem(Icons.Filled.CheckCircle, stringResource(R.string.bookmarks_menu_select), checked = false) {
                pick(actions.onSelect)
            }
            HorizontalDivider(color = colors.divider)
            ListMenuItem(Icons.Filled.Edit, stringResource(R.string.action_edit), checked = false) {
                pick(actions.onEdit)
            }
            HorizontalDivider(color = colors.divider)
            ListMenuItem(Icons.AutoMirrored.Filled.DriveFileMove, stringResource(R.string.bookmarks_move_to), checked = false) {
                pick(actions.onMove)
            }
            actions.onOpen?.let { onOpen ->
                HorizontalDivider(color = colors.divider)
                ListMenuItem(Icons.AutoMirrored.Filled.OpenInNew, stringResource(actions.openTabLabel), checked = false) {
                    pick { onOpen(false) }
                }
                HorizontalDivider(color = colors.divider)
                ListMenuItem(Icons.Filled.VisibilityOff, stringResource(actions.openIncognitoLabel), checked = false) {
                    pick { onOpen(true) }
                }
            }
            HorizontalDivider(color = colors.divider)
            ListMenuItem(Icons.Filled.Delete, stringResource(R.string.action_delete), checked = false) {
                pick(actions.onDelete)
            }
        }
    }
}
