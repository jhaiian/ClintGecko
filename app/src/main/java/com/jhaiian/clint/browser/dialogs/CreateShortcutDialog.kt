package com.jhaiian.clint.browser.dialogs

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import android.graphics.Bitmap
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.delegates.activeProfileId
import com.jhaiian.clint.browser.delegates.createHomeScreenShortcut
import com.jhaiian.clint.browser.home.HomeTileIconFetcher
import com.jhaiian.clint.profiles.ShortcutProfileField
import com.jhaiian.clint.profiles.shortcutProfileFieldVisible
import com.jhaiian.clint.settings.shortcutmanager.ShortcutIconEditorDialog
import com.jhaiian.clint.settings.shortcutmanager.ShortcutIconEditorState
import com.jhaiian.clint.settings.shortcutmanager.normalizeShortcutUrl
import com.jhaiian.clint.settings.shortcutmanager.rememberShortcutIcon
import com.jhaiian.clint.shortcuts.ShortcutDraft
import com.jhaiian.clint.shortcuts.ShortcutIconImage
import com.jhaiian.clint.shortcuts.ShortcutIconStyle
import com.jhaiian.clint.shortcuts.WebAppManifest
import androidx.compose.ui.platform.LocalContext
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.rememberClintFavicon
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.delay

data class CreateShortcutRequest(
    val pageUrl: String,
    val initialName: String,
    val manifest: WebAppManifest? = null
)

private class NewShortcutState(
    val request: CreateShortcutRequest,
    initialProfileId: String
) : ShortcutIconEditorState {
    val urlEditable = request.pageUrl.isEmpty()
    var url by mutableStateOf(request.pageUrl)
    var name by mutableStateOf(request.initialName)
    var profileId by mutableStateOf(initialProfileId)
    override var iconStyle by mutableStateOf(ShortcutIconStyle())
    override var customIcon by mutableStateOf<Bitmap?>(null)
    override var sourceMaskable by mutableStateOf(false)
    override val iconThemeColor: Int? = request.manifest?.themeColor
    override val iconLabel: String get() = name.trim().ifEmpty { request.initialName }
    override val iconProfileId: String get() = profileId

    val targetUrl: String?
        get() = if (urlEditable) normalizeShortcutUrl(url) else request.pageUrl

    val showUrlError: Boolean
        get() = url.isNotBlank() && targetUrl == null

    val canCreate: Boolean
        get() = name.isNotBlank() && targetUrl != null
}

