package com.jhaiian.clint.browser.delegates

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.downloads.DEFAULT_SPEED_LIMIT_UNIT
import com.jhaiian.clint.downloads.DownloadRequestDialog
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.DownloadRequestSubmission
import com.jhaiian.clint.downloads.checkFat32FileSizeLimit
import com.jhaiian.clint.downloads.checkStorageAvailable
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.downloads.torrent.TorrentOrigin
import com.jhaiian.clint.mediacapture.VideoPreviewActivity
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.OverlayHostActivity
import com.jhaiian.clint.ui.SnackbarHostActivity
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.mega.MegaLink
import com.jhaiian.clint.downloads.sendToExternalDownloadManager
import com.jhaiian.clint.lucky.LuckyHandoff
import java.io.File
import com.jhaiian.clint.util.get
import com.jhaiian.clint.downloads.DownloadManagerAppIds
import com.jhaiian.clint.util.copyToClipboard

interface DownloadFolderPickerHost : OverlayHostActivity {
    fun pickDownloadFolder(onPicked: (Uri) -> Unit)
}

internal fun Context.handsOffToExternalDownloadManager(
    url: String,
    filename: String,
    userAgent: String,
    referer: String,
    cookies: String
): Boolean {
    val downloadManagerApp = PreferenceManager.getDefaultSharedPreferences(this)[DownloadSettingsKeys.DOWNLOAD_MANAGER]
    return downloadManagerApp != DownloadManagerAppIds.CLINT &&
        sendToExternalDownloadManager(this, downloadManagerApp, url, filename, userAgent, referer, cookies)
}

internal fun MainActivity.showDownloadDialog(
    url: String,
    filename: String,
    userAgent: String,
    referer: String,
    cookies: String,
    forceQuick: Boolean = false,
    pageUrl: String = referer,
    saveTorrentFile: Boolean = false
) {
    if (!saveTorrentFile && TorrentLinks.isTorrentFile(filename) && TorrentLinks.opensInClint(this)) {
        showTorrentDownload(TorrentOrigin.Link(url, userAgent, referer, cookies)) {
            showDownloadDialog(url, filename, userAgent, referer, cookies, forceQuick, pageUrl, saveTorrentFile = true)
        }
        return
    }
    if (handsOffToExternalDownloadManager(url, filename, userAgent, referer, cookies)) return
    MegaLink.parse(url)?.let { link ->
        showMegaDownload(link, userAgent)
        return
    }
    mountLinkDownloadDialog(url, filename, userAgent, referer, cookies, forceQuick) { submission, dismiss, onRename ->
        initiateDownload(
            url, submission.filename, userAgent, referer, cookies,
            submission.retryEnabled, submission.unmeteredOnly, submission.splitParts, submission.multithreadingParts, submission.speedLimitBytesPerSec,
            submission.locationMode, submission.customLocationUri, submission.categorizeEnabled, submission.scheduledStartAtMillis,
            onDismiss = dismiss,
            onRename = onRename,
            onStarted = {
                if (submission.startPaused) showDownloadAddedSnackbar(submission.filename)
                else showDownloadStartedSnackbar(submission.filename, submission.locationMode, submission.customLocationUri)
            },
            pageUrl = pageUrl,
            startPaused = submission.startPaused
        )
    }
}

internal fun <T> T.mountLinkDownloadDialog(
    url: String,
    filename: String,
    userAgent: String,
    referer: String,
    cookies: String,
    forceQuick: Boolean,
    onSubmit: (DownloadRequestSubmission, dismiss: () -> Unit, onRename: () -> Unit) -> Unit
) where T : ClintActivity, T : DownloadFolderPickerHost {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    mountDownloadRequestDialog(
        forceQuick = forceQuick,
        url = url,
        onCopyLink = { copyDownloadRequestLink(url) },
        initialFilename = filename,
        contentLengthBytes = -1L,
        fetchUrl = url,
        fetchUserAgent = userAgent,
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
        onPlay = { name -> VideoPreviewActivity.startDirect(this, url, name, userAgent, referer, cookies) },
        onPlayWithLucky = { name -> LuckyHandoff.playStream(this, url, name, userAgent, referer, cookies) },
        onSubmit = onSubmit
    )
}

