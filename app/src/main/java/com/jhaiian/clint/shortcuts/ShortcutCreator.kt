package com.jhaiian.clint.shortcuts

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import com.jhaiian.clint.R
import java.util.UUID

data class ShortcutDraft(
    val url: String,
    val name: String,
    val icon: Bitmap?,
    val frameless: Boolean,
    val separateApp: Boolean,
    val themeColor: Int?,
    val iconMaskable: Boolean,
    val linkScope: Boolean,
    val scopeUrl: String?,
    val shareUrl: String?,
    val iconStyle: ShortcutIconStyle,
    val profileId: String
)

object ShortcutCreator {

    fun create(context: Context, draft: ShortcutDraft): WebAppShortcut? {
        if (!ShortcutPinner.isSupported(context)) {
            Toast.makeText(context, context.getString(R.string.create_shortcut_unsupported), Toast.LENGTH_SHORT).show()
            return null
        }
        val id = "webapp_${UUID.randomUUID()}"
        val iconPath = draft.icon?.let { ShortcutIconStore.save(context, id, it) }
        val shortcut = WebAppShortcut(
            id = id,
            url = draft.url,
            name = draft.name,
            iconPath = iconPath,
            tabId = null,
            frameless = draft.frameless,
            profileId = draft.profileId,
            separateApp = draft.separateApp,
            themeColor = draft.themeColor,
            iconMaskable = draft.iconMaskable && iconPath != null,
            linkScope = draft.linkScope,
            scopeUrl = draft.scopeUrl,
            shareUrl = draft.shareUrl,
            iconStyle = draft.iconStyle
        )
        ShortcutStore.save(context, shortcut)
        ShortcutPinner.requestPin(context, shortcut)
        ShortcutSurfaces.refresh(context)
        return shortcut
    }
}
