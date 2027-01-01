package com.jhaiian.clint.settings.downloads

import com.jhaiian.clint.downloads.DEFAULT_SPEED_LIMIT_UNIT
import com.jhaiian.clint.downloads.DownloadManagerAppIds
import com.jhaiian.clint.downloads.torrent.TorrentEncryption
import com.jhaiian.clint.util.BoolPref
import com.jhaiian.clint.util.EnumPref
import com.jhaiian.clint.util.IntPref
import com.jhaiian.clint.util.LongPref
import com.jhaiian.clint.util.StringPref

object DownloadSettingsKeys {
    const val MODE_DEFAULT = "default"
    const val MODE_CUSTOM = "custom"
    const val DIALOG_UI_STANDARD = "standard"
    const val DIALOG_UI_COMPACT = "compact"
    const val DUPLICATE_ASK = "ask"
    const val DUPLICATE_ADD = "duplicate"
    const val DUPLICATE_OVERWRITE = "overwrite"

    const val PREF_DOWNLOAD_CUSTOM_URI = "download_custom_uri"
    const val PREF_DOWNLOAD_SAVED_LOCATIONS = "download_saved_locations"
    const val PREF_TORRENT_WATCH_SEEN = "torrent_watch_seen"
    const val PREF_LIBRARY_VIEW_MODE = "download_library_view_mode"
    const val PREF_CUSTOM_DOWNLOAD_MANAGER_PACKAGE = "download_manager_custom_package"

