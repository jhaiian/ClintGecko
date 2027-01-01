package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.webview.LocalNetworkAccess
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadLifecycle
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadWait
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

internal class TorrentVpn(val network: Network, val interfaceName: String?, val addresses: List<String>)

internal object TorrentNetwork {

    fun isVpnOnly(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_VPN_ONLY]

    fun acceptNotice(context: Context, vpnOnly: Boolean) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs[DownloadSettingsKeys.TORRENT_VPN_ONLY] = vpnOnly
        prefs[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN] = true
        reconcile(context)
    }

    fun usesLocalDiscovery(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_LOCAL_DISCOVERY] &&
            !LocalNetworkAccess.isBlocked(context)

    fun vpn(context: Context): TorrentVpn? {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val network = cm.activeNetwork ?: return null
        val isVpn = cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        if (!isVpn) return null
        val link = cm.getLinkProperties(network)
        val addresses = link?.linkAddresses.orEmpty()
            .map { it.address }
            .filterNot { it.isLinkLocalAddress || it.isLoopbackAddress }
            .mapNotNull { it.hostAddress?.substringBefore('%') }
        return TorrentVpn(network, link?.interfaceName, addresses)
    }

    fun lacksVpn(context: Context): Boolean = isVpnOnly(context) && vpn(context) == null

    fun reconcile(context: Context) {
        if (!lacksVpn(context)) {
            DownloadLifecycle.resumeWaiting(context, DownloadWait.VPN)
            return
        }
        ClintDownloadManager.downloadsFlow.value
            .filter { it.isTorrent && it.status in DownloadStatus.TRANSFER_PHASE && !TorrentRecheck.worksOffline(it) }
            .forEach { DownloadLifecycle.pause(context, it.id, DownloadWait.VPN) }
    }
}
