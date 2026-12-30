package com.jhaiian.clint.downloads.torrent

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.delegates.PREF_BATTERY_OPT_ASKED
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.checkFat32FileSizeLimit
import com.jhaiian.clint.downloads.checkStorageAvailable
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.formatStorageBytes
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

internal class TorrentAddFlow(private val activity: ClintActivity, private val state: TorrentAddState) {

    private class SizeProblem(@StringRes val title: Int, val message: String)

    private val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
    private val questions = state.questions

    suspend fun add(startPaused: Boolean): String? {
        val request = state.request() ?: return null
        if (state.stopsForDuplicate(request.source.infoHash)) return null
        if (!canReachFolder() || !canWriteDownloads()) return null
        val source = chooseExisting(request) ?: return null
        if (!fits(request, source)) return null
        val unmeteredOnly = if (startPaused) state.unmeteredOnly else chooseNetwork() ?: return null
        if (!startPaused) askForBackgroundWork()
        enqueue(request, source, unmeteredOnly, startPaused)
        return request.name
    }

    private suspend fun canReachFolder(): Boolean {
        val isReachable = withContext(Dispatchers.IO) {
            DownloadFileHelper.isCustomLocationAccessible(activity, state.locationMode, state.folder?.toString())
        }
        if (isReachable) return true
        questions.ask(
            title = R.string.download_location_invalid_title,
            message = activity.getString(R.string.download_location_invalid_message),
            cancelLabel = R.string.action_cancel,
            choices = listOf(TorrentChoice(R.string.download_location_use_default_action, Unit))
        ) ?: return false
        prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE] = DownloadSettingsKeys.MODE_DEFAULT
        state.locationMode = DownloadSettingsKeys.MODE_DEFAULT
        return true
    }

    private suspend fun canWriteDownloads(): Boolean {
        if (state.folder != null || !DownloadFileHelper.needsLegacyStoragePermission(activity)) return true
        questions.ask(
            title = R.string.download_storage_permission_title,
            message = activity.getString(R.string.download_storage_permission_message),
            cancelLabel = R.string.action_cancel,
            choices = listOf(TorrentChoice(R.string.action_allow, Unit))
        ) ?: return false
        if (requestStoragePermission()) return true
        questions.ask(
            title = R.string.download_storage_permission_title,
            message = activity.getString(R.string.download_storage_permission_denied_message),
            cancelLabel = R.string.action_cancel,
            choices = listOf(TorrentChoice(R.string.action_open_settings, Unit))
        )?.let { activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri())) }
        return false
    }

    private suspend fun requestStoragePermission(): Boolean = suspendCancellableCoroutine { continuation ->
        activity.requestLegacyStoragePermission { granted -> if (continuation.isActive) continuation.resume(granted) }
    }

    private suspend fun chooseExisting(request: TorrentRequest): TorrentSource? {
        val metadata = request.metadata ?: return request.source
        if (!withContext(Dispatchers.IO) { isAlreadyThere(request, metadata) }) return request.source
        val reuse = questions.ask(
            title = R.string.torrent_existing_title,
            message = activity.getString(R.string.torrent_existing_message, request.name),
            cancelLabel = R.string.action_cancel,
            choices = listOf(
                TorrentChoice(R.string.torrent_existing_reuse, true, Icons.Filled.FolderOpen),
                TorrentChoice(R.string.torrent_existing_second_copy, false, Icons.Filled.Download)
            )
        ) ?: return null
        return request.source.copy(reuseExisting = reuse)
    }

    private fun isAlreadyThere(request: TorrentRequest, metadata: TorrentMetadata): Boolean {
        val placement = state.placement()
        if (placement.viaTemp) return false
        val existing = File(placement.directoryForCategory(request.source.category), request.name)
        if (existing == state.replaces?.torrent?.root) return false
        return if (metadata.multiFile) existing.isDirectory else existing.isFile
    }

    private suspend fun fits(request: TorrentRequest, source: TorrentSource): Boolean {
        if (request.metadata == null) return true
        val needsSpace = !source.reuseExisting && state.replaces == null
        val problem = withContext(Dispatchers.IO) { sizeProblem(request, needsSpace) } ?: return true
        questions.ask<Unit>(problem.title, problem.message, cancelLabel = R.string.action_ok, choices = emptyList())
        return false
    }

    private fun sizeProblem(request: TorrentRequest, needsSpace: Boolean): SizeProblem? {
        val tooLarge = checkFat32FileSizeLimit(activity, request.biggestFileBytes, state.locationMode, state.folder)
        if (tooLarge != null) return SizeProblem(R.string.download_error_fat32_title, tooLarge)
        if (!needsSpace) return null
        val noSpace = if (movesWithinPhone()) {
            spaceForMoving(request.totalBytes + request.biggestFileBytes)
        } else {
            checkStorageAvailable(activity, request.totalBytes, state.locationMode, state.folder)
        }
        return noSpace?.let { SizeProblem(R.string.download_error_storage_title, it) }
    }

    private fun movesWithinPhone(): Boolean =
        state.folder?.lastPathSegment?.startsWith("primary:") == true && state.placement().viaTemp

    private fun spaceForMoving(needed: Long): String? {
        val free = StatFs(Environment.getExternalStorageDirectory().absolutePath).availableBytes
        if (free >= needed) return null
        return activity.getString(R.string.torrent_error_move_space, formatStorageBytes(needed), formatStorageBytes(free))
    }

    private suspend fun chooseNetwork(): Boolean? {
        val isMetered = activity.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
        if (!state.unmeteredOnly || !isMetered) return state.unmeteredOnly
        return questions.ask(
            title = R.string.download_metered_warning_title,
            message = activity.getString(R.string.download_metered_warning_message),
            cancelLabel = R.string.action_cancel,
            choices = listOf(TorrentChoice(R.string.action_no, true), TorrentChoice(R.string.action_yes, false))
        )
    }

    private suspend fun askForBackgroundWork() {
        val powerManager = activity.getSystemService(PowerManager::class.java)
        if (prefs.getBoolean(PREF_BATTERY_OPT_ASKED, false) || powerManager.isIgnoringBatteryOptimizations(activity.packageName)) return
        prefs.edit().putBoolean(PREF_BATTERY_OPT_ASKED, true).apply()
        val isAllowed = questions.ask(
            title = R.string.battery_opt_rationale_title,
            message = activity.getString(R.string.battery_opt_rationale_message),
            cancelLabel = null,
            choices = listOf(TorrentChoice(R.string.action_not_now, false), TorrentChoice(R.string.action_allow, true))
        )
        if (isAllowed == true) activity.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri()))
    }

    private fun packageUri(): Uri = Uri.parse("package:${activity.packageName}")

    private fun enqueue(request: TorrentRequest, source: TorrentSource, unmeteredOnly: Boolean, startPaused: Boolean) {
        val replaced = state.replaces
        ClintDownloadManager.enqueueTorrent(
            activity, source, request.name, request.totalBytes, request.metadata,
            retryEnabled = replaced?.retryEnabled ?: prefs[DownloadSettingsKeys.RETRY_ENABLED],
            unmeteredOnly = unmeteredOnly,
            speedLimitBytesPerSec = replaced?.speedLimitBytesPerSec ?: resolveSpeedLimitBytesPerSec(
                activity, prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT], prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT]
            ),
            locationMode = state.locationMode,
            customLocationUri = state.folder?.toString(),
            categorizeEnabled = state.categorizeEnabled,
            startPaused = startPaused,
            startAfter = replaced?.let { ClintDownloadManager.remove(activity, it.id, deleteFile = true) }
        )
    }
}
