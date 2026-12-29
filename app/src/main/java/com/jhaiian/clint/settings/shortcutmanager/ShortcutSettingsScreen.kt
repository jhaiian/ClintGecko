package com.jhaiian.clint.settings.shortcutmanager

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.jhaiian.clint.profiles.ShortcutProfileField
import com.jhaiian.clint.profiles.shortcutProfileFieldVisible
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.shortcuts.ShortcutIconImage
import com.jhaiian.clint.shortcuts.ShortcutIconStore
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShortcutSettingsScreen(
    state: ShortcutSettingsUiState,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onPickIcon: () -> Unit,
    onSave: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val storedIcon by produceState<Bitmap?>(initialValue = null, state.shortcut.iconPath) {
        value = withContext(Dispatchers.IO) { ShortcutIconStore.load(state.shortcut.iconPath) }
    }
    val displayedIcon = rememberShortcutIcon(state, storedIcon)
    var iconEditorOpen by rememberSaveable { mutableStateOf(false) }

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                GlassTopBar(colors.background) {
                    Row(
                        Modifier.fillMaxWidth().height(64.dp).padding(start = 4.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onExit) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = colors.onSurface)
                        }
                        Text(
                            text = stringResource(R.string.shortcut_manager_settings_title),
                            color = colors.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                        TextButton(onClick = onSave, enabled = state.canSave) {
                            Text(
                                text = stringResource(R.string.action_save),
                                color = if (state.canSave) colors.primary else colors.secondaryText,
                                fontWeight = FontWeight.Medium
                            )
                        }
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
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(top = topInset)
                            .padding(16.dp)
                    ) {
                        SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { iconEditorOpen = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (displayedIcon != null) {
                                        ShortcutIconImage(displayedIcon, 64.dp)
                                    } else {
                                        Box(
                                            Modifier.size(64.dp).clip(CircleShape).background(insideGlass(colors.surfaceVariant)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Public, contentDescription = null, tint = colors.iconTint)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = stringResource(R.string.shortcut_icon_editor_title),
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                ClintOutlinedTextField(
                                    value = state.name,
                                    onValueChange = { state.name = it },
                                    modifier = Modifier.weight(1f).padding(start = 16.dp),
                                    label = { Text(stringResource(R.string.create_shortcut_name_hint)) },
                                    singleLine = true,
                                    isError = state.name.isBlank()
                                )
                            }
                            ClintOutlinedTextField(
                                value = state.url,
                                onValueChange = { state.url = it },
                                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                label = { Text(stringResource(R.string.shortcut_manager_url_hint)) },
                                singleLine = true,
                                isError = !state.isUrlValid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                                supportingText = if (!state.isUrlValid) {
                                    { Text(stringResource(R.string.shortcut_manager_url_invalid), color = colors.colorError) }
                                } else null
                            )
                        }
                        SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                            SettingsRow(
                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                title = stringResource(R.string.frameless_shortcut_title),
                                summary = stringResource(R.string.frameless_shortcut_summary),
                                colors = colors,
                                onClick = { state.frameless = !state.frameless },
                                trailing = { ClintSwitch(checked = state.frameless) }
                            )
                            AnimatedVisibility(visible = state.frameless) {
                                Column {
                                    SettingsRow(
                                        icon = Icons.Filled.Layers,
                                        title = stringResource(R.string.shortcut_separate_app_title),
                                        summary = stringResource(R.string.shortcut_separate_app_summary),
                                        colors = colors,
                                        onClick = { state.separateApp = !state.separateApp },
                                        trailing = { ClintSwitch(checked = state.separateApp) }
                                    )
                                    SettingsRow(
                                        icon = Icons.Filled.Link,
                                        title = stringResource(R.string.shortcut_link_scope_title),
                                        summary = stringResource(R.string.shortcut_link_scope_summary),
                                        colors = colors,
                                        onClick = { state.linkScope = !state.linkScope },
                                        trailing = { ClintSwitch(checked = state.linkScope) }
                                    )
                                }
                            }
                        }
                        ShortcutOverridesSection(state)
                        SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                            ClintOutlinedTextField(
                                value = state.shareUrl,
                                onValueChange = { state.shareUrl = it },
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                label = { Text(stringResource(R.string.shortcut_share_url)) },
                                placeholder = { Text(stringResource(R.string.shortcut_share_url_placeholder)) },
                                singleLine = true,
                                isError = !state.isShareUrlValid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                                supportingText = {
                                    Text(
                                        stringResource(if (state.isShareUrlValid) R.string.shortcut_share_url_summary else R.string.shortcut_share_url_invalid),
                                        color = if (state.isShareUrlValid) colors.secondaryText else colors.colorError
                                    )
                                }
                            )
                        }
                        if (shortcutProfileFieldVisible(context, state.profileId)) {
                            SettingsSection(colors.cardBackground, bottomSpacing = 12.dp) {
                                ShortcutProfileField(state.profileId) { state.profileId = it }
                            }
                        }
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }
                }
            }
        }
    }
    if (iconEditorOpen) {
        ShortcutIconEditorDialog(
            state = state,
            storedIcon = storedIcon,
            onPickIcon = onPickIcon,
            onDismiss = { iconEditorOpen = false }
        )
    }
}