@Composable
internal fun CreateShortcutDialog(
    request: CreateShortcutRequest,
    activity: MainActivity,
    onDismiss: () -> Unit
) {
    DisposableEffect(Unit) {
        onDispose { activity.pendingShortcutIconCallback = null }
    }
    CreateShortcutDialog(
        request = request,
        defaultProfileId = activity.activeProfileId(),
        onPickIcon = { onPicked ->
            activity.pendingShortcutIconCallback = { picked -> if (picked != null) onPicked(picked) }
            activity.shortcutIconPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onCreate = { draft -> activity.createHomeScreenShortcut(draft) },
        onDismiss = onDismiss
    )
}

@Composable
internal fun CreateShortcutDialog(
    request: CreateShortcutRequest,
    defaultProfileId: String,
    onPickIcon: (onPicked: (Bitmap) -> Unit) -> Unit,
    onCreate: (ShortcutDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val state = remember(request) { NewShortcutState(request, defaultProfileId) }
    var frameless by remember(request) { mutableStateOf(true) }
    var separateApp by remember(request) { mutableStateOf(true) }
    var linkScope by remember(request) { mutableStateOf(true) }
    var iconEditorOpen by remember(request) { mutableStateOf(false) }
    var iconUrl by remember(request) { mutableStateOf(request.pageUrl) }
    if (state.urlEditable) {
        val typedUrl = state.targetUrl.orEmpty()
        LaunchedEffect(typedUrl) {
            if (typedUrl.isNotEmpty()) delay(ICON_LOOKUP_DELAY_MS)
            iconUrl = typedUrl
        }
    }
    val context = LocalContext.current
    val faviconBitmap = rememberClintFavicon(pageUrl = iconUrl)
    val hdIcon by produceState(HomeTileIconFetcher.cached(iconUrl), iconUrl) {
        value = HomeTileIconFetcher.load(context, iconUrl)
    }
    val manifestIcon = remember(request) { request.manifest?.bestIcon() }
    val manifestBitmap by produceState<Bitmap?>(null, manifestIcon) {
        value = manifestIcon?.let { HomeTileIconFetcher.loadAppIcon(it.url) }
    }
    val fetchedIcon = manifestBitmap ?: hdIcon ?: faviconBitmap
    LaunchedEffect(manifestBitmap) {
        state.sourceMaskable = manifestBitmap != null && manifestIcon?.maskable == true
    }
    val displayedIcon = rememberShortcutIcon(state, fetchedIcon)

    ClintDialog(
        title = stringResource(R.string.create_shortcut_dialog_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(stringResource(R.string.action_add), enabled = state.canCreate) {
                    val url = state.targetUrl ?: return@ClintDialogButton
                    val customIcon = state.customIcon
                    onDismiss()
                    onCreate(
                        ShortcutDraft(
                            url = url,
                            name = state.iconLabel,
                            icon = customIcon ?: fetchedIcon,
                            frameless = frameless,
                            separateApp = separateApp,
                            themeColor = request.manifest?.themeColor,
                            iconMaskable = customIcon == null && state.sourceMaskable,
                            linkScope = linkScope,
                            scopeUrl = request.manifest?.scope,
                            shareUrl = request.manifest?.shareUrl,
                            iconStyle = state.iconStyle,
                            profileId = state.profileId
                        )
                    )
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { iconEditorOpen = true },
                contentAlignment = Alignment.Center
            ) {
                if (displayedIcon != null) {
                    ShortcutIconImage(displayedIcon, 56.dp)
                } else {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(colors.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = colors.iconTint)
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.shortcut_icon_editor_title),
                        tint = colors.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            ClintOutlinedTextField(
                value = state.name,
                onValueChange = { state.name = it },
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                label = { Text(stringResource(R.string.create_shortcut_name_hint)) },
                singleLine = true
            )
        }
        if (state.urlEditable) {
            ClintOutlinedTextField(
                value = state.url,
                onValueChange = { state.url = it },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                label = { Text(stringResource(R.string.shortcut_manager_url_hint)) },
                singleLine = true,
                isError = state.showUrlError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                supportingText = if (state.showUrlError) {
                    { Text(stringResource(R.string.shortcut_manager_url_invalid), color = colors.colorError) }
                } else null
            )
        }
        ShortcutToggleRow(
            title = stringResource(R.string.frameless_shortcut_title),
            summary = stringResource(R.string.frameless_shortcut_summary),
            checked = frameless,
            onToggle = { frameless = !frameless }
        )
        AnimatedVisibility(visible = frameless) {
            Column {
                ShortcutToggleRow(
                    title = stringResource(R.string.shortcut_separate_app_title),
                    summary = stringResource(R.string.shortcut_separate_app_summary),
                    checked = separateApp,
                    onToggle = { separateApp = !separateApp }
                )
                ShortcutToggleRow(
                    title = stringResource(R.string.shortcut_link_scope_title),
                    summary = stringResource(R.string.shortcut_link_scope_summary),
                    checked = linkScope,
                    onToggle = { linkScope = !linkScope }
                )
            }
        }
        if (shortcutProfileFieldVisible(context, state.profileId)) {
            ShortcutProfileField(state.profileId) { state.profileId = it }
        }
    }
    if (iconEditorOpen) {
        ShortcutIconEditorDialog(
            state = state,
            storedIcon = fetchedIcon,
            onPickIcon = { onPickIcon { picked -> state.customIcon = picked } },
            onDismiss = { iconEditorOpen = false }
        )
    }
}

@Composable
private fun ShortcutToggleRow(title: String, summary: String, checked: Boolean, onToggle: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                summary,
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        ClintSwitch(checked = checked)
    }
}

private const val ICON_LOOKUP_DELAY_MS = 600L
