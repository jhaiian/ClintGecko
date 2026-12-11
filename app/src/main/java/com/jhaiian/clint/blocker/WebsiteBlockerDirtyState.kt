package com.jhaiian.clint.blocker

internal fun WebsiteBlockerActivity.refreshCategoryDisplay() {
    uiState.categories = blocker.categories(uiState.pendingEnabledOverrides)
}

internal fun WebsiteBlockerActivity.setPendingEnabled(id: String, enabled: Boolean) {
    val baseline = blocker.categories().firstOrNull { it.id == id }?.isEnabled == true
    uiState.pendingEnabledOverrides = if (enabled == baseline) {
        uiState.pendingEnabledOverrides - id
    } else {
        uiState.pendingEnabledOverrides + (id to enabled)
    }
    refreshCategoryDisplay()
}

internal fun WebsiteBlockerActivity.discardPendingChanges() {
    uiState.pendingEnabledOverrides = emptyMap()
    refreshCategoryDisplay()
}
