package com.jhaiian.clint.browser.webview

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.RouteInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.downloads.DownloadDns
import com.jhaiian.clint.ui.ConfirmDialogHostActivity
import com.jhaiian.clint.ui.findActivity
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress

internal object LocalNetworkAccess {

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.CINNAMON_BUN)
    fun isBlocked(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED

    fun askForPage(context: Context, uri: Uri, reload: () -> Unit) {
        val activity = context.findActivity() as? ClintActivity ?: return
        val host = uri.host ?: return
        if (!isBlocked(activity)) return
        activity.lifecycleScope.launch {
            if (withContext(Dispatchers.IO) { isLocalHost(activity, host) }) {
                showForPage(activity, host, reload)
            }
        }
    }

    fun askForTorrents(activity: ClintActivity, showDialog: (ConfirmDialogConfig) -> Unit, onGranted: () -> Unit) {
        if (!isBlocked(activity)) {
            onGranted()
            return
        }
        ask(activity, activity.getString(R.string.torrent_local_network_message), R.string.torrent_local_network_denied_message, showDialog, onGranted)
    }

    fun askForProxy(activity: ClintActivity, host: String, showDialog: (ConfirmDialogConfig) -> Unit) = askForHost(
        activity, host, R.string.torrent_proxy_local_network_message, R.string.torrent_proxy_local_network_denied_message, showDialog, onGranted = {}
    )

    fun askForFeed(activity: ClintActivity, host: String, showDialog: (ConfirmDialogConfig) -> Unit, onGranted: () -> Unit) = askForHost(
        activity, host, R.string.torrent_feed_local_network_message, R.string.torrent_feed_local_network_denied_message, showDialog, onGranted
    )

    private fun askForHost(
        activity: ClintActivity,
        host: String,
        @StringRes message: Int,
        @StringRes deniedMessage: Int,
        showDialog: (ConfirmDialogConfig) -> Unit,
        onGranted: () -> Unit
    ) {
        if (!isBlocked(activity)) {
            onGranted()
            return
        }
        activity.lifecycleScope.launch {
            if (withContext(Dispatchers.IO) { isLocalHost(activity, host) }) {
                ask(activity, activity.getString(message, host), deniedMessage, showDialog, onGranted)
            } else {
                onGranted()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    private fun showForPage(activity: ClintActivity, host: String, onGranted: () -> Unit) {
        val dialogHost = activity as? ConfirmDialogHostActivity
        if (dialogHost == null) {
            activity.requestSystemPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) { granted -> if (granted) onGranted() }
            return
        }
        if (dialogHost.confirmDialogConfig != null) return
        val message = activity.getString(R.string.local_network_permission_message, host)
        ask(activity, message, R.string.local_network_permission_denied_message, { dialogHost.confirmDialogConfig = it }, onGranted)
    }

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    private fun ask(
        activity: ClintActivity,
        message: String,
        @StringRes deniedMessage: Int,
        showDialog: (ConfirmDialogConfig) -> Unit,
        onGranted: () -> Unit
    ) = showDialog(
        ConfirmDialogConfig(
            title = activity.getString(R.string.local_network_permission_title),
            message = message,
            positiveLabel = activity.getString(R.string.action_allow),
            onPositive = {
                activity.requestSystemPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) { granted ->
                    if (granted) onGranted() else showDialog(deniedDialog(activity, deniedMessage))
                }
            },
            negativeLabel = activity.getString(R.string.action_not_now)
        )
    )

    private fun deniedDialog(activity: ClintActivity, @StringRes message: Int) = ConfirmDialogConfig(
        title = activity.getString(R.string.local_network_permission_title),
        message = activity.getString(message),
        positiveLabel = activity.getString(R.string.action_open_settings),
        onPositive = {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}")))
        },
        negativeLabel = activity.getString(R.string.action_not_now)
    )

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    private fun isLocalHost(context: Context, host: String): Boolean {
        if (host.endsWith(".local", ignoreCase = true)) return true
        val addresses = runCatching { DownloadDns.lookup(host) }.getOrDefault(emptyList()).filter(::isPrivate)
        return addresses.isNotEmpty() && addresses.none { isInsideVpn(context, it) }
    }

    private fun isPrivate(address: InetAddress): Boolean {
        val bytes = address.address
        val first = bytes[0].toInt() and 0xFF
        return when {
            address.isSiteLocalAddress || address.isLinkLocalAddress -> true
            address is Inet4Address -> first == 100 && (bytes[1].toInt() and 0xC0) == 64
            else -> (first and 0xFE) == 0xFC
        }
    }

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    private fun isInsideVpn(context: Context, address: InetAddress): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val network = connectivity.activeNetwork
        if (connectivity.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) != true) return false
        val route = connectivity.getLinkProperties(network)?.routes.orEmpty()
            .filter { it.matches(address) }
            .maxByOrNull { it.destination.prefixLength }
        return route?.type == RouteInfo.RTN_UNICAST
    }
}
