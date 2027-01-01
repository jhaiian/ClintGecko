package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Network
import com.jhaiian.clint.downloads.DownloadDns
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy

internal data class TorrentRoute(val proxy: TorrentProxy?, val network: Network?) {

    private class VpnDns(private val network: Network) : Dns {
        override fun lookup(hostname: String): List<InetAddress> = network.getAllByName(hostname).toList()
    }

    fun client(base: OkHttpClient, context: Context): OkHttpClient = when {
        proxy != null -> {
            val socks = TorrentSocks(proxy, network)
            base.newBuilder().proxy(Proxy.NO_PROXY).socketFactory(socks.socketFactory).dns(socks.dns).build()
        }
        network != null -> base.newBuilder()
            .socketFactory(network.socketFactory)
            .dns(if (DownloadDns.isSecure(context)) DownloadDns else VpnDns(network))
            .build()
        else -> base
    }

    companion object {
        fun current(context: Context): TorrentRoute {
            val network = if (TorrentNetwork.isVpnOnly(context)) {
                TorrentNetwork.vpn(context)?.network ?: throw IOException("No VPN connection")
            } else {
                null
            }
            return TorrentRoute(TorrentProxy.active(context), network)
        }
    }
}
