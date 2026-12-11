package com.jhaiian.clint.settings.shortcutmanager

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.dialogs.CreateShortcutDialog
import com.jhaiian.clint.browser.dialogs.CreateShortcutRequest
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.shortcuts.ShortcutCreator
import com.jhaiian.clint.shortcuts.ShortcutDraft
import com.jhaiian.clint.shortcuts.ShortcutIconStore
import com.jhaiian.clint.shortcuts.ShortcutNotifications
import com.jhaiian.clint.shortcuts.ShortcutPinner
import com.jhaiian.clint.shortcuts.ShortcutStore
import com.jhaiian.clint.shortcuts.ShortcutSurfaces
import com.jhaiian.clint.shortcuts.ShortcutTabSessionManager
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.shortcuts.customShortcutOrder
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.listscreen.ListSortOrder
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.util.ignoreErrors
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ShortcutManagerActivity : ClintActivity() {

    private val uiState = ShortcutManagerUiState()
    private val prefs by lazy { PreferenceManager.getDefaultSharedPreferences(this) }
    private val pinQueue = ArrayDeque<WebAppShortcut>()
    private var pinPromptShown = false
    private var pinWatch: Job? = null
    private var pendingIconCallback: ((Bitmap) -> Unit)? = null

    private val iconPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val callback = pendingIconCallback
        pendingIconCallback = null
        if (uri == null || callback == null) return@registerForActivityResult
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) { ShortcutIconStore.decodePicked(this@ShortcutManagerActivity, uri) }
            if (bitmap != null) callback(bitmap)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        onBackPressedDispatcher.addCallback(this) {
            when {
                uiState.isSearchMode -> uiState.closeSearch()
                uiState.isInSelectionMode -> uiState.exitSelectionMode()
                else -> {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }

        prefs.getString(PREF_SORT_KEY, null)?.let { uiState.sortKey = ShortcutSortKey.of(it) }
        prefs.getString(PREF_SORT_ORDER, null)?.let { order ->
            uiState.sortOrder = ListSortOrder.entries.firstOrNull { it.name == order } ?: ListSortOrder.DESCENDING
        }
        reload()

        setContent {
            ClintComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this@ShortcutManagerActivity)
                Box {
                    ShortcutManagerScreen(
                        state = uiState,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onOpenSettings = { shortcut -> openSettings(shortcut) },
                        onCreateShortcut = { shortcut -> pinShortcut(shortcut) },
                        onDelete = { shortcut -> confirmDelete(shortcut) },
                        onDuplicate = { shortcut -> duplicate(shortcut) },
                        onDeleteSelectedClick = { confirmDeleteSelected() },
                        onAddClick = { uiState.createRequest = CreateShortcutRequest(pageUrl = "", initialName = "") },
                        onSortChange = { key, order -> changeSort(key, order) },
                        onReorder = { ids -> reorder(ids) },
                        onRepinMissing = { repinMissing() },
                        onRemoveFolder = { folder -> confirmRemoveFolder(folder) }
                    )
                    uiState.moveToFolderIds?.let { ids ->
                        MoveToFolderDialog(
                            folders = uiState.folders,
                            current = uiState.shortcuts.filter { it.id in ids }.map { it.folder }.distinct().singleOrNull(),
                            onMove = { folder -> moveToFolder(ids, folder) },
                            onDismiss = { uiState.moveToFolderIds = null }
                        )
                    }
                    uiState.renamingFolder?.let { folder ->
                        RenameFolderDialog(
                            folder = folder,
                            onRename = { name -> renameFolder(folder, name) },
                            onDismiss = { uiState.renamingFolder = null }
                        )
                    }
                    uiState.createRequest?.let { request ->
                        CreateShortcutDialog(
                            request = request,
                            defaultProfileId = ActiveProfile.id(this@ShortcutManagerActivity),
                            onPickIcon = { onPicked ->
                                pendingIconCallback = onPicked
                                iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onCreate = { draft -> create(draft) },
                            onDismiss = { uiState.createRequest = null }
                        )
                    }
                    ConfirmDialogHost(uiState.confirmDialog) { uiState.confirmDialog = null }
                    ConfirmDialogHost(uiState.deleteConfirm) { uiState.deleteConfirm = null }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
        uiState.iconRevision++
        if (pinPromptShown && pinQueue.isNotEmpty()) pinNext()
    }

    override fun onPause() {
        super.onPause()
        pinPromptShown = true
    }

    private fun reload() {
        uiState.shortcuts = ShortcutStore.getAll(this)
        uiState.pinSupported = ShortcutPinner.isSupported(this)
        uiState.pinnedIds = ShortcutPinner.pinnedIds(this)
        uiState.folderFilter = uiState.folderFilter?.takeIf { it in uiState.folders }
    }

    private fun changeSort(key: ShortcutSortKey, order: ListSortOrder) {
        uiState.sortKey = key
        uiState.sortOrder = order
        prefs.edit().putString(PREF_SORT_KEY, key.key).putString(PREF_SORT_ORDER, order.name).apply()
    }

    private fun reorder(visibleIds: List<String>) {
        val visible = visibleIds.toSet()
        val byId = uiState.shortcuts.associateBy { it.id }
        val ordered = uiState.shortcuts.sortedWith(customShortcutOrder).toMutableList()
        val slots = ordered.indices.filter { ordered[it].id in visible }
        slots.forEachIndexed { index, slot -> ordered[slot] = byId.getValue(visibleIds[index]) }
        uiState.shortcuts = ordered.mapIndexed { index, shortcut -> shortcut.copy(position = index) }
        val ids = ordered.map { it.id }
        lifecycleScope.launch(Dispatchers.IO) {
            ShortcutStore.setPositions(this@ShortcutManagerActivity, ids)
            ShortcutSurfaces.refresh(this@ShortcutManagerActivity)
        }
    }

    private fun create(draft: ShortcutDraft) {
        val folder = uiState.folderFilter
        val shortcut = ShortcutCreator.create(this, draft) ?: return
        if (folder != null) ShortcutStore.setFolder(this, listOf(shortcut.id), folder)
        reload()
    }

    private fun duplicate(shortcut: WebAppShortcut) {
        lifecycleScope.launch {
            val copy = withContext(Dispatchers.IO) {
                val id = "webapp_${UUID.randomUUID()}"
                val iconPath = ShortcutIconStore.load(shortcut.iconPath)?.let { ShortcutIconStore.save(this@ShortcutManagerActivity, id, it) }
                shortcut.copy(
                    id = id,
                    name = getString(R.string.shortcut_manager_copy_name, shortcut.name),
                    iconPath = iconPath,
                    iconMaskable = shortcut.iconMaskable && iconPath != null,
                    tabId = null,
                    createdAt = 0L,
                    lastOpenedAt = 0L,
                    openCount = 0
                ).also { ShortcutStore.save(this@ShortcutManagerActivity, it) }
            }
            reload()
            ShortcutSurfaces.refresh(this@ShortcutManagerActivity)
            openSettings(copy)
        }
    }

    private fun moveToFolder(ids: List<String>, folder: String?) {
        uiState.moveToFolderIds = null
        val target = folder?.trim()?.takeIf { it.isNotEmpty() }
        ShortcutStore.setFolder(this, ids, target)
        uiState.shortcuts = uiState.shortcuts.map { if (it.id in ids) it.copy(folder = target) else it }
        if (uiState.folderFilter != null && uiState.folderFilter !in uiState.folders) uiState.folderFilter = null
        uiState.exitSelectionMode()
    }

    private fun renameFolder(from: String, to: String?) {
        uiState.renamingFolder = null
        val target = to?.trim()?.takeIf { it.isNotEmpty() }
        ShortcutStore.renameFolder(this, from, target)
        uiState.shortcuts = uiState.shortcuts.map { if (it.folder == from) it.copy(folder = target) else it }
        uiState.folderFilter = target
    }

    private fun confirmRemoveFolder(folder: String) {
        uiState.confirmDialog = ConfirmDialogConfig(
            title = getString(R.string.shortcut_folder_remove_title, folder),
            message = getString(R.string.shortcut_folder_remove_message),
            positiveLabel = getString(R.string.shortcut_folder_remove),
            negativeLabel = getString(R.string.action_cancel),
            onPositive = { renameFolder(folder, null) }
        )
    }

    private fun repinMissing() {
        val missing = uiState.missingFromHomeScreen
        if (missing.isEmpty()) return
        pinQueue.clear()
        pinQueue.addAll(missing)
        pinNext()
    }

    private fun pinNext() {
        pinWatch?.cancel()
        val next = pinQueue.removeFirstOrNull() ?: return
        pinPromptShown = false
        val requested = runCatching { ShortcutPinner.requestPin(this, next) }.getOrDefault(false)
        if (!requested) {
            pinQueue.clear()
            Toast.makeText(this, getString(R.string.create_shortcut_unsupported), Toast.LENGTH_SHORT).show()
            return
        }
        pinWatch = lifecycleScope.launch {
            delay(PIN_PROMPT_WAIT_MS)
            if (!pinPromptShown) pinNext()
        }
    }

    private fun openSettings(shortcut: WebAppShortcut) {
        startActivity(
            Intent(this, ShortcutSettingsActivity::class.java)
                .putExtra(ShortcutSettingsActivity.EXTRA_SHORTCUT_ID, shortcut.id)
        )
    }

    private fun pinShortcut(shortcut: WebAppShortcut) {
        if (!ShortcutPinner.isSupported(this)) {
            Toast.makeText(this, getString(R.string.create_shortcut_unsupported), Toast.LENGTH_SHORT).show()
            return
        }
        val alreadyPinned = ShortcutPinner.isPinned(this, shortcut.id)
        val requested = runCatching { ShortcutPinner.requestPin(this, shortcut) }.getOrDefault(false)
        if (!requested) {
            Toast.makeText(this, getString(R.string.create_shortcut_unsupported), Toast.LENGTH_SHORT).show()
        } else if (alreadyPinned) {
            Toast.makeText(this, getString(R.string.shortcut_manager_already_pinned), Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(shortcut: WebAppShortcut) {
        uiState.confirmDialog = ConfirmDialogConfig(
            title = getString(R.string.shortcut_manager_delete_confirm_title),
            message = getString(R.string.shortcut_manager_delete_confirm_message, shortcut.name),
            positiveLabel = getString(R.string.action_delete),
            negativeLabel = getString(R.string.action_cancel),
            onPositive = { deleteShortcut(shortcut) }
        )
    }

    private fun confirmDeleteSelected() {
        val count = uiState.selectedCount
        if (count == 0) return
        uiState.deleteConfirm = ConfirmDialogConfig(
            title = resources.getQuantityString(R.plurals.shortcut_manager_delete_selected_title, count, count),
            message = resources.getQuantityString(R.plurals.shortcut_manager_delete_selected_message, count, count),
            positiveLabel = getString(R.string.action_delete),
            negativeLabel = getString(R.string.action_cancel),
            onPositive = { deleteSelected() }
        )
    }

    private fun deleteSelected() {
        val ids = uiState.selectedKeys
        if (ids.isEmpty()) return
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { removeShortcuts(ids.toList()) }
            uiState.shortcuts = uiState.shortcuts.filterNot { it.id in ids }
            uiState.exitSelectionMode()
            Toast.makeText(
                this@ShortcutManagerActivity,
                resources.getQuantityString(R.plurals.shortcut_manager_deleted_count, ids.size, ids.size),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun deleteShortcut(shortcut: WebAppShortcut) {
        removeShortcuts(listOf(shortcut.id))
        uiState.shortcuts = uiState.shortcuts.filter { it.id != shortcut.id }
        uiState.deselect(shortcut.id)
    }

    private fun removeShortcuts(ids: List<String>) {
        ids.forEach { id ->
            ShortcutStore.delete(this, id)
            ShortcutIconStore.delete(this, id)
            ShortcutTabSessionManager.clear(this, id)
        }
        ShortcutNotifications.sync(this)
        ignoreErrors {
            ShortcutManagerCompat.disableShortcuts(this, ids, getString(R.string.shortcut_manager_disabled_message))
        }
        ShortcutSurfaces.refresh(this)
    }

    private companion object {
        const val PREF_SORT_KEY = "shortcut_manager_sort_key"
        const val PREF_SORT_ORDER = "shortcut_manager_sort_order"
        const val PIN_PROMPT_WAIT_MS = 1500L
    }
}