    val DOWNLOAD_LOCATION_MODE = StringPref("download_location_mode", MODE_DEFAULT)
    val UNMETERED_ONLY = BoolPref("download_unmetered_only", false)
    val SCHEDULE_ENABLED = BoolPref("download_schedule_enabled", false)
    val SCHEDULE_START_MINUTES = IntPref("download_schedule_start_minutes", 23 * 60)
    val SCHEDULE_END_MINUTES = IntPref("download_schedule_end_minutes", 7 * 60)
    val RETRY_ENABLED = BoolPref("download_retry_enabled", true)
    val RETRY_UNRECOVERABLE = BoolPref("download_retry_unrecoverable", false)
    val RETRY_COUNT = IntPref("download_retry_count", 10)
    val RETRY_INTERVAL = IntPref("download_retry_interval", 5)
    val CONCURRENT_DOWNLOADS = IntPref("download_concurrent_limit", 1)
    val SPLIT_PARTS = IntPref("download_split_parts", 0)
    val MULTITHREADING_PARTS = IntPref("download_multithreading_parts", 0)
    val STREAM_CONCURRENT_SEGMENTS = IntPref("stream_concurrent_segments", 0)
    val SPEED_LIMIT_AMOUNT = IntPref("download_speed_limit_amount", 0)
    val SPEED_LIMIT_UNIT = StringPref("download_speed_limit_unit", DEFAULT_SPEED_LIMIT_UNIT)
    val TOTAL_SPEED_LIMIT_AMOUNT = IntPref("download_total_speed_limit_amount", 0)
    val TOTAL_SPEED_LIMIT_UNIT = StringPref("download_total_speed_limit_unit", DEFAULT_SPEED_LIMIT_UNIT)
    val PUSH_NOTIFICATIONS = BoolPref("download_push_notifications", true)
    val HISTORY_NORMAL = BoolPref("download_history_normal", true)
    val HISTORY_INCOGNITO = BoolPref("download_history_incognito", true)
    val QUICK_DOWNLOAD = BoolPref("download_quick_download", false)
    val QUICK_DOWNLOAD_IMAGES = BoolPref("download_quick_download_images", false)
    val DETECT_MEGA_LINKS = BoolPref("download_detect_mega_links", true)
    val LIBRARY_GRID = BoolPref("download_library_grid", true)
    val DOWNLOAD_LOG = BoolPref("download_log_enabled", false)
    val KEEP_SCREEN_ON = BoolPref("download_keep_screen_on", false)
    val DOWNLOAD_MANAGER = StringPref("download_manager_app", DownloadManagerAppIds.CLINT)
    val CATEGORIZE_DOWNLOADS = BoolPref("download_categorize_downloads", false)
    val DOWNLOAD_DIALOG_UI = StringPref("download_dialog_ui", DIALOG_UI_STANDARD)
    val DUPLICATE_HANDLING = StringPref("download_duplicate_handling", DUPLICATE_ASK)
    val TORRENT_OPEN_IN_CLINT = BoolPref("torrent_open_in_clint", true)
    val TORRENT_CONCURRENT = IntPref("torrent_concurrent_limit", 3)
    val TORRENT_UNMETERED_ONLY = BoolPref("torrent_unmetered_only", true)
    val TORRENT_SEQUENTIAL = BoolPref("torrent_sequential", false)
    val TORRENT_EDGES_FIRST = BoolPref("torrent_edges_first", false)
    val TORRENT_VPN_ONLY = BoolPref("torrent_vpn_only", false)
    val TORRENT_PORT = IntPref("torrent_port", 0)
    val TORRENT_CONNECTION_LIMIT = IntPref("torrent_connection_limit", 200)
    val TORRENT_ENCRYPTION =
        EnumPref("torrent_encryption", TorrentEncryption.PREFERRED, TorrentEncryption.entries, TorrentEncryption::key)
    val TORRENT_PROXY_ENABLED = BoolPref("torrent_proxy_enabled", false)
    val TORRENT_PROXY_HOST = StringPref("torrent_proxy_host", "")
    val TORRENT_PROXY_PORT = IntPref("torrent_proxy_port", 1080)
    val TORRENT_PROXY_USERNAME = StringPref("torrent_proxy_username", "")
    val TORRENT_PROXY_PASSWORD = StringPref("torrent_proxy_password", "")
    val TORRENT_UPLOAD_LIMIT_AMOUNT = IntPref("torrent_upload_limit_amount", 0)
    val TORRENT_UPLOAD_LIMIT_UNIT = StringPref("torrent_upload_limit_unit", DEFAULT_SPEED_LIMIT_UNIT)
    val TORRENT_KEEP_SEEDING = BoolPref("torrent_keep_seeding", false)
    val TORRENT_SEED_ON_MOBILE_DATA = BoolPref("torrent_seed_on_mobile_data", false)
    val TORRENT_SEED_WHILE_CHARGING = BoolPref("torrent_seed_while_charging", false)
    val TORRENT_PAUSE_ON_LOW_BATTERY = BoolPref("torrent_pause_on_low_battery", false)
    val TORRENT_SEED_TIME_LIMIT_HOURS = IntPref("torrent_seed_time_limit_hours", 0)
    val TORRENT_SEEDING_PAUSED = BoolPref("torrent_seeding_paused", false)
    val TORRENT_SEED_LIMIT_PERCENT = IntPref("torrent_seed_limit_percent", 0)
    val TORRENT_SEED_SPEED_LIMIT_AMOUNT = IntPref("torrent_seed_speed_limit_amount", 0)
    val TORRENT_SEED_SPEED_LIMIT_UNIT = StringPref("torrent_seed_speed_limit_unit", DEFAULT_SPEED_LIMIT_UNIT)
    val TORRENT_LOCAL_DISCOVERY = BoolPref("torrent_local_discovery", false)
    val TORRENT_ADD_TRACKERS = BoolPref("torrent_add_trackers", true)
    val TORRENT_TRACKERS = StringPref("torrent_trackers", "")
    val TORRENT_LOAD_LIST = BoolPref("torrent_load_list", true)
    val TORRENT_LIST_URL =
        StringPref("torrent_list_url", "https://raw.githubusercontent.com/ngosang/trackerslist/refs/heads/master/trackers_all.txt")
    val TORRENT_LOADED_TRACKERS = StringPref("torrent_loaded_trackers", "")
    val TORRENT_LIST_UPDATED_AT = LongPref("torrent_list_updated_at", 0L)
    val TORRENT_FEED_INTERVAL_MINUTES = IntPref("torrent_feed_interval_minutes", 60)
    val TORRENT_WATCH_ENABLED = BoolPref("torrent_watch_enabled", false)
    val TORRENT_WATCH_FOLDER = StringPref("torrent_watch_folder", "")
    val TORRENT_BANNED_PEERS = StringPref("torrent_banned_peers", "")
    val TORRENT_BLOCKLIST_ENABLED = BoolPref("torrent_blocklist_enabled", false)
    val TORRENT_BLOCKLIST_URL = StringPref("torrent_blocklist_url", "")
    val TORRENT_BLOCKLIST_FILE = StringPref("torrent_blocklist_file", "")
    val TORRENT_BLOCKLIST_COUNT = IntPref("torrent_blocklist_count", 0)
    val TORRENT_BLOCKLIST_UPDATED_AT = LongPref("torrent_blocklist_updated_at", 0L)
    val TORRENT_NOTICE_SHOWN = BoolPref("torrent_notice_shown", false)
}
