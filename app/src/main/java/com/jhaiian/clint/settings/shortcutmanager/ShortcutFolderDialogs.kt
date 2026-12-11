package com.jhaiian.clint.settings.shortcutmanager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.ClintRadioButton
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
internal fun MoveToFolderDialog(
    folders: List<String>,
    current: String?,
    onMove: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by rememberSaveable { mutableStateOf(current) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf("") }

    ClintDialog(
        title = stringResource(R.string.shortcut_manager_move_to_folder),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.shortcut_folder_move),
                positiveEnabled = !creating || newName.isNotBlank(),
                onPositive = { onMove(if (creating) newName else selected) }
            )
        }
    ) {
        FolderOption(stringResource(R.string.shortcut_folder_none), !creating && selected == null) {
            creating = false
            selected = null
        }
        folders.forEach { folder ->
            FolderOption(folder, !creating && selected == folder) {
                creating = false
                selected = folder
            }
        }
        FolderNameField(
            value = newName,
            onValueChange = {
                newName = it
                creating = true
            },
            label = stringResource(R.string.shortcut_folder_new),
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                .onFocusChanged { if (it.isFocused) creating = true }
        )
    }
}

@Composable
internal fun RenameFolderDialog(
    folder: String,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(folder) }

    ClintDialog(
        title = stringResource(R.string.shortcut_folder_rename),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.shortcut_folder_rename_action),
                positiveEnabled = name.isNotBlank(),
                onPositive = { onRename(name) }
            )
        }
    ) {
        FolderNameField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.shortcut_folder_name),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun FolderNameField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier) {
    ClintOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun FolderOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ClintRadioButton(selected = selected)
        Text(
            label,
            color = colors.onSurface,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
