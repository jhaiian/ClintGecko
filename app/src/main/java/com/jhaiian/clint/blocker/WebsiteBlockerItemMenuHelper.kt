package com.jhaiian.clint.blocker

import android.content.Intent
import com.jhaiian.clint.R
import com.jhaiian.clint.parental.ParentalGateRequest
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.util.copyToClipboard

internal fun WebsiteBlockerActivity.confirmRemoveForItem(category: WebsiteBlockerCategory) {
    if (rejectWhileBusy()) return
    requestCategoryRemoval(setOf(category.id)) {}
}

private fun WebsiteBlockerActivity.requestCategoryRemoval(ids: Set<String>, onRemoved: () -> Unit) {
    if (uiState.masterEnabled && ids.any { it in uiState.compiledEnabledIds }) {
        uiState.guardRequest = ParentalGateRequest(
            title = getString(R.string.website_blocker_guard_reset_title),
            message = getString(R.string.website_blocker_guard_reset_message, ids.size),
            positiveLabel = getString(R.string.history_delete_selected),
            onConfirm = { removeCategories(ids); onRemoved() }
        )
        return
    }
    uiState.confirmDialog = ConfirmDialogConfig(
        title = getString(R.string.website_blocker_delete_confirm_title),
        message = getString(R.string.website_blocker_delete_confirm_message, ids.size),
        negativeLabel = getString(R.string.action_cancel),
        positiveLabel = getString(R.string.history_delete_selected),
        onPositive = { removeCategories(ids); onRemoved() }
    )
}

internal fun WebsiteBlockerActivity.copyCategoryName(category: WebsiteBlockerCategory) {
    copyToClipboard(getString(R.string.website_blocker_name_clip_label), categoryTitle(category), getString(R.string.filter_list_item_name_copied))
}

internal fun WebsiteBlockerActivity.copyCategoryLink(category: WebsiteBlockerCategory) {
    copyToClipboard(getString(R.string.website_blocker_link_clip_label), category.downloadUrl, getString(R.string.filter_list_item_link_copied))
}

internal fun WebsiteBlockerActivity.shareCategoryLink(category: WebsiteBlockerCategory) {
    try {
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, category.downloadUrl) },
                getString(R.string.website_blocker_share_chooser_title)
            )
        )
    } catch (_: Exception) {
    }
}

internal fun WebsiteBlockerActivity.confirmRemoveForSelection() {
    val ids = uiState.selectedKeys
    if (ids.isEmpty()) return
    requestCategoryRemoval(ids) { uiState.exitSelectionMode() }
}

internal fun WebsiteBlockerActivity.copySelectedCategoryNames() {
    val selection = selectedCategories()
    if (selection.isEmpty()) return
    copyToClipboard(getString(R.string.website_blocker_name_clip_label), selection.joinToString("\n") { categoryTitle(it) }, getString(R.string.filter_list_selection_names_copied))
}

internal fun WebsiteBlockerActivity.copySelectedCategoryLinks() {
    val selection = selectedCategories()
    if (selection.isEmpty()) return
    copyToClipboard(getString(R.string.website_blocker_link_clip_label), selection.joinToString("\n") { it.downloadUrl }, getString(R.string.filter_list_selection_links_copied))
}

internal fun WebsiteBlockerActivity.shareSelectedCategoryLinks() {
    val selection = selectedCategories()
    if (selection.isEmpty()) return
    try {
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, selection.joinToString("\n") { it.downloadUrl })
                },
                getString(R.string.website_blocker_share_chooser_title)
            )
        )
    } catch (_: Exception) {
    }
}
