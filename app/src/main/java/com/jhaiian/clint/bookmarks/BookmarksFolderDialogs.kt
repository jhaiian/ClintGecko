package com.jhaiian.clint.bookmarks
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Storage

import com.jhaiian.clint.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogCancelFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType

@Composable
fun CreateBookmarkFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    busy: Boolean = false,
    failed: Boolean = false
) {
    var name by remember { mutableStateOf("") }

    ClintDialog(
        title = stringResource(R.string.bookmarks_new_folder_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(stringResource(R.string.bookmarks_folder_create), enabled = !busy && name.isNotBlank()) { if (name.isNotBlank()) onConfirm(name.trim()) }
            }
        }
    ) {
        if (failed) {
            Text(
                stringResource(R.string.bookmarks_create_folder_failed),
                color = LocalClintColors.current.colorError,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        ClintOutlinedTextField(
            enabled = !busy,
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.bookmarks_folder_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun CreateBookmarkDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, url: String) -> Unit,
    dialogTitle: String = stringResource(R.string.bookmarks_new_bookmark_title),
    confirmLabel: String = stringResource(R.string.action_add),
    initialTitle: String = "",
    initialUrl: String = ""
) {
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }

    ClintDialog(
        title = dialogTitle,
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(confirmLabel, enabled = url.isNotBlank()) { if (url.isNotBlank()) onConfirm(title.trim(), url.trim()) }
            }
        }
    ) {
        Column(Modifier.fillMaxWidth()) {
            ClintOutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.bookmarks_bookmark_title_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            ClintOutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(stringResource(R.string.bookmarks_bookmark_url_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun RenameBookmarkFolderDialog(
    folder: BookmarkFolder,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(folder.id) { mutableStateOf(folder.name) }

    ClintDialog(
        title = stringResource(R.string.bookmarks_rename_folder),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(stringResource(R.string.action_save), enabled = name.isNotBlank()) { if (name.isNotBlank()) onConfirm(name.trim()) }
            }
        }
    ) {
        ClintOutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.bookmarks_folder_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun SaveToFolderDialog(
    tree: List<FolderTreeEntry>,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
    onCreateFolder: suspend (String) -> Long?
) {
    var creating by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var createdId by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    if (creating) {
        CreateBookmarkFolderDialog(
            busy = busy,
            failed = failed,
            onDismiss = { if (!busy) creating = false },
            onConfirm = { name ->
                if (!busy) {
                    busy = true
                    scope.launch {
                        val id = onCreateFolder(name)
                        if (id != null) {
                            createdId = id
                            creating = false
                        }
                        failed = id == null
                        busy = false
                    }
                }
            }
        )
    } else {
        MoveToFolderDialog(
            tree = tree,
            onDismiss = onDismiss,
            onSelect = onSelect,
            title = stringResource(R.string.bookmarks_save_to_title),
            highlightedId = createdId,
            onNewFolder = {
                failed = false
                creating = true
            }
        )
    }
}

@Composable
fun MoveToFolderDialog(
    tree: List<FolderTreeEntry>,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
    title: String = stringResource(R.string.bookmarks_move_to_title),
    highlightedId: Long? = null,
    onNewFolder: (() -> Unit)? = null
) {
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { ClintDialogCancelFooter(onDismiss) }
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (onNewFolder != null) {
                MoveToFolderRow(
                    name = stringResource(R.string.bookmarks_new_folder_desc),
                    depth = 0,
                    icon = Icons.Filled.CreateNewFolder,
                    onClick = onNewFolder
                )
            }
            MoveToFolderRow(name = stringResource(R.string.bookmarks_title), depth = 0) { onSelect(null) }
            tree.forEach { entry ->
                MoveToFolderRow(
                    name = entry.folder.name,
                    depth = entry.depth + 1,
                    highlighted = entry.folder.id == highlightedId
                ) { onSelect(entry.folder.id) }
            }
        }
    }
}

@Composable
fun BookmarksFormatPickerDialog(
    title: String,
    onDismiss: () -> Unit,
    onSelectHtml: () -> Unit,
    onSelectSqlite: () -> Unit
) {
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { ClintDialogCancelFooter(onDismiss) }
    ) {
        Column(Modifier.fillMaxWidth()) {
            BookmarksFormatRow(
                icon = Icons.Filled.Description,
                name = stringResource(R.string.bookmarks_format_html),
                description = stringResource(R.string.bookmarks_format_html_desc),
                onClick = onSelectHtml
            )
            BookmarksFormatRow(
                icon = Icons.Filled.Storage,
                name = stringResource(R.string.bookmarks_format_sqlite),
                description = stringResource(R.string.bookmarks_format_sqlite_desc),
                onClick = onSelectSqlite
            )
        }
    }
}

@Composable
internal fun BookmarksFormatRow(icon: ImageVector, name: String, description: String, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 14.dp)) {
            Text(name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(description, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun MoveToFolderRow(
    name: String,
    depth: Int,
    icon: ImageVector = Icons.Filled.Folder,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (16 + depth * 20).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (highlighted) colors.primary else colors.iconTint, modifier = Modifier.size(20.dp))
        Text(
            name, color = if (highlighted) colors.primary else colors.onSurface, fontSize = 14.sp,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
