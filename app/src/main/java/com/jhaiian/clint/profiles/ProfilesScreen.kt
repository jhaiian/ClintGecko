package com.jhaiian.clint.profiles

import com.jhaiian.clint.ui.ClintDropdownMenu
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.ui.ClintCheckbox
import com.jhaiian.clint.ui.ClintColorSwatchGrid

@Composable
internal fun ProfileAvatar(name: String, color: Int, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(Color(color)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontSize = (sizeDp * 0.45f).sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun ProfilesScreen(
    profiles: List<BrowserProfile>,
    supported: Boolean,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onCreate: (String, Int, Boolean) -> Unit,
    onUpdate: (String, String, Int, Boolean) -> Unit,
    onClearData: (BrowserProfile) -> Unit,
    onDelete: (BrowserProfile) -> ProfileDeleteResult,
    activeId: String,
    onSwitch: (String) -> Unit
) {
    val colors = LocalClintColors.current
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BrowserProfile?>(null) }
    var clearing by remember { mutableStateOf<BrowserProfile?>(null) }
    var deleting by remember { mutableStateOf<BrowserProfile?>(null) }
    var inUse by remember { mutableStateOf<BrowserProfile?>(null) }

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                GlassTopBar(colors.surface, elevation = 4.dp) {
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).padding(start = 4.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onExit) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = colors.onSurface)
                        }
                        Text(
                            text = stringResource(R.string.profiles_title),
                            color = colors.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                    }
                }
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }
        ) { topInset ->
            Box(Modifier.fillMaxSize()) {
                AdaptiveWidthContainer(maxContentWidth) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = topInset)
                            .padding(16.dp)
                    ) {
                        if (!supported) {
                            SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = colors.colorError, modifier = Modifier.size(24.dp))
                                    Column(Modifier.padding(start = 16.dp)) {
                                        Text(
                                            stringResource(R.string.profiles_unsupported_title),
                                            color = colors.onSurface,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            stringResource(R.string.profiles_unsupported_message),
                                            color = colors.secondaryText,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.profiles_info),
                            color = colors.secondaryText,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp)
                        )
                        SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                            ProfileRow(
                                name = stringResource(R.string.profiles_default_name),
                                summary = stringResource(R.string.profiles_default_summary),
                                color = ProfileRepository.defaultColor,
                                selected = activeId == WebProfiles.DEFAULT_ID,
                                onClick = { onSwitch(WebProfiles.DEFAULT_ID) },
                                menu = null
                            )
                            profiles.forEach { profile ->
                                RowDivider(colors.divider)
                                ProfileRow(
                                    name = profile.name,
                                    summary = if (profile.temporary) stringResource(R.string.profiles_temporary_label) else null,
                                    color = profile.color,
                                    selected = activeId == profile.id,
                                    onClick = { onSwitch(profile.id) },
                                    menu = {
                                        ProfileMenu(
                                            onEdit = { editing = profile },
                                            onClear = { clearing = profile },
                                            onDelete = { deleting = profile }
                                        )
                                    }
                                )
                            }
                            RowDivider(colors.divider)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .alpha(if (supported) 1f else 0.45f)
                                    .clickable(enabled = supported) { showCreate = true }
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(insideGlass(colors.surfaceVariant)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = colors.primary)
                                }
                                Text(
                                    stringResource(R.string.profiles_add),
                                    color = colors.primary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }
                }
            }
        }
    }

    if (showCreate) {
        ProfileEditorDialog(
            title = stringResource(R.string.profiles_dialog_create_title),
            positiveLabel = stringResource(R.string.profiles_action_create),
            initialName = "",
            initialColor = ProfileRepository.palette[profiles.size % ProfileRepository.palette.size],
            initialTemporary = false,
            onDismiss = { showCreate = false },
            onConfirm = { name, color, temporary -> showCreate = false; onCreate(name, color, temporary) }
        )
    }

    editing?.let { target ->
        ProfileEditorDialog(
            title = stringResource(R.string.profiles_dialog_edit_title),
            positiveLabel = stringResource(R.string.action_save),
            initialName = target.name,
            initialColor = target.color,
            initialTemporary = target.temporary,
            onDismiss = { editing = null },
            onConfirm = { name, color, temporary -> editing = null; onUpdate(target.id, name, color, temporary) }
        )
    }

    clearing?.let { target ->
        ProfileMessageDialog(
            title = stringResource(R.string.profiles_clear_title),
            message = stringResource(R.string.profiles_clear_message, target.name),
            positiveLabel = stringResource(R.string.profiles_menu_clear_data),
            onDismiss = { clearing = null },
            onConfirm = { clearing = null; onClearData(target) }
        )
    }

    deleting?.let { target ->
        ProfileMessageDialog(
            title = stringResource(R.string.profiles_delete_title),
            message = stringResource(R.string.profiles_delete_message, target.name),
            positiveLabel = stringResource(R.string.action_delete),
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                if (onDelete(target) == ProfileDeleteResult.IN_USE) inUse = target
            }
        )
    }

    inUse?.let { target ->
        ProfileMessageDialog(
            title = stringResource(R.string.profiles_in_use_title),
            message = stringResource(R.string.profiles_in_use_message, target.name),
            positiveLabel = null,
            onDismiss = { inUse = null },
            onConfirm = { inUse = null }
        )
    }
}

