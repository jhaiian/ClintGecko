package com.jhaiian.clint.browser.delegates

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadConflictDialogRequest
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadPlacement
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.hasUnfinishedDownloadNamed
import com.jhaiian.clint.downloads.resolveDownloadConflict
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.showClintSnackbar

internal const val PREF_BATTERY_OPT_ASKED = "battery_opt_asked"

private class PendingDownload(
    val url: String,
    val filename: String,
    val userAgent: String,
    val referer: String,
    val cookies: String,
    val retryEnabled: Boolean,
    val unmeteredOnly: Boolean,
    val splitParts: Int,
    val multithreadingParts: Int,
    val speedLimitBytesPerSec: Long,
    val locationMode: String,
    val customLocationUri: String?,
    val categorizeEnabled: Boolean,
    val scheduledStartAtMillis: Long,
    val pageUrl: String,
    val startPaused: Boolean,
    val onDismiss: () -> Unit,
    val onRename: () -> Unit,
    val onStarted: () -> Unit
) {
    fun withUnmeteredOnly(value: Boolean) = PendingDownload(
        url, filename, userAgent, referer, cookies, retryEnabled, value, splitParts, multithreadingParts, speedLimitBytesPerSec,
        locationMode, customLocationUri, categorizeEnabled, scheduledStartAtMillis, pageUrl, startPaused, onDismiss, onRename, onStarted
    )

    fun placement(activity: MainActivity): DownloadPlacement = DownloadPlacement.of(
        activity,
        DownloadItem(
            id = 0, url = url, filename = filename, userAgent = userAgent,
            locationMode = locationMode, customLocationUri = customLocationUri, categorizeEnabled = categorizeEnabled
        )
    )

    fun enqueue(activity: MainActivity) {
        ClintDownloadManager.enqueue(
            activity, url, filename, userAgent, referer, cookies, retryEnabled, unmeteredOnly, splitParts, multithreadingParts,
            speedLimitBytesPerSec, locationMode, customLocationUri, scheduledStartAtMillis, categorizeEnabled, pageUrl, startPaused
        )
    }
}

internal fun MainActivity.initiateDownload(
    url: String,
    filename: String,
    userAgent: String,
    referer: String,
    cookies: String,
    retryEnabled: Boolean,
    unmeteredOnly: Boolean,
    splitParts: Int,
    multithreadingParts: Int,
    speedLimitBytesPerSec: Long,
    locationMode: String,
    customLocationUri: String?,
    categorizeEnabled: Boolean,
    scheduledStartAtMillis: Long = 0L,
    onDismiss: () -> Unit = {},
    onRename: () -> Unit = {},
    onStarted: () -> Unit = {},
    pageUrl: String = "",
    startPaused: Boolean = false,
    skipMeteredPrompt: Boolean = false
) {
    val pending = PendingDownload(
        url, filename, userAgent, referer, cookies, retryEnabled, unmeteredOnly, splitParts, multithreadingParts, speedLimitBytesPerSec,
        locationMode, customLocationUri, categorizeEnabled, if (startPaused) 0L else scheduledStartAtMillis, pageUrl, startPaused,
        onDismiss, onRename, onStarted
    )
    if (startPaused) {
        enqueueWithStorageAccess(pending)
        return
    }
    if (unmeteredOnly && !skipMeteredPrompt && isNetworkMetered()) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.download_metered_warning_title),
            message = getString(R.string.download_metered_warning_message),
            positiveLabel = getString(R.string.action_yes),
            onPositive = { proceedWithDownload(pending.withUnmeteredOnly(false)) },
            negativeLabel = getString(R.string.action_no),
            onNegative = { proceedWithDownload(pending.withUnmeteredOnly(true)) },
            neutralLabel = getString(R.string.action_cancel)
        )
        return
    }
    proceedWithDownload(pending)
}

private fun MainActivity.proceedWithDownload(pending: PendingDownload) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val pm = getSystemService(PowerManager::class.java)
    if (!prefs.getBoolean(PREF_BATTERY_OPT_ASKED, false) &&
        !pm.isIgnoringBatteryOptimizations(packageName)
    ) {
        prefs.edit().putBoolean(PREF_BATTERY_OPT_ASKED, true).apply()
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.battery_opt_rationale_title),
            message = getString(R.string.battery_opt_rationale_message),
            cancelable = false,
            positiveLabel = getString(R.string.action_allow),
            onPositive = {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                enqueueWithStorageAccess(pending)
            },
            negativeLabel = getString(R.string.action_not_now),
            onNegative = { enqueueWithStorageAccess(pending) }
        )
        return
    }
    enqueueWithStorageAccess(pending)
}

private fun MainActivity.enqueueWithStorageAccess(pending: PendingDownload) {
    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P || isSystemPermissionGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
        checkConflictAndEnqueue(pending)
        return
    }
    uiState.confirmDialogConfig = ConfirmDialogConfig(
        title = getString(R.string.download_storage_permission_title),
        message = getString(R.string.download_storage_permission_message),
        positiveLabel = getString(R.string.action_allow),
        onPositive = {
            requestSystemPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) { granted ->
                if (granted) checkConflictAndEnqueue(pending) else pending.onDismiss()
            }
        },
        negativeLabel = getString(R.string.action_cancel),
        onNegative = { pending.onDismiss() }
    )
}

private fun MainActivity.checkConflictAndEnqueue(pending: PendingDownload) {
    val existing = ClintDownloadManager.findActiveDownloadForUrl(pending.url)
    if (existing != null) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.download_already_active_title),
            message = getString(R.string.download_already_active_message, existing.filename),
            positiveLabel = getString(R.string.action_download_anyway),
            onPositive = { checkFilenameConflictAndEnqueue(pending) },
            negativeLabel = getString(R.string.action_cancel)
        )
        return
    }
    checkFilenameConflictAndEnqueue(pending)
}

private fun MainActivity.checkFilenameConflictAndEnqueue(pending: PendingDownload) {
    val pendingMatch = ClintDownloadManager.downloadsFlow.value.firstOrNull {
        it.status in DownloadStatus.NOT_FINISHED && it.url == pending.url
    }
    val placement = pending.placement(this)

    fun start() {
        pending.onDismiss()
        pending.enqueue(this)
        pending.onStarted()
    }

    if (pendingMatch == null && !placement.holds(this, pending.filename)) {
        start()
        return
    }

    val existingFinished = pendingMatch == null && !hasUnfinishedDownloadNamed(pending.filename)
    uiState.conflictDialogRequest = resolveDownloadConflict(this, existingFinished, DownloadConflictDialogRequest(
        onAddDuplicate = { start() },
        onOverride = {
            if (pendingMatch != null) {
                ClintDownloadManager.remove(this, pendingMatch.id, deleteFile = true)
            } else {
                ClintDownloadManager.downloadsFlow.value
                    .filter { it.filename == pending.filename }
                    .forEach { ClintDownloadManager.remove(this, it.id, deleteFile = true) }
                placement.deleteExisting(this, pending.filename)
            }
            start()
        },
        onRename = pending.onRename,
        onUpdateLink = pendingMatch?.let { match ->
            {
                ClintDownloadManager.updateDownloadUrl(match.id, pending.url, pending.referer, pending.cookies)
                pending.onDismiss()
                showClintSnackbar(message = getString(R.string.media_capture_duplicate_link_updated))
            }
        }
    ))
}
