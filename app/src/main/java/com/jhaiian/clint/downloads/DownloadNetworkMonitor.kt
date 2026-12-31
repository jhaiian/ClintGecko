package com.jhaiian.clint.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentRecheck
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

internal object DownloadNetworkMonitor {

    private var monitoringStarted = false
    private val defaultNetworkChanges = AtomicLong()
    @Volatile private var defaultNetwork: Network? = null

    val networkEpoch: Long get() = defaultNetworkChanges.get()

    private sealed class NetworkEvent {
        object Available : NetworkEvent()
        data class CapabilitiesChanged(val unmetered: Boolean, val usable: Boolean) : NetworkEvent()
        object Lost : NetworkEvent()
    }

    private fun networkEvents(context: Context): Flow<NetworkEvent> = callbackFlow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                noteDefaultNetwork(network)
                trySend(NetworkEvent.Available)
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(
                    NetworkEvent.CapabilitiesChanged(
                        unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                        usable = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    )
                )
            }

            override fun onLost(network: Network) {
                trySend(NetworkEvent.Lost)
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }

    private fun noteDefaultNetwork(network: Network) {
        val previous = defaultNetwork
        defaultNetwork = network
        if (previous != null && previous != network) defaultNetworkChanges.incrementAndGet()
    }

    fun register(context: Context) {
        if (monitoringStarted) return
        monitoringStarted = true
        val appContext = context.applicationContext
        ClintDownloadManager.applicationScope.launch {
            networkEvents(appContext).collect { event ->
                when (event) {
                    is NetworkEvent.Available -> handleAvailable(appContext)
                    is NetworkEvent.CapabilitiesChanged -> {
                        if (event.usable && DownloadLifecycle.hasWaiting(DownloadWait.NETWORK)) handleAvailable(appContext)
                        handleCapabilitiesChanged(appContext, event.unmetered)
                    }
                    is NetworkEvent.Lost -> pauseActiveForMetered(appContext)
                }
                TorrentNetwork.reconcile(appContext)
            }
        }
    }

    private fun handleAvailable(context: Context) {
        DownloadLifecycle.resumeWaiting(context, DownloadWait.NETWORK)
        ClintDownloadManager.tryDequeueNext(context)
    }

    private fun handleCapabilitiesChanged(context: Context, unmetered: Boolean) {
        if (unmetered) {
            DownloadLifecycle.resumeWaiting(context, DownloadWait.UNMETERED)
            ClintDownloadManager.tryDequeueNext(context)
        } else {
            pauseActiveForMetered(context)
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isNetworkUnmetered(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    fun waitFor(context: Context, item: DownloadItem): DownloadWait = when {
        TorrentRecheck.isPending(item.id) -> DownloadWait.NONE
        item.torrent?.downloaded == true && item.status != DownloadStatus.COMPLETE -> DownloadWait.NONE
        item.unmeteredOnly && !isNetworkUnmetered(context) -> DownloadWait.UNMETERED
        item.isTorrent && TorrentNetwork.lacksVpn(context) -> DownloadWait.VPN
        else -> DownloadWait.NONE
    }

    fun pauseActiveForMetered(context: Context) {
        ClintDownloadManager.downloadsFlow.value
            .filter(DownloadLifecycle::pausesOnMetered)
            .forEach { DownloadLifecycle.pause(context, it.id, DownloadWait.UNMETERED) }
    }
}
