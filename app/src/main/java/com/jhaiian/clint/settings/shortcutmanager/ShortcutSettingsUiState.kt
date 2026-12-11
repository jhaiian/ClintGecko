package com.jhaiian.clint.settings.shortcutmanager

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.shortcuts.ShortcutShare
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig

class ShortcutSettingsUiState(val shortcut: WebAppShortcut) : ShortcutIconEditorState {
    var name by mutableStateOf(shortcut.name)
    var url by mutableStateOf(shortcut.url)
    var frameless by mutableStateOf(shortcut.frameless)
    var separateApp by mutableStateOf(shortcut.separateApp)
    var linkScope by mutableStateOf(shortcut.linkScope)
    var overrides by mutableStateOf(shortcut.overrides)
    var profileId by mutableStateOf(shortcut.profileId)
    override var customIcon by mutableStateOf<Bitmap?>(null)
    override var iconStyle by mutableStateOf(shortcut.iconStyle)
    var shareUrl by mutableStateOf(shortcut.shareUrl.orEmpty())
    var confirmDialog by mutableStateOf<ConfirmDialogConfig?>(null)

    override val iconLabel: String
        get() = name.trim().ifEmpty { shortcut.name }

    override val iconThemeColor: Int?
        get() = shortcut.themeColor

    override val iconProfileId: String
        get() = profileId

    override val sourceMaskable: Boolean
        get() = shortcut.iconMaskable

    val normalizedUrl: String?
        get() = normalizeShortcutUrl(url)

    val isUrlValid: Boolean
        get() = normalizedUrl != null

    val isDirty: Boolean
        get() = name.trim() != shortcut.name ||
            url.trim() != shortcut.url ||
            frameless != shortcut.frameless ||
            separateApp != shortcut.separateApp ||
            linkScope != shortcut.linkScope ||
            overrides != shortcut.overrides ||
            profileId != shortcut.profileId ||
            customIcon != null ||
            iconStyle != shortcut.iconStyle ||
            shareUrl.trim() != shortcut.shareUrl.orEmpty()

    val isShareUrlValid: Boolean
        get() = ShortcutShare.isValidTemplate(shareUrl)

    val canSave: Boolean
        get() = isDirty && name.isNotBlank() && isUrlValid && isShareUrlValid
}

fun normalizeShortcutUrl(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
    val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
    val uri = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host
    if (host.isNullOrBlank()) return null
    return if (host.contains('.') || host.equals("localhost", ignoreCase = true)) candidate else null
}
