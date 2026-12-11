package com.jhaiian.clint.settings.shortcutmanager

import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.shortcuts.ShortcutIconStore
import com.jhaiian.clint.shortcuts.ShortcutNotifications
import com.jhaiian.clint.shortcuts.ShortcutPinner
import com.jhaiian.clint.shortcuts.ShortcutStore
import com.jhaiian.clint.shortcuts.ShortcutSurfaces
import com.jhaiian.clint.shortcuts.ShortcutTabSessionManager
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ShortcutSettingsActivity : ClintActivity() {

    private var uiState: ShortcutSettingsUiState? = null

    private val iconPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) { ShortcutIconStore.decodePicked(this@ShortcutSettingsActivity, uri) }
            if (bitmap != null) uiState?.customIcon = bitmap
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val shortcutId = intent.getStringExtra(EXTRA_SHORTCUT_ID)
        val shortcut = shortcutId?.let { ShortcutStore.get(this, it) }
        if (shortcut == null) {
            finish()
            return
        }
        val state = ShortcutSettingsUiState(shortcut)
        uiState = state

        onBackPressedDispatcher.addCallback(this) { requestExit(state) }

        setContent {
            ClintComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this@ShortcutSettingsActivity)
                ShortcutSettingsScreen(
                    state = state,
                    maxContentWidth = maxContentWidth,
                    onExit = { requestExit(state) },
                    onPickIcon = {
                        iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSave = { save(state) }
                )
                ConfirmDialogHost(state.confirmDialog) { state.confirmDialog = null }
            }
        }
    }

    private fun requestExit(state: ShortcutSettingsUiState) {
        if (!state.isDirty) {
            finish()
            return
        }
        state.confirmDialog = ConfirmDialogConfig(
            title = getString(R.string.shortcut_manager_unsaved_title),
            message = getString(R.string.shortcut_manager_unsaved_message),
            neutralLabel = getString(R.string.action_cancel),
            negativeLabel = getString(R.string.shortcut_manager_unsaved_discard),
            onNegative = { finish() },
            positiveLabel = getString(R.string.action_save),
            onPositive = { save(state) }
        )
    }

    private fun save(state: ShortcutSettingsUiState) {
        if (!state.canSave) return
        val shortcut = state.shortcut
        val newUrl = if (state.url.trim() == shortcut.url) shortcut.url else state.normalizedUrl ?: return
        val newIcon = state.customIcon
        val iconPath = if (newIcon != null) ShortcutIconStore.save(this, shortcut.id, newIcon) else shortcut.iconPath
        val updated = shortcut.copy(name = state.name.trim(), url = newUrl, iconPath = iconPath, frameless = state.frameless, separateApp = state.separateApp, linkScope = state.linkScope, overrides = state.overrides, iconStyle = state.iconStyle, shareUrl = state.shareUrl.trim().ifEmpty { null }, profileId = state.profileId, iconMaskable = shortcut.iconMaskable && newIcon == null)
        ShortcutStore.update(this, updated)
        if (newUrl != shortcut.url) {
            ShortcutTabSessionManager.clear(this, shortcut.id)
            ShortcutStore.markUrlChanged(shortcut.id)
        }
        updatePinnedShortcut(updated)
        ShortcutNotifications.sync(this)
        ShortcutSurfaces.refresh(this)
        finish()
    }

    private fun updatePinnedShortcut(shortcut: WebAppShortcut) {
        ignoreErrors {
            ShortcutManagerCompat.updateShortcuts(this, listOf(ShortcutPinner.infoBuilder(this, shortcut).build()))
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ID = "extra_shortcut_id"
    }
}