internal fun <T> T.showDownloadDialogForBlob(
    blob: File,
    filename: String,
    mimeType: String,
    forceQuick: Boolean = false,
    saveTorrentFile: Boolean = false
) where T : ClintActivity, T : DownloadFolderPickerHost, T : SnackbarHostActivity {
    if (!saveTorrentFile && TorrentLinks.isTorrentFile(filename, mimeType) && TorrentLinks.opensInClint(this)) {
        showTorrentDownload(TorrentOrigin.LocalFile(blob)) {
            showDownloadDialogForBlob(blob, filename, mimeType, forceQuick, saveTorrentFile = true)
        }
        return
    }
    val blobLabel = getString(R.string.download_dialog_blob_label)
    mountDownloadRequestDialog(
        forceQuick = forceQuick,
        url = blobLabel,
        onCopyLink = { copyDownloadRequestLink(blobLabel) },
        initialFilename = filename,
        contentLengthBytes = blob.length(),
        checkStorage = false,
        showOptions = false,
        showStorageInfo = true,
        initialLocationMode = PreferenceManager.getDefaultSharedPreferences(this)[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE],
        initialCustomUri = PreferenceManager.getDefaultSharedPreferences(this)
            .getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)?.let { Uri.parse(it) },
        onSubmit = { submission, dismiss, _ ->
            val prefs = PreferenceManager.getDefaultSharedPreferences(this)
            val locationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
            val customLocationUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)
            if (DownloadFileHelper.isCustomLocationAccessible(this, locationMode, customLocationUri)) {
                if (submission.startPaused) {
                    showDownloadAddedSnackbar(submission.filename)
                } else {
                    showClintSnackbar(
                        message = getString(R.string.toast_downloading, submission.filename),
                        actionLabel = getString(R.string.download_started_view_action),
                        onAction = { DownloadsActivity.open(this) }
                    )
                }
            }
            dismiss()
            ClintDownloadManager.enqueueBlob(this, blob, submission.filename, mimeType, submission.startPaused)
        }
    )
}

internal fun <T> T.showDownloadAddedSnackbar(filename: String) where T : ClintActivity, T : SnackbarHostActivity {
    showClintSnackbar(
        message = getString(R.string.download_added_paused, filename),
        actionLabel = getString(R.string.download_started_view_action),
        onAction = { DownloadsActivity.open(this) }
    )
}

internal fun <T> T.showDownloadStartedSnackbar(filename: String, locationMode: String, customLocationUri: String?) where T : ClintActivity, T : SnackbarHostActivity {
    if (DownloadFileHelper.isCustomLocationAccessible(this, locationMode, customLocationUri)) {
        showClintSnackbar(
            message = getString(R.string.toast_downloading, filename),
            actionLabel = getString(R.string.download_started_view_action),
            onAction = { DownloadsActivity.open(this) }
        )
    }
}

internal fun Context.copyDownloadRequestLink(text: String) {
    copyToClipboard(getString(R.string.download_dialog_link_clip_label), text, getString(R.string.download_dialog_link_copied))
}

