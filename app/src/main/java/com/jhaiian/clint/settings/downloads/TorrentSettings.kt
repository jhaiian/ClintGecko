package com.jhaiian.clint.settings.downloads

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object TorrentSettings {
    val OPEN_IN_CLINT = SettingSpec(R.string.torrent_open_in_clint_title, Icons.Filled.Link, R.string.torrent_open_in_clint_summary)
    val SEQUENTIAL = SettingSpec(R.string.torrent_sequential_title, Icons.Filled.FormatListNumbered, R.string.torrent_sequential_summary)
    val EDGES_FIRST = SettingSpec(R.string.torrent_edges_first_title, Icons.Filled.OndemandVideo, R.string.torrent_edges_first_summary)
    val UNMETERED_ONLY = SettingSpec(R.string.download_unmetered_only_title, Icons.Filled.Wifi, R.string.torrent_unmetered_only_summary)
    val VPN_ONLY = SettingSpec(R.string.torrent_vpn_only_title, Icons.Filled.VpnKey, R.string.torrent_vpn_only_summary)
    val LOCAL_DISCOVERY = SettingSpec(R.string.torrent_local_discovery_title, Icons.Filled.Router, R.string.torrent_local_discovery_summary)
    val PORT = SettingSpec(R.string.torrent_port_title, Icons.Filled.Numbers)
    val CONNECTION_LIMIT = SettingSpec(R.string.torrent_connection_limit_title, Icons.Filled.DeviceHub)
    val ENCRYPTION = SettingSpec(R.string.torrent_encryption_title, Icons.Filled.Lock, R.string.torrent_encryption_summary)
    val USE_PROXY = SettingSpec(R.string.torrent_use_proxy_title, Icons.Filled.Shield, R.string.torrent_use_proxy_summary)
    val PROXY_SERVER = SettingSpec(R.string.torrent_proxy_server_title, Icons.Filled.Storage)
    val BANNED_PEERS = SettingSpec(R.string.torrent_banned_title, Icons.Filled.Block, R.string.torrent_banned_summary)
    val USE_BLOCKLIST = SettingSpec(R.string.torrent_blocklist_title, Icons.Filled.Security, R.string.torrent_blocklist_summary)
    val BLOCKLIST_LINK = SettingSpec(R.string.torrent_blocklist_link_title, Icons.Filled.Link, R.string.torrent_blocklist_link_summary)
    val BLOCKLIST_FILE = SettingSpec(R.string.torrent_blocklist_file_title, Icons.Filled.Description, R.string.torrent_blocklist_file_summary)
    val ADD_TRACKERS = SettingSpec(R.string.torrent_add_trackers_title, Icons.Filled.Dns, R.string.torrent_add_trackers_summary)
    val TRACKER_LIST = SettingSpec(R.string.torrent_tracker_list_title, Icons.AutoMirrored.Filled.FormatListBulleted)
    val LOAD_LIST = SettingSpec(R.string.torrent_load_list_title, Icons.Filled.CloudDownload, R.string.torrent_load_list_summary)
    val LIST_URL = SettingSpec(R.string.torrent_list_url_title, Icons.Filled.Public)
    val FEEDS = SettingSpec(R.string.torrent_feeds_title, Icons.Filled.RssFeed, R.string.torrent_feeds_summary)
    val FEED_INTERVAL = SettingSpec(R.string.torrent_feed_interval_title, Icons.Filled.Update, R.string.torrent_feed_interval_summary)
    val WATCH_FOLDER = SettingSpec(R.string.torrent_watch_title, Icons.Filled.FolderOpen, R.string.torrent_watch_summary)
    val WATCHED_FOLDER = SettingSpec(R.string.torrent_watch_folder_title, Icons.Filled.Folder)
    val CONCURRENT = SettingSpec(R.string.torrent_concurrent_title, Icons.Filled.HourglassBottom, R.string.torrent_concurrent_summary)
    val KEEP_SEEDING = SettingSpec(R.string.torrent_keep_seeding_title, Icons.Filled.Upload, R.string.torrent_keep_seeding_summary)
    val SEED_ON_MOBILE_DATA =
        SettingSpec(R.string.torrent_seed_on_mobile_data_title, Icons.Filled.SignalCellularAlt, R.string.torrent_seed_on_mobile_data_summary)
    val SEED_WHILE_CHARGING =
        SettingSpec(R.string.torrent_seed_while_charging_title, Icons.Filled.BatteryChargingFull, R.string.torrent_seed_while_charging_summary)
    val PAUSE_ON_LOW_BATTERY =
        SettingSpec(R.string.torrent_pause_on_low_battery_title, Icons.Filled.BatteryAlert, R.string.torrent_pause_on_low_battery_summary)
    val SEED_LIMIT = SettingSpec(R.string.torrent_seed_limit_title, Icons.Filled.Flag)
    val SEED_TIME_LIMIT = SettingSpec(R.string.torrent_seed_time_limit_title, Icons.Filled.Timer, R.string.torrent_seed_time_limit_summary)
    val SEED_SPEED_LIMIT = SettingSpec(R.string.torrent_seed_speed_limit_title, Icons.Filled.CloudUpload, R.string.torrent_seed_speed_limit_summary)
    val UPLOAD_LIMIT = SettingSpec(R.string.torrent_upload_limit_title, Icons.Filled.Speed)

    val GENERAL = SettingsGroupSpec(R.string.download_section_general, OPEN_IN_CLINT, SEQUENTIAL, EDGES_FIRST)
    val NETWORK = SettingsGroupSpec(R.string.download_section_network, UNMETERED_ONLY, VPN_ONLY, LOCAL_DISCOVERY, PORT, CONNECTION_LIMIT, ENCRYPTION)
    val PROXY = SettingsGroupSpec(R.string.torrent_section_proxy, USE_PROXY, PROXY_SERVER)
    val BLOCKING = SettingsGroupSpec(R.string.torrent_section_blocking, BANNED_PEERS, USE_BLOCKLIST, BLOCKLIST_LINK, BLOCKLIST_FILE)
    val TRACKERS = SettingsGroupSpec(R.string.torrent_section_trackers, ADD_TRACKERS, TRACKER_LIST, LOAD_LIST, LIST_URL)
    val FEEDS_SECTION = SettingsGroupSpec(R.string.torrent_section_feeds, FEEDS, FEED_INTERVAL)
    val WATCHING = SettingsGroupSpec(R.string.torrent_section_watch, WATCH_FOLDER, WATCHED_FOLDER)
    val CONCURRENT_SECTION = SettingsGroupSpec(R.string.download_section_concurrent, CONCURRENT)
    val UPLOADING = SettingsGroupSpec(
        R.string.torrent_section_uploading, KEEP_SEEDING, SEED_ON_MOBILE_DATA, SEED_WHILE_CHARGING, PAUSE_ON_LOW_BATTERY,
        SEED_LIMIT, SEED_TIME_LIMIT, SEED_SPEED_LIMIT, UPLOAD_LIMIT
    )

    val groups = listOf(GENERAL, FEEDS_SECTION, WATCHING, NETWORK, PROXY, BLOCKING, TRACKERS, CONCURRENT_SECTION, UPLOADING)
}
