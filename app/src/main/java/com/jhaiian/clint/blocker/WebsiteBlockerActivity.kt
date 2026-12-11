package com.jhaiian.clint.blocker

import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.blocker.additional.AdditionalWebsitesActivity
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R

class WebsiteBlockerActivity : ClintActivity() {

    companion object {
        const val EXTRA_REQUEST_DISABLE = "website_blocker_request_disable"
    }

    internal lateinit var blocker: WebsiteBlocker
    internal lateinit var uiState: WebsiteBlockerUiState
    internal val activityScope: CoroutineScope get() = lifecycleScope
    internal var activeJob: Job? = null

    internal fun reload() {
        refreshCategoryDisplay()
        uiState.additionalWebsitesCount = blocker.additionalWebsitesCount()
        uiState.additionalHosts = blocker.additionalHosts()
        uiState.compiled = blocker.compiledManifest()
    }

    internal fun categoryTitle(category: WebsiteBlockerCategory): String = getString(categoryTitleRes(category.id))

    internal fun selectedCategories(): List<WebsiteBlockerCategory> = uiState.categories.filter { it.id in uiState.selectedKeys }

    internal fun downloadCategories(categories: List<WebsiteBlockerCategory>, force: Boolean) {
        if (categories.isEmpty()) return
        activeJob = activityScope.launch { downloadAll(categories, force) }
    }

    internal suspend fun downloadAll(categories: List<WebsiteBlockerCategory>, force: Boolean) {
        uiState.isDownloadRunning = true
        uiState.bannerText = null
        try {
            val total = categories.size
            categories.forEachIndexed { index, category ->
                uiState.downloadProgress = WebsiteBlockerDownloadProgress(category.id, 0, 0, index, total)
                val result = blocker.download(category, force) { bytesRead, contentLength ->
                    uiState.downloadProgress = WebsiteBlockerDownloadProgress(category.id, bytesRead, contentLength, index, total)
                }
                uiState.downloadProgress = uiState.downloadProgress?.copy(processedCount = index + 1)
                if (result is WebsiteBlockerDownloader.Result.Failure) uiState.bannerText = result.message
            }
        } finally {
            uiState.downloadProgress = null
            uiState.isDownloadRunning = false
            reload()
        }
    }

    internal fun setMasterEnabled(enabled: Boolean) {
        uiState.masterEnabled = enabled
        PreferenceManager.getDefaultSharedPreferences(this)[WebsiteBlocker.ENABLED] = enabled
    }

    internal fun handleToggle(category: WebsiteBlockerCategory, enabled: Boolean) {
        if (!enabled && category.id in uiState.compiledEnabledIds) {
            confirmCategoryDisable(category)
            return
        }
        applyToggle(category, enabled)
    }

    internal fun applyToggle(category: WebsiteBlockerCategory, enabled: Boolean) {
        setPendingEnabled(category.id, enabled)
        if (enabled && !category.isDownloaded) {
            downloadCategories(listOf(category), force = false)
        }
    }

    internal fun removeCategories(ids: Collection<String>) {
        blocker.remove(ids)
        uiState.pendingEnabledOverrides -= ids
        reload()
    }

    override fun onResume() {
        super.onResume()
        reload()
        if (uiState.confirmDialog == null) uiState.confirmDialog = takeWebsiteBlockerListsChangedNotice()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        onBackPressedDispatcher.addCallback(this) {
            when {
                uiState.isSearchMode -> { uiState.isSearchMode = false; uiState.searchQuery = "" }
                uiState.isInSelectionMode -> uiState.exitSelectionMode()
                else -> handleBackNavigation()
            }
        }

        blocker = WebsiteBlocker(this)
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)

        uiState = WebsiteBlockerUiState()
        uiState.masterEnabled = prefs[WebsiteBlocker.ENABLED]
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_REQUEST_DISABLE, false)) {
            confirmMasterDisable()
        }

        setContent {
            ClintComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                Box {
                    WebsiteBlockerScreen(
                        state = uiState,
                        maxContentWidth = maxContentWidth,
                        onExit = { handleBackNavigation() },
                        onMasterToggle = { enabled ->
                            if (enabled) setMasterEnabled(true) else confirmMasterDisable()
                        },
                        onAdditionalWebsitesClick = {
                            startActivity(Intent(this@WebsiteBlockerActivity, AdditionalWebsitesActivity::class.java))
                        },
                        onItemToggle = { category, enabled -> handleToggle(category, enabled) },
                        onDeleteSelected = { confirmRemoveForSelection() },
                        onApplyChanges = { startCompile() },
                        onRefreshClick = { confirmUpdate(WebsiteBlockerUpdateScope.ALL, force = false) },
                        onCheckUpdateActive = { confirmUpdate(WebsiteBlockerUpdateScope.ACTIVE, force = false) },
                        onCheckUpdateAll = { confirmUpdate(WebsiteBlockerUpdateScope.ALL, force = false) },
                        onForceUpdateActive = { confirmUpdate(WebsiteBlockerUpdateScope.ACTIVE, force = true) },
                        onForceUpdateAll = { confirmUpdate(WebsiteBlockerUpdateScope.ALL, force = true) },
                        onRecompile = { confirmRecompile() },
                        onItemCheckUpdate = { category -> confirmUpdateForItem(category, force = false) },
                        onItemForceUpdate = { category -> confirmUpdateForItem(category, force = true) },
                        onItemRemove = { category -> confirmRemoveForItem(category) },
                        onItemCopyName = { category -> copyCategoryName(category) },
                        onItemCopyLink = { category -> copyCategoryLink(category) },
                        onItemShareLink = { category -> shareCategoryLink(category) },
                        onSelectionCheckUpdate = { confirmUpdate(WebsiteBlockerUpdateScope.SELECTION, force = false) },
                        onSelectionForceUpdate = { confirmUpdate(WebsiteBlockerUpdateScope.SELECTION, force = true) },
                        onSelectionRemove = { confirmRemoveForSelection() },
                        onSelectionCopyName = { copySelectedCategoryNames() },
                        onSelectionCopyLink = { copySelectedCategoryLinks() },
                        onSelectionShareLink = { shareSelectedCategoryLinks() }
                    )

                    ConfirmDialogHost(uiState.confirmDialog) { uiState.confirmDialog = null }
                    WebsiteBlockerGuardHost(uiState.guardRequest) { uiState.guardRequest = null }
                    val downloadingCategoryName = uiState.downloadProgress?.let { stringResourceCategoryTitle(it.categoryId) }
                    WebsiteBlockerDownloadProgressDialog(uiState.downloadProgress, downloadingCategoryName) { activeJob?.cancel() }
                    WebsiteBlockerCompileProgressDialog(uiState.compileProgress)
                    WebsiteBlockerCompileResultDialog(uiState.compileResult) { uiState.compileResult = null }
                }
            }
        }
    }
}

@Composable
private fun stringResourceCategoryTitle(id: String): String =
    if (id == "additional") stringResource(R.string.additional_websites_title)
    else stringResource(categoryTitleRes(id))