internal fun <T> T.mountDownloadRequestDialog(
    forceQuick: Boolean = false,
    allowQuick: Boolean = true,
    url: String,
    onCopyLink: () -> Unit,
    initialFilename: String,
    contentLengthBytes: Long,
    fileSizeDisplayOverride: String? = null,
    fetchUrl: String? = null,
    fetchUserAgent: String = "",
    checkStorage: Boolean,
    showOptions: Boolean,
    showStorageInfo: Boolean = showOptions,
    showSplitAndMultithreading: Boolean = showOptions,
    showConcurrentSegments: Boolean = false,
    initialConcurrentSegments: Int = 12,
    initialLocationMode: String,
    initialCustomUri: Uri?,
    initialRetryEnabled: Boolean = false,
    initialUnmeteredOnly: Boolean = false,
    initialSplitParts: Int = 1,
    initialMultithreadingParts: Int = 1,
    initialSpeedLimitAmount: Int = 0,
    initialSpeedLimitUnit: String = DEFAULT_SPEED_LIMIT_UNIT,
    showAddButton: Boolean = true,
    batchCount: Int = 0,
    largestFileBytes: Long = -1L,
    onPlay: ((filename: String) -> Unit)? = null,
    onPlayWithLucky: ((filename: String) -> Unit)? = null,
    onSubmit: (DownloadRequestSubmission, dismiss: () -> Unit, onRename: () -> Unit) -> Unit
) where T : ClintActivity, T : DownloadFolderPickerHost {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)

    val dismiss: () -> Unit = { overlayContent = null }

    fun mountFull() { overlayContent = {
        ClintComposeTheme {
            androidx.compose.runtime.key(url, initialFilename) { DownloadRequestDialog(
                url = url,
                onCopyLink = onCopyLink,
                initialFilename = initialFilename,
                contentLengthBytes = contentLengthBytes,
                fileSizeDisplayOverride = fileSizeDisplayOverride,
                fetchUrl = fetchUrl,
                fetchUserAgent = fetchUserAgent,
                checkStorage = checkStorage,
                showOptions = showOptions,
                showStorageInfo = showStorageInfo,
                showSplitAndMultithreading = showSplitAndMultithreading,
                showConcurrentSegments = showConcurrentSegments,
                initialConcurrentSegments = initialConcurrentSegments,
                initialLocationMode = initialLocationMode,
                initialCustomUri = initialCustomUri,
                initialRetryEnabled = initialRetryEnabled,
                initialUnmeteredOnly = initialUnmeteredOnly,
                initialSplitParts = initialSplitParts,
                initialMultithreadingParts = initialMultithreadingParts,
                initialSpeedLimitAmount = initialSpeedLimitAmount,
                initialSpeedLimitUnit = initialSpeedLimitUnit,
                showAddButton = showAddButton,
                batchCount = batchCount,
                largestFileBytes = largestFileBytes,
                onPlay = onPlay,
                onPlayWithLucky = onPlayWithLucky,
                fragmentManager = supportFragmentManager,
                onLaunchFolderPicker = { onPicked ->
                    pickDownloadFolder { uri ->
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                        onPicked(uri)
                    }
                },
                onDismiss = dismiss,
                onSubmit = { submission, onDismissFromSubmit, onRename -> onSubmit(submission, onDismissFromSubmit, onRename) }
            ) }
        }
    } }

    if (forceQuick || (allowQuick && prefs[DownloadSettingsKeys.QUICK_DOWNLOAD])) {
        val storageError = checkStorageAvailable(this, contentLengthBytes, initialLocationMode, initialCustomUri)
        val fat32Error = checkFat32FileSizeLimit(this, largestFileBytes.takeIf { it > 0L } ?: contentLengthBytes, initialLocationMode, initialCustomUri)
        if (storageError == null && fat32Error == null) {
            val submission = DownloadRequestSubmission(
                filename = initialFilename,
                retryEnabled = initialRetryEnabled,
                unmeteredOnly = initialUnmeteredOnly,
                splitParts = initialSplitParts,
                multithreadingParts = initialMultithreadingParts,
                speedLimitBytesPerSec = resolveSpeedLimitBytesPerSec(this, initialSpeedLimitAmount, initialSpeedLimitUnit),
                locationMode = initialLocationMode,
                customLocationUri = initialCustomUri?.toString(),
                categorizeEnabled = DownloadCategories.isEnabled(this),
                scheduledStartAtMillis = 0L,
                concurrentSegments = initialConcurrentSegments
            )
            onSubmit(submission, dismiss) { mountFull() }
            return
        }
    }
    mountFull()
}

internal fun downloadFolderPickerIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
    addFlags(
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
    )
}

internal fun MainActivity.launchDownloadDialogFolderPicker() {
    downloadDialogFolderPickerLauncher.launch(downloadFolderPickerIntent())
}
