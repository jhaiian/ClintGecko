package com.jhaiian.clint.settings.downloads

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.webview.LocalNetworkAccess
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.torrent.TorrentBans
import com.jhaiian.clint.downloads.torrent.TorrentBlocklist
import com.jhaiian.clint.downloads.torrent.TorrentFolderWatcher
import com.jhaiian.clint.downloads.torrent.TorrentIntents
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentProxy
import com.jhaiian.clint.downloads.torrent.TorrentTrackerList
import com.jhaiian.clint.downloads.torrent.TorrentTrackers
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedMonitor
import com.jhaiian.clint.settings.common.stored
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import com.jhaiian.clint.util.set
import kotlinx.coroutines.launch

enum class TorrentSettingsDialog { PORT, CONNECTION_LIMIT, ENCRYPTION, PROXY, BANNED_PEERS, BLOCKLIST_LINK, TRACKERS, LIST_URL, FEED_INTERVAL, WATCH_NOTICE, SEED_LIMIT, SEED_TIME_LIMIT, SEED_SPEED_LIMIT, UPLOAD_LIMIT }

class TorrentSettingsUiState(private val activity: ClintActivity) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(activity)

    var openInClint by prefs.stored(DownloadSettingsKeys.TORRENT_OPEN_IN_CLINT) { TorrentIntents.syncAlias(activity) }
    var unmeteredOnly by prefs.stored(DownloadSettingsKeys.TORRENT_UNMETERED_ONLY)
    var sequential by prefs.stored(DownloadSettingsKeys.TORRENT_SEQUENTIAL)
    var edgesFirst by prefs.stored(DownloadSettingsKeys.TORRENT_EDGES_FIRST)
    var vpnOnly by prefs.stored(DownloadSettingsKeys.TORRENT_VPN_ONLY) { TorrentNetwork.reconcile(activity.applicationContext) }
    var port by prefs.stored(DownloadSettingsKeys.TORRENT_PORT)
    var connectionLimit by prefs.stored(DownloadSettingsKeys.TORRENT_CONNECTION_LIMIT)
    var encryption by prefs.stored(DownloadSettingsKeys.TORRENT_ENCRYPTION)
    var usesBlocklist by prefs.stored(DownloadSettingsKeys.TORRENT_BLOCKLIST_ENABLED) { TorrentBlocklist.refresh(activity) }
    var addTrackers by prefs.stored(DownloadSettingsKeys.TORRENT_ADD_TRACKERS)
    var loadTrackerList by prefs.stored(DownloadSettingsKeys.TORRENT_LOAD_LIST)
    var feedInterval by prefs.stored(DownloadSettingsKeys.TORRENT_FEED_INTERVAL_MINUTES) { TorrentFeedMonitor.schedule(activity, intervalChanged = true) }
    var concurrentTorrents by prefs.stored(DownloadSettingsKeys.TORRENT_CONCURRENT) { ClintDownloadManager.applyConcurrentLimit(activity) }
    var keepSeeding by prefs.stored(DownloadSettingsKeys.TORRENT_KEEP_SEEDING)
    var seedOnMobileData by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_ON_MOBILE_DATA)
    var seedWhileCharging by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_WHILE_CHARGING)
    var pauseOnLowBattery by prefs.stored(DownloadSettingsKeys.TORRENT_PAUSE_ON_LOW_BATTERY)
    var seedTimeLimitHours by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_TIME_LIMIT_HOURS)
    var seedLimitPercent by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_LIMIT_PERCENT)
    var seedSpeedLimitAmount by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_SPEED_LIMIT_AMOUNT)
    var seedSpeedLimitUnit by prefs.stored(DownloadSettingsKeys.TORRENT_SEED_SPEED_LIMIT_UNIT)
    var uploadLimitAmount by prefs.stored(DownloadSettingsKeys.TORRENT_UPLOAD_LIMIT_AMOUNT)
    var uploadLimitUnit by prefs.stored(DownloadSettingsKeys.TORRENT_UPLOAD_LIMIT_UNIT)
    var localDiscovery by mutableStateOf(TorrentNetwork.usesLocalDiscovery(activity))
        private set

    var usesProxy by prefs.stored(DownloadSettingsKeys.TORRENT_PROXY_ENABLED)
        private set

    internal var proxy by mutableStateOf(TorrentProxy.saved(activity))
        private set

    var watchesFolder by mutableStateOf(prefs[DownloadSettingsKeys.TORRENT_WATCH_ENABLED])
        private set

    var watchedFolder by mutableStateOf(TorrentFolderWatcher.folder(activity))
        private set

    var bannedPeers by mutableStateOf(TorrentBans.list(activity))
        private set

    var trackers by mutableStateOf(TorrentTrackers.list(activity))
        private set

    var trackerListUrl by mutableStateOf(prefs[DownloadSettingsKeys.TORRENT_LIST_URL])
        private set

    val usesTrackerList: Boolean get() = addTrackers && loadTrackerList
    val trackerListUpdatedAt: Long get() = prefs[DownloadSettingsKeys.TORRENT_LIST_UPDATED_AT]
    val loadedTrackerCount: Int get() = TorrentTrackers.parse(prefs[DownloadSettingsKeys.TORRENT_LOADED_TRACKERS]).size

    var openDialog by mutableStateOf<TorrentSettingsDialog?>(null)
    var permissionDialog by mutableStateOf<ConfirmDialogConfig?>(null)

    fun refreshSystemAccess() {
        localDiscovery = TorrentNetwork.usesLocalDiscovery(activity)
    }

    fun saveBannedPeers(entries: List<String>) {
        val app = activity.applicationContext
        bannedPeers = entries
        ClintDownloadManager.applicationScope.launch { TorrentBans.save(app, entries) }
    }

    fun saveBlocklistLink(url: String) = TorrentBlocklist.useUrl(activity, url)

    fun useBlocklistFile(file: Uri) = TorrentBlocklist.useFile(activity, file)

    fun saveTrackers(entries: List<String>) {
        TorrentTrackers.save(activity, entries)
        trackers = TorrentTrackers.list(activity)
    }

    fun refreshFeedInterval() {
        feedInterval = prefs[DownloadSettingsKeys.TORRENT_FEED_INTERVAL_MINUTES]
    }

    fun refreshTrackerList() = TorrentTrackerList.refresh(activity)

    fun saveTrackerListUrl(url: String) {
        TorrentTrackerList.useUrl(activity, url)
        trackerListUrl = prefs[DownloadSettingsKeys.TORRENT_LIST_URL]
    }

    fun toggleFolderWatch(onPickFolder: () -> Unit) {
        val folder = watchedFolder
        when {
            watchesFolder -> {
                watchesFolder = false
                TorrentFolderWatcher.stop(activity)
            }
            folder == null || !prefs[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN] -> chooseWatchedFolder(onPickFolder)
            else -> watch(folder)
        }
    }

    fun chooseWatchedFolder(onPickFolder: () -> Unit) {
        if (prefs[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN]) onPickFolder() else openDialog = TorrentSettingsDialog.WATCH_NOTICE
    }

    fun acceptWatchNotice(vpnOnly: Boolean) {
        TorrentNetwork.acceptNotice(activity, vpnOnly)
        this.vpnOnly = vpnOnly
    }

    fun useWatchedFolder(folder: Uri) {
        ignoreErrors { activity.contentResolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        watch(folder)
    }

    private fun watch(folder: Uri) {
        watchedFolder = folder
        watchesFolder = true
        TorrentFolderWatcher.watch(activity, folder)
        if (DownloadFileHelper.needsLegacyStoragePermission(activity)) activity.requestLegacyStoragePermission {}
    }

    fun toggleProxy() {
        val server = proxy
        when {
            server == null -> openDialog = TorrentSettingsDialog.PROXY
            usesProxy -> usesProxy = false
            else -> useProxy(server)
        }
    }

    internal fun saveProxy(server: TorrentProxy) {
        TorrentProxy.save(activity, server)
        proxy = server
        useProxy(server)
    }

    private fun useProxy(server: TorrentProxy) {
        usesProxy = true
        LocalNetworkAccess.askForProxy(activity, server.host) { permissionDialog = it }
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
