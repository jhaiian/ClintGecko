package com.jhaiian.clint.blocker

import com.jhaiian.clint.ui.listscreen.SelectionState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.blocker.engine.CompiledWebsiteBlockerManifest
import com.jhaiian.clint.parental.ParentalGateRequest
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ListSortKey
import com.jhaiian.clint.ui.listscreen.ListSortOrder

data class WebsiteBlockerDownloadProgress(
    val categoryId: String,
    val bytesRead: Long,
    val contentLength: Long,
    val processedCount: Int = 0,
    val totalCount: Int = 0
)

data class WebsiteBlockerCompileProgressUi(
    val stageText: String,
    val counterText: String,
    val elapsedText: String
)

data class WebsiteBlockerResultRow(val label: String, val value: String)

data class WebsiteBlockerCompileResultUi(
    val isSuccess: Boolean,
    val title: String,
    val rows: List<WebsiteBlockerResultRow> = emptyList(),
    val failureDetail: String? = null,
    val onRetry: (() -> Unit)? = null
)

class WebsiteBlockerUiState : SelectionState<String>() {
    var categories by mutableStateOf(emptyList<WebsiteBlockerCategory>())
    var additionalWebsitesCount by mutableStateOf(0)
    var masterEnabled by mutableStateOf(false)

    var searchQuery by mutableStateOf("")
    var isSearchMode by mutableStateOf(false)
    var categoryFilter by mutableStateOf(WebsiteBlockerFilter.ALL)
    var sortKey by mutableStateOf(ListSortKey.TITLE)
    var sortOrder by mutableStateOf(ListSortOrder.ASCENDING)
    var sortMenuOpen by mutableStateOf(false)
    var actionsMenuOpen by mutableStateOf(false)
    var selectionOptionsMenuOpen by mutableStateOf(false)

    var pendingEnabledOverrides by mutableStateOf<Map<String, Boolean>>(emptyMap())

    var isDownloadRunning by mutableStateOf(false)
    var isCompileRunning by mutableStateOf(false)
    var downloadProgress by mutableStateOf<WebsiteBlockerDownloadProgress?>(null)
    var compileProgress by mutableStateOf<WebsiteBlockerCompileProgressUi?>(null)
    var compileResult by mutableStateOf<WebsiteBlockerCompileResultUi?>(null)
    var bannerText by mutableStateOf<String?>(null)
    var confirmDialog by mutableStateOf<ConfirmDialogConfig?>(null)
    var guardRequest by mutableStateOf<ParentalGateRequest?>(null)

    var additionalHosts by mutableStateOf(emptyList<String>())
    var compiled by mutableStateOf<CompiledWebsiteBlockerManifest?>(null)

    val compiledEnabledIds: Set<String> get() = compiled?.enabledCategoryIds.orEmpty()

    fun isConfigurationDirty(): Boolean {
        val active = categories.filter { it.isEnabled && it.isDownloaded }
        val compiledAt = compiled?.compiledAt ?: 0L
        return pendingEnabledOverrides.isNotEmpty() ||
            active.mapTo(mutableSetOf()) { it.id } != compiledEnabledIds ||
            active.any { it.downloadedAt > compiledAt } ||
            !(compiled?.includesExactly(additionalHosts) ?: additionalHosts.isEmpty())
    }
}