@Composable
private fun ProfileRow(
    name: String,
    summary: String?,
    color: Int,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    menu: (@Composable () -> Unit)?
) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = if (menu != null) 4.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(name, color, 40)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(
                name,
                color = colors.onSurface,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (summary != null) {
                Text(summary, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            if (selected) {
                Text(
                    stringResource(R.string.profiles_active_label),
                    color = colors.primary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.padding(horizontal = 8.dp).size(22.dp))
        }
        menu?.invoke()
    }
}

@Composable
private fun ProfileMenu(onEdit: () -> Unit, onClear: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalClintColors.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = null, tint = colors.iconTint)
        }
        ClintDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            ListMenuItem(Icons.Filled.Edit, stringResource(R.string.action_edit), checked = false) {
                expanded = false; onEdit()
            }
            ListMenuItem(Icons.Filled.CleaningServices, stringResource(R.string.profiles_menu_clear_data), checked = false) {
                expanded = false; onClear()
            }
            ListMenuItem(Icons.Filled.Delete, stringResource(R.string.action_delete), checked = false) {
                expanded = false; onDelete()
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    title: String,
    positiveLabel: String,
    initialName: String,
    initialColor: Int,
    initialTemporary: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Boolean) -> Unit
) {
    val colors = LocalClintColors.current
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableIntStateOf(initialColor) }
    var temporary by remember { mutableStateOf(initialTemporary) }
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = positiveLabel,
                onPositive = { onConfirm(name.trim(), color, temporary) },
                positiveEnabled = name.isNotBlank()
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ClintOutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profiles_name_hint)) },
                singleLine = true
            )
            Text(
                stringResource(R.string.profiles_color_label),
                color = colors.secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
            )
            ClintColorSwatchGrid(
                presets = ProfileRepository.palette,
                selected = color,
                onSelect = { color = it }
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { temporary = !temporary }
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClintCheckbox(checked = temporary, onCheckedChange = { temporary = it })
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        stringResource(R.string.profiles_temporary_title),
                        color = colors.onSurface,
                        fontSize = 16.sp
                    )
                    Text(
                        stringResource(R.string.profiles_temporary_summary),
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileMessageDialog(
    title: String,
    message: String,
    positiveLabel: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            if (positiveLabel != null) {
                ClintDialogActionFooter(onCancel = onDismiss, positiveLabel = positiveLabel, onPositive = onConfirm)
            } else {
                ClintDialogFooter {
                    ClintDialogButton(stringResource(R.string.action_ok), onClick = onConfirm)
                }
            }
        }
    ) {
        Text(
            message,
            color = colors.secondaryText,
            fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
