package com.jhaiian.clint.settings.downloads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.webview.LocalNetworkAccess
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.torrent.TorrentIntents
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentTrackers
import com.jhaiian.clint.settings.common.stored
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.util.set

enum class TorrentSettingsDialog { TRACKERS, SEED_LIMIT, UPLOAD_LIMIT }

class TorrentSettingsUiState(private val activity: ClintActivity) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(activity)

    var openInClint by prefs.stored(DownloadSettingsKeys.TORRENT_OPEN_IN_CLINT) { TorrentIntents.syncAlias(activity) }
    var unmeteredOnly by prefs.stored(DownloadSettingsKeys.TORRENT_UNMETERED_ONLY)
    var sequential by prefs.stored(DownloadSettingsKeys.TORRENT_SEQUENTIAL)
    var edgesFirst by prefs.stored(DownloadSettingsKeys.TORRENT_EDGES_FIRST)
    var vpnOnly by prefs.stored(DownloadSettingsKeys.TORRENT_VPN_ONLY) { TorrentNetwork.reconcile(activity.applicationContext) }
    var addTrackers by prefs.stored(DownloadSettingsKeys.TORRENT_ADD_TRACKERS)
    var concurrentTorrents by prefs.stored(DownloadSettingsKeys.TORRENT_CONCURRENT) { ClintDownloadManager.applyConcurrentLimit(activity) }
    var keepSeeding by prefs.stored(DownloadSettingsKeys.TORRENT_KEEP_SEEDING)
    var seedLimitPercent by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_LIMIT_PERCENT)
    var uploadLimitAmount by prefs.stored(DownloadSettingsKeys.TORRENT_UPLOAD_LIMIT_AMOUNT)
    var uploadLimitUnit by prefs.stored(DownloadSettingsKeys.TORRENT_UPLOAD_LIMIT_UNIT)
    var localDiscovery by mutableStateOf(TorrentNetwork.usesLocalDiscovery(activity))
        private set

    var trackers by mutableStateOf(TorrentTrackers.list(activity))
        private set

    var openDialog by mutableStateOf<TorrentSettingsDialog?>(null)
    var permissionDialog by mutableStateOf<ConfirmDialogConfig?>(null)

    fun refreshSystemAccess() {
        localDiscovery = TorrentNetwork.usesLocalDiscovery(activity)
    }

    fun saveTrackers(entries: List<String>) {
        TorrentTrackers.save(activity, entries)
        trackers = TorrentTrackers.list(activity)
    }

    fun toggleLocalDiscovery() {
        if (localDiscovery) saveLocalDiscovery(false)
        else LocalNetworkAccess.askForTorrents(activity, showDialog = { permissionDialog = it }) { saveLocalDiscovery(true) }
    }

    private fun saveLocalDiscovery(enabled: Boolean) {
        prefs[DownloadSettingsKeys.TORRENT_LOCAL_DISCOVERY] = enabled
        localDiscovery = enabled
    }
}
