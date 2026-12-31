package com.jhaiian.clint.settings.downloads

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material.icons.filled.ViewCompact
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import com.jhaiian.clint.BuildConfig
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentEngine
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object DownloadSettings {
    val APPEARANCE = SettingSpec(R.string.download_appearance_title, Icons.Filled.Palette, R.string.download_appearance_summary)
    val TORRENTS = SettingSpec(R.string.torrent_settings_title, Icons.Filled.Hub, R.string.torrent_settings_summary, isAvailable = { TorrentEngine.isSupported })
    val SAVED_LOCATIONS = SettingSpec(R.string.download_saved_locations_title, Icons.Filled.Folder, R.string.download_saved_locations_summary)
    val CATEGORIZE = SettingSpec(R.string.download_categorize_title, Icons.Filled.Category, R.string.download_categorize_summary)
    val DUPLICATE_HANDLING = SettingSpec(R.string.download_duplicate_handling_title, Icons.Filled.FileCopy)
    val QUICK_DOWNLOAD = SettingSpec(R.string.download_quick_download_title, Icons.Filled.FlashOn, R.string.download_quick_download_summary)
    val QUICK_DOWNLOAD_IMAGES = SettingSpec(R.string.download_quick_download_images_title, Icons.Filled.Image, R.string.download_quick_download_images_summary)
    val DETECT_MEGA = SettingSpec(R.string.download_detect_mega_title, Icons.Filled.CloudDownload, R.string.download_detect_mega_summary)
    val KEEP_SCREEN_ON = SettingSpec(R.string.download_keep_screen_on_title, Icons.Filled.Visibility, R.string.download_keep_screen_on_summary)
    val LOG = SettingSpec(R.string.download_log_title, Icons.Filled.BugReport, R.string.download_log_summary)
    val DIALOG_UI = SettingSpec(R.string.download_dialog_ui_title, Icons.Filled.ViewCompact)
    val HISTORY_NORMAL = SettingSpec(R.string.download_history_normal_title, Icons.Filled.History, R.string.download_history_normal_summary)
    val HISTORY_INCOGNITO = SettingSpec(R.string.download_history_incognito_title, Icons.Filled.VisibilityOff, R.string.download_history_incognito_summary)
    val UNMETERED_ONLY = SettingSpec(R.string.download_unmetered_only_title, Icons.Filled.Wifi, R.string.download_unmetered_only_summary)
    val SCHEDULE_ENABLED = SettingSpec(R.string.download_schedule_enabled_title, Icons.Filled.DateRange)
    val SCHEDULE_START = SettingSpec(R.string.download_schedule_start_title, Icons.Filled.HourglassEmpty)
    val SCHEDULE_END = SettingSpec(R.string.download_schedule_end_title, Icons.Filled.HourglassEmpty)
    val CONCURRENT = SettingSpec(R.string.download_concurrent_title, Icons.Filled.HourglassBottom, R.string.download_concurrent_desc)
    val SPLIT_PARTS = SettingSpec(R.string.download_split_parts_title, Icons.Filled.Splitscreen, R.string.download_split_parts_desc)
    val MULTITHREADING = SettingSpec(R.string.download_multithreading_title, Icons.Filled.KeyboardDoubleArrowDown, R.string.download_multithreading_desc)
    val CONCURRENT_SEGMENTS = SettingSpec(R.string.download_concurrent_segments_title, Icons.Filled.VideoSettings, R.string.download_concurrent_segments_desc)
    val SPEED_LIMIT = SettingSpec(R.string.download_speed_limit_title, Icons.Filled.Speed)
    val TOTAL_SPEED_LIMIT = SettingSpec(R.string.download_total_speed_limit_title, Icons.Filled.Speed)
    val RETRY_ENABLED = SettingSpec(R.string.download_retry_enabled_title, Icons.Filled.RestartAlt, R.string.download_retry_enabled_summary)
    val RETRY_UNRECOVERABLE = SettingSpec(R.string.download_retry_unrecoverable_title, Icons.Filled.Storage, R.string.download_retry_unrecoverable_summary)
    val RETRY_COUNT = SettingSpec(R.string.download_retry_count_title, Icons.Filled.Numbers)
    val RETRY_INTERVAL = SettingSpec(R.string.download_retry_interval_title, Icons.Filled.HourglassEmpty)
    val MEASUREMENT_SYSTEM = SettingSpec(R.string.measurement_system_title, Icons.Filled.FormatSize)
    val IGNORE_BATTERY_OPT = SettingSpec(R.string.download_ignore_battery_opt_title, Icons.Filled.BatterySaver, R.string.download_ignore_battery_opt_summary)
    val GRANT_ALL_FILES_ACCESS = SettingSpec(
        R.string.download_grant_all_files_access_title, Icons.Filled.Folder, R.string.download_grant_all_files_access_summary,
        isAvailable = { !BuildConfig.IS_FOSS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R }
    )
    val MANAGER = SettingSpec(R.string.download_manager_title, Icons.Filled.Apps)

    val APPEARANCE_SECTION = SettingsGroupSpec(R.string.download_appearance_section, APPEARANCE)
    val TORRENTS_SECTION = SettingsGroupSpec(null, TORRENTS)
    val LOCATION = SettingsGroupSpec(R.string.download_section_location, SAVED_LOCATIONS, CATEGORIZE)
    val GENERAL = SettingsGroupSpec(R.string.download_section_general, DUPLICATE_HANDLING, QUICK_DOWNLOAD, QUICK_DOWNLOAD_IMAGES, DETECT_MEGA, KEEP_SCREEN_ON, LOG)
    val DIALOG_UI_SECTION = SettingsGroupSpec(R.string.download_section_dialog_ui, DIALOG_UI)
    val HISTORY = SettingsGroupSpec(R.string.download_section_history, HISTORY_NORMAL, HISTORY_INCOGNITO)
    val NETWORK = SettingsGroupSpec(R.string.download_section_network, UNMETERED_ONLY)
    val SCHEDULING = SettingsGroupSpec(R.string.download_section_scheduling, SCHEDULE_ENABLED, SCHEDULE_START, SCHEDULE_END)
    val CONCURRENT_SECTION = SettingsGroupSpec(R.string.download_section_concurrent, CONCURRENT)
    val SPLIT_PARTS_SECTION = SettingsGroupSpec(R.string.download_section_split_parts, SPLIT_PARTS)
    val MULTITHREADING_SECTION = SettingsGroupSpec(R.string.download_section_multithreading, MULTITHREADING)
    val STREAM_SEGMENTS = SettingsGroupSpec(R.string.download_section_stream_segments, CONCURRENT_SEGMENTS)
    val SPEED_LIMIT_SECTION = SettingsGroupSpec(R.string.download_section_speed_limit, SPEED_LIMIT, TOTAL_SPEED_LIMIT)
    val RETRY = SettingsGroupSpec(R.string.download_section_retry, RETRY_ENABLED, RETRY_UNRECOVERABLE, RETRY_COUNT, RETRY_INTERVAL)
    val MEASUREMENT = SettingsGroupSpec(R.string.download_section_measurement, MEASUREMENT_SYSTEM)
    val PERMISSIONS = SettingsGroupSpec(R.string.download_section_permissions, IGNORE_BATTERY_OPT, GRANT_ALL_FILES_ACCESS)
    val MANAGER_SECTION = SettingsGroupSpec(R.string.download_section_manager, MANAGER)

    val groups = listOf(
        APPEARANCE_SECTION, TORRENTS_SECTION, LOCATION, GENERAL, DIALOG_UI_SECTION, HISTORY, NETWORK, SCHEDULING, CONCURRENT_SECTION,
        SPLIT_PARTS_SECTION, MULTITHREADING_SECTION, STREAM_SEGMENTS, SPEED_LIMIT_SECTION, RETRY, MEASUREMENT, PERMISSIONS, MANAGER_SECTION
    )
}
