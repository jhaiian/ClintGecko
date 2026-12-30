package com.jhaiian.clint.downloads

import android.net.Uri
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.downloads.torrent.TorrentOrigin
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.copyToClipboard

internal fun DownloadsActivity.showRedownloadDialog(item: DownloadItem) {
    if (item.isTorrent) {
        TorrentLinks.findMagnet(item.url)?.let { openTorrent(TorrentOrigin.Magnet(it), replaces = item) }
        return
    }
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val (initialSpeedLimitAmount, initialSpeedLimitUnit) = speedLimitBytesToAmountAndUnit(this, item.speedLimitBytesPerSec)

    val dismiss: () -> Unit = { overlayContent = null }
    val displayUrl = item.mega?.link?.takeIf { it.isNotBlank() } ?: item.url

    overlayContent = {
        ClintComposeTheme {
            DownloadRequestDialog(
                url = displayUrl,
                onCopyLink = { copyRedownloadLink(displayUrl) },
                initialFilename = item.filename,
                contentLengthBytes = item.totalBytes,
                checkStorage = false,
                showOptions = true,
                showSchedule = false,
                showStorageInfo = false,
                initialLocationMode = item.locationMode.ifBlank {
                    prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
                },
                initialCustomUri = (item.customLocationUri ?: prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null))?.let { Uri.parse(it) },
                initialCategorizeEnabled = item.categorizeEnabled,
                initialRetryEnabled = item.retryEnabled,
                initialUnmeteredOnly = item.unmeteredOnly,
                initialSplitParts = item.splitParts,
                initialMultithreadingParts = item.multithreadingParts,
                initialSpeedLimitAmount = initialSpeedLimitAmount,
                initialSpeedLimitUnit = initialSpeedLimitUnit,
                fragmentManager = supportFragmentManager,
                onLaunchFolderPicker = { onPicked -> launchManualFolderPicker(onPicked) },
                onDismiss = dismiss,
                onSubmit = { submission, _, _ ->
                    performRedownload(
                        item = item,
                        filename = submission.filename,
                        retryEnabled = submission.retryEnabled,
                        unmeteredOnly = submission.unmeteredOnly,
                        splitParts = submission.splitParts,
                        multithreadingParts = submission.multithreadingParts,
                        speedLimitBytesPerSec = submission.speedLimitBytesPerSec,
                        locationMode = submission.locationMode,
                        customLocationUri = submission.customLocationUri,
                        categorizeEnabled = submission.categorizeEnabled,
                        startPaused = submission.startPaused,
                        onDismiss = {
                            this@showRedownloadDialog.showClintSnackbar(
                                message = getString(
                                    if (submission.startPaused) R.string.download_added_paused else R.string.toast_downloading,
                                    submission.filename
                                ),
                                actionLabel = getString(R.string.download_started_view_action),
                                onAction = { DownloadsActivity.open(this@showRedownloadDialog) }
                            )
                            dismiss()
                            ClintDownloadManager.remove(this@showRedownloadDialog, item.id, true)
                            lastRefreshMs = 0L
                        }
                    )
                }
            )
        }
    }
}

private fun DownloadsActivity.copyRedownloadLink(url: String) {
    copyToClipboard(getString(R.string.download_dialog_link_clip_label), url, getString(R.string.download_dialog_link_copied))
}

private fun DownloadsActivity.performRedownload(
    item: DownloadItem,
    filename: String,
    retryEnabled: Boolean,
    unmeteredOnly: Boolean,
    splitParts: Int,
    multithreadingParts: Int,
    speedLimitBytesPerSec: Long,
    locationMode: String,
    customLocationUri: String?,
    categorizeEnabled: Boolean,
    startPaused: Boolean,
    onDismiss: () -> Unit
) {
    fun startRedownload(effectiveUnmeteredOnly: Boolean) {
        if (DownloadFileHelper.isCustomLocationAccessible(this, locationMode, customLocationUri)) onDismiss()
        if (item.isStream) {
            ClintDownloadManager.enqueueStreamFromItem(this, item, filename, speedLimitBytesPerSec, locationMode, customLocationUri, categorizeEnabled, startPaused)
            return
        }
        val mega = item.mega
        if (mega != null) {
            ClintDownloadManager.enqueueMega(
                this, listOf(MegaDownloadEntry(mega, filename, item.totalBytes, item.url)), item.userAgent,
                retryEnabled, effectiveUnmeteredOnly, splitParts, multithreadingParts, speedLimitBytesPerSec,
                locationMode, customLocationUri, categorizeEnabled = categorizeEnabled, startPaused = startPaused
            )
            return
        }
        ClintDownloadManager.enqueue(this, item.url, filename, item.userAgent, item.referer, item.cookies, retryEnabled, effectiveUnmeteredOnly, splitParts, multithreadingParts, speedLimitBytesPerSec, locationMode, customLocationUri, categorizeEnabled = categorizeEnabled, pageUrl = item.pageUrl, startPaused = startPaused)
    }
    if (startPaused) {
        startRedownload(unmeteredOnly)
        return
    }
    confirmMeteredWarningThenProceed(unmeteredOnly) { effectiveUnmeteredOnly ->
        startRedownload(effectiveUnmeteredOnly)
    }
}
