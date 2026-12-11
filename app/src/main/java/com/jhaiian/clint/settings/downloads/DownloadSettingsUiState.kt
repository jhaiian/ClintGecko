package com.jhaiian.clint.settings.downloads

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadManagerAppIds
import com.jhaiian.clint.downloads.DownloadSavedLocations
import com.jhaiian.clint.downloads.DownloadScheduleMonitor
import com.jhaiian.clint.settings.common.StoredPref
import com.jhaiian.clint.settings.common.stored
import com.jhaiian.clint.util.DEFAULT_MEASUREMENT_SYSTEM
import com.jhaiian.clint.util.MEASUREMENT_SYSTEM_BINARY
import com.jhaiian.clint.util.MEASUREMENT_SYSTEM_DECIMAL
import com.jhaiian.clint.util.PREF_MEASUREMENT_SYSTEM
import com.jhaiian.clint.util.setMeasurementSystemDecimal

enum class DownloadSettingsDialog {
    MEASUREMENT_SYSTEM, RETRY_COUNT, RETRY_INTERVAL, SPEED_LIMIT, TOTAL_SPEED_LIMIT, DOWNLOAD_MANAGER, DIALOG_UI, DUPLICATE_HANDLING
}

class DownloadSettingsUiState(private val context: Context) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)

    var downloadManagerApp by prefs.stored(DownloadSettingsKeys.DOWNLOAD_MANAGER)
    var customDownloadManagerPackage by StoredPref(
        prefs.getString(DownloadSettingsKeys.PREF_CUSTOM_DOWNLOAD_MANAGER_PACKAGE, null),
        { prefs.edit().putString(DownloadSettingsKeys.PREF_CUSTOM_DOWNLOAD_MANAGER_PACKAGE, it).apply() }
    )
        private set

    var locationMode by prefs.stored(DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE)
        private set
    var customUri by mutableStateOf(prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)?.let { Uri.parse(it) })
        private set
    var savedLocations by mutableStateOf(DownloadSavedLocations.list(context))
        private set
    var categorizeDownloads by prefs.stored(DownloadSettingsKeys.CATEGORIZE_DOWNLOADS)

    var dialogUi by prefs.stored(DownloadSettingsKeys.DOWNLOAD_DIALOG_UI)
    var duplicateHandling by prefs.stored(DownloadSettingsKeys.DUPLICATE_HANDLING)
    var measurementSystemDecimal by StoredPref(
        prefs.getString(PREF_MEASUREMENT_SYSTEM, DEFAULT_MEASUREMENT_SYSTEM) == MEASUREMENT_SYSTEM_DECIMAL,
        { prefs.edit().putString(PREF_MEASUREMENT_SYSTEM, if (it) MEASUREMENT_SYSTEM_DECIMAL else MEASUREMENT_SYSTEM_BINARY).apply() },
        { setMeasurementSystemDecimal(it) }
    )

    var unmeteredOnly by prefs.stored(DownloadSettingsKeys.UNMETERED_ONLY)
    var scheduleEnabled by prefs.stored(DownloadSettingsKeys.SCHEDULE_ENABLED) { DownloadScheduleMonitor.onScheduleChanged(context) }
    var scheduleStartMinutes by prefs.stored(DownloadSettingsKeys.SCHEDULE_START_MINUTES) { DownloadScheduleMonitor.onScheduleChanged(context) }
    var scheduleEndMinutes by prefs.stored(DownloadSettingsKeys.SCHEDULE_END_MINUTES) { DownloadScheduleMonitor.onScheduleChanged(context) }

    var concurrentDownloads by prefs.stored(DownloadSettingsKeys.CONCURRENT_DOWNLOADS) { ClintDownloadManager.applyConcurrentLimit(context) }
    var splitParts by prefs.stored(DownloadSettingsKeys.SPLIT_PARTS)
    var multithreadingParts by prefs.stored(DownloadSettingsKeys.MULTITHREADING_PARTS)
    var concurrentSegments by prefs.stored(DownloadSettingsKeys.STREAM_CONCURRENT_SEGMENTS)

    var speedLimitAmount by prefs.stored(DownloadSettingsKeys.SPEED_LIMIT_AMOUNT)
    var speedLimitUnit by prefs.stored(DownloadSettingsKeys.SPEED_LIMIT_UNIT)
    var totalSpeedLimitAmount by prefs.stored(DownloadSettingsKeys.TOTAL_SPEED_LIMIT_AMOUNT)
    var totalSpeedLimitUnit by prefs.stored(DownloadSettingsKeys.TOTAL_SPEED_LIMIT_UNIT)

    var retryEnabled by prefs.stored(DownloadSettingsKeys.RETRY_ENABLED)
    var retryUnrecoverable by prefs.stored(DownloadSettingsKeys.RETRY_UNRECOVERABLE)
    var retryCount by prefs.stored(DownloadSettingsKeys.RETRY_COUNT)
    var retryInterval by prefs.stored(DownloadSettingsKeys.RETRY_INTERVAL)

    var historyNormal by prefs.stored(DownloadSettingsKeys.HISTORY_NORMAL)
    var historyIncognito by prefs.stored(DownloadSettingsKeys.HISTORY_INCOGNITO)
    var keepScreenOn by prefs.stored(DownloadSettingsKeys.KEEP_SCREEN_ON)
    var downloadLog by prefs.stored(DownloadSettingsKeys.DOWNLOAD_LOG)
    var quickDownload by prefs.stored(DownloadSettingsKeys.QUICK_DOWNLOAD)
    var quickDownloadImages by prefs.stored(DownloadSettingsKeys.QUICK_DOWNLOAD_IMAGES)
    var detectMegaLinks by prefs.stored(DownloadSettingsKeys.DETECT_MEGA_LINKS)

    val showGrantAllFilesAccessRow = DownloadSettings.GRANT_ALL_FILES_ACCESS.isAvailable(context)
    var ignoringBatteryOptimizations by mutableStateOf(isIgnoringBatteryOptimizations())
        private set
    var allFilesAccessGranted by mutableStateOf(isAllFilesAccessGranted())
        private set

    var openDialog by mutableStateOf<DownloadSettingsDialog?>(null)

    fun refreshSystemAccess() {
        ignoringBatteryOptimizations = isIgnoringBatteryOptimizations()
        if (showGrantAllFilesAccessRow) allFilesAccessGranted = isAllFilesAccessGranted()
    }

    fun selectCustomDownloadManager(packageName: String) {
        customDownloadManagerPackage = packageName
        downloadManagerApp = DownloadManagerAppIds.CUSTOM
    }

    fun selectLocationMode(mode: String): Boolean {
        locationMode = mode
        if (mode != DownloadSettingsKeys.MODE_CUSTOM || customUri != null) return false
        val firstSaved = savedLocations.firstOrNull() ?: return true
        selectSavedLocation(firstSaved)
        return false
    }

    fun selectSavedLocation(uri: Uri) {
        DownloadSavedLocations.setDefault(context, uri)
        customUri = uri
    }

    fun addSavedLocation(uri: Uri) {
        selectSavedLocation(uri)
        savedLocations = DownloadSavedLocations.list(context)
    }

    fun removeSavedLocation(uri: Uri) {
        customUri = DownloadSavedLocations.remove(context, uri)
        savedLocations = DownloadSavedLocations.list(context)
        if (savedLocations.isEmpty()) locationMode = DownloadSettingsKeys.MODE_DEFAULT
    }

    private fun isIgnoringBatteryOptimizations(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    private fun isAllFilesAccessGranted(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
}
