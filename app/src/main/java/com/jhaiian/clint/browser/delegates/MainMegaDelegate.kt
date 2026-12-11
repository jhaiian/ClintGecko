package com.jhaiian.clint.browser.delegates

import android.content.Intent
import android.net.Uri
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.downloads.MegaDownloadEntry
import com.jhaiian.clint.downloads.mega.MegaDownloadDialog
import com.jhaiian.clint.downloads.mega.MegaFileInfo
import com.jhaiian.clint.downloads.mega.MegaFolderSubmission
import com.jhaiian.clint.downloads.mega.MegaLink
import com.jhaiian.clint.downloads.mega.MegaSource
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.browser.MegaOffer
import com.jhaiian.clint.util.get
import com.jhaiian.clint.downloads.DownloadManagerAppIds

internal fun MainActivity.maybeOfferMegaDownload(webView: ClintWebView, url: String) {
    val tabId = tabManager.tabs.firstOrNull { it.webView === webView }?.id ?: return
    val link = MegaLink.parse(url)
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    if (link == null ||
        !prefs[DownloadSettingsKeys.DETECT_MEGA_LINKS] ||
        prefs[DownloadSettingsKeys.DOWNLOAD_MANAGER] != DownloadManagerAppIds.CLINT
    ) {
        uiState.megaOffers.remove(tabId)
        return
    }
    val offer = MegaOffer(link, webView.settings.userAgentString)
    if (uiState.megaOffers[tabId] != offer) uiState.megaOffers[tabId] = offer
}

internal fun MainActivity.openMegaOffer(offer: MegaOffer) {
    if (overlayContent != null) return
    showMegaDownload(offer.link, offer.userAgent, allowQuick = false)
}

internal fun MainActivity.showMegaDownload(link: MegaLink, userAgent: String, allowQuick: Boolean = true) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val locationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
    val customUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)?.let { Uri.parse(it) }
    val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]

    overlayContent = {
        ClintComposeTheme {
            MegaDownloadDialog(
                link = link,
                userAgent = userAgent,
                initialLocationMode = locationMode,
                initialCustomUri = customUri,
                initialUnmeteredOnly = unmeteredOnly,
                onLaunchFolderPicker = { onPicked ->
                    downloadDialogFolderPickerCallback = { uri ->
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                        onPicked(uri)
                    }
                    launchDownloadDialogFolderPicker()
                },
                onFileResolved = { info ->
                    if (link is MegaLink.File) showMegaFileDialog(link, info, userAgent, allowQuick)
                },
                onDownloadFolder = { submission ->
                    overlayContent = null
                    startMegaFolderDownload(submission, userAgent)
                },
                onDismiss = { overlayContent = null }
            )
        }
    }
}

private fun MainActivity.showMegaFileDialog(link: MegaLink.File, info: MegaFileInfo, userAgent: String, allowQuick: Boolean) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    mountDownloadRequestDialog(
        allowQuick = allowQuick,
        url = link.url,
        onCopyLink = { copyDownloadRequestLink(link.url) },
        initialFilename = info.name,
        contentLengthBytes = info.size,
        checkStorage = true,
        showOptions = true,
        initialLocationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE],
        initialCustomUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)?.let { Uri.parse(it) },
        initialRetryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED],
        initialUnmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY],
        initialSplitParts = prefs[DownloadSettingsKeys.SPLIT_PARTS],
        initialMultithreadingParts = prefs[DownloadSettingsKeys.MULTITHREADING_PARTS],
        initialSpeedLimitAmount = prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT],
        initialSpeedLimitUnit = prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT],
        onSubmit = { submission, dismiss, _ ->
            dismiss()
            ClintDownloadManager.enqueueMega(
                this,
                listOf(MegaDownloadEntry(MegaSource(link.url, link.handle, link.key), submission.filename, info.size, info.downloadUrl)),
                userAgent,
                submission.retryEnabled, submission.unmeteredOnly, submission.splitParts, submission.multithreadingParts,
                submission.speedLimitBytesPerSec, submission.locationMode, submission.customLocationUri,
                submission.scheduledStartAtMillis, submission.categorizeEnabled,
                startPaused = submission.startPaused
            )
            if (submission.startPaused) showDownloadAddedSnackbar(submission.filename)
            else showDownloadStartedSnackbar(submission.filename, submission.locationMode, submission.customLocationUri)
        }
    )
}

private fun MainActivity.startMegaFolderDownload(submission: MegaFolderSubmission, userAgent: String) {
    if (submission.entries.isEmpty()) {
        if (submission.skipped > 0) showClintSnackbar(message = getString(R.string.mega_all_skipped))
        return
    }
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    ClintDownloadManager.enqueueMega(
        this, submission.entries, userAgent,
        retryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED],
        unmeteredOnly = submission.unmeteredOnly,
        splitParts = prefs[DownloadSettingsKeys.SPLIT_PARTS],
        multithreadingParts = prefs[DownloadSettingsKeys.MULTITHREADING_PARTS],
        speedLimitBytesPerSec = resolveSpeedLimitBytesPerSec(
            this,
            prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT],
            prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT]
        ),
        locationMode = submission.locationMode,
        customLocationUri = submission.customLocationUri,
        categorizeEnabled = DownloadCategories.isEnabled(this),
        startPaused = submission.startPaused
    )
    if (DownloadFileHelper.isCustomLocationAccessible(this, submission.locationMode, submission.customLocationUri)) {
        val count = submission.entries.size
        showClintSnackbar(
            message = resources.getQuantityString(
                if (submission.startPaused) R.plurals.mega_folder_added_paused else R.plurals.mega_folder_started, count, count
            ),
            actionLabel = getString(R.string.download_started_view_action),
            onAction = { DownloadsActivity.open(this) }
        )
    }
}
