package com.jhaiian.clint.settings.downloads

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object TorrentSettings {
    val OPEN_IN_CLINT = SettingSpec(R.string.torrent_open_in_clint_title, Icons.Filled.Link, R.string.torrent_open_in_clint_summary)
    val UNMETERED_ONLY = SettingSpec(R.string.download_unmetered_only_title, Icons.Filled.Wifi, R.string.torrent_unmetered_only_summary)
    val VPN_ONLY = SettingSpec(R.string.torrent_vpn_only_title, Icons.Filled.VpnKey, R.string.torrent_vpn_only_summary)
    val LOCAL_DISCOVERY = SettingSpec(R.string.torrent_local_discovery_title, Icons.Filled.Router, R.string.torrent_local_discovery_summary)
    val CONCURRENT = SettingSpec(R.string.torrent_concurrent_title, Icons.Filled.HourglassBottom, R.string.torrent_concurrent_summary)
    val KEEP_SEEDING = SettingSpec(R.string.torrent_keep_seeding_title, Icons.Filled.Upload, R.string.torrent_keep_seeding_summary)
    val SEED_LIMIT = SettingSpec(R.string.torrent_seed_limit_title, Icons.Filled.Flag)
    val UPLOAD_LIMIT = SettingSpec(R.string.torrent_upload_limit_title, Icons.Filled.Speed)

    val GENERAL = SettingsGroupSpec(R.string.download_section_general, OPEN_IN_CLINT)
    val NETWORK = SettingsGroupSpec(R.string.download_section_network, UNMETERED_ONLY, VPN_ONLY, LOCAL_DISCOVERY)
    val CONCURRENT_SECTION = SettingsGroupSpec(R.string.download_section_concurrent, CONCURRENT)
    val UPLOADING = SettingsGroupSpec(R.string.torrent_section_uploading, KEEP_SEEDING, SEED_LIMIT, UPLOAD_LIMIT)

    val groups = listOf(GENERAL, NETWORK, CONCURRENT_SECTION, UPLOADING)
}
