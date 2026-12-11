package com.jhaiian.clint.blocker

import android.widget.Toast
import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig

internal enum class WebsiteBlockerUpdateScope { ALL, ACTIVE, SELECTION }

private class UpdateCopy(@StringRes val title: Int, @StringRes val empty: Int, @StringRes val message: Int)

private fun updateCopy(scope: WebsiteBlockerUpdateScope, force: Boolean): UpdateCopy = when (scope) {
    WebsiteBlockerUpdateScope.ALL ->
        if (force) UpdateCopy(R.string.website_blocker_force_update_all_confirm_title, R.string.website_blocker_force_update_no_categories_message, R.string.website_blocker_force_update_all_confirm_message)
        else UpdateCopy(R.string.filter_list_update_check_title, R.string.website_blocker_update_no_categories_message, R.string.website_blocker_update_check_message)
    WebsiteBlockerUpdateScope.ACTIVE ->
        if (force) UpdateCopy(R.string.website_blocker_force_update_active_confirm_title, R.string.website_blocker_no_active_selected, R.string.website_blocker_force_update_active_confirm_message)
        else UpdateCopy(R.string.filter_list_update_check_title, R.string.website_blocker_no_active_selected, R.string.website_blocker_check_update_active_message)
    WebsiteBlockerUpdateScope.SELECTION ->
        if (force) UpdateCopy(R.string.filter_list_force_update_selected_confirm_title, R.string.website_blocker_selection_not_downloaded, R.string.website_blocker_force_update_selected_confirm_message)
        else UpdateCopy(R.string.filter_list_update_check_title, R.string.website_blocker_selection_not_downloaded, R.string.website_blocker_check_update_selected_message)
}

internal fun WebsiteBlockerActivity.rejectWhileBusy(): Boolean {
    if (!uiState.isDownloadRunning && !uiState.isCompileRunning) return false
    Toast.makeText(this, getString(R.string.filter_list_operation_in_progress), Toast.LENGTH_SHORT).show()
    return true
}

internal fun WebsiteBlockerActivity.confirmUpdate(scope: WebsiteBlockerUpdateScope, force: Boolean) {
    if (scope == WebsiteBlockerUpdateScope.SELECTION && uiState.selectedKeys.isEmpty()) return
    if (rejectWhileBusy()) return
    val copy = updateCopy(scope, force)
    val targets = when (scope) {
        WebsiteBlockerUpdateScope.ALL -> uiState.categories
        WebsiteBlockerUpdateScope.ACTIVE -> uiState.categories.filter { it.isEnabled }
        WebsiteBlockerUpdateScope.SELECTION -> selectedCategories()
    }.filter { it.isDownloaded }
    if (targets.isEmpty()) {
        uiState.confirmDialog = ConfirmDialogConfig(
            title = getString(copy.title),
            message = getString(copy.empty),
            positiveLabel = getString(R.string.action_ok)
        )
        return
    }
    showUpdateConfirm(copy.title, getString(copy.message, targets.size), targets, force)
}

internal fun WebsiteBlockerActivity.confirmUpdateForItem(category: WebsiteBlockerCategory, force: Boolean) {
    if (rejectWhileBusy()) return
    val name = categoryTitle(category)
    if (!category.isDownloaded) {
        Toast.makeText(this, getString(R.string.filter_list_item_not_downloaded, name), Toast.LENGTH_SHORT).show()
        return
    }
    showUpdateConfirm(
        if (force) R.string.filter_list_force_update_selected_confirm_title else R.string.filter_list_update_check_title,
        getString(if (force) R.string.filter_list_item_force_update_confirm_message else R.string.filter_list_item_check_update_confirm_message, name),
        listOf(category),
        force
    )
}

private fun WebsiteBlockerActivity.showUpdateConfirm(@StringRes title: Int, message: String, targets: List<WebsiteBlockerCategory>, force: Boolean) {
    uiState.confirmDialog = ConfirmDialogConfig(
        title = getString(title),
        message = message,
        negativeLabel = getString(R.string.action_cancel),
        positiveLabel = getString(if (force) R.string.filter_list_force_update_action else R.string.filter_list_update_check_action),
        onPositive = { downloadCategories(targets, force) }
    )
}

internal fun WebsiteBlockerActivity.confirmRecompile() {
    if (uiState.isCompileRunning || rejectWhileBusy()) return
    uiState.confirmDialog = ConfirmDialogConfig(
        title = getString(R.string.website_blocker_recompile_confirm_title),
        message = getString(R.string.website_blocker_recompile_confirm_message),
        negativeLabel = getString(R.string.action_cancel),
        positiveLabel = getString(R.string.shared_back_dialog_compile),
        onPositive = { startCompile() }
    )
}
