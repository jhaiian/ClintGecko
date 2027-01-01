package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadNetworkMonitor
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.swig.settings_pack

internal data class TorrentEngineSettings(
    val networkEpoch: Long,
    val listenInterfaces: String,
    val outgoingInterfaces: String,
    val localDiscovery: Boolean,
    val connectionLimit: Int,
    val encryption: TorrentEncryption,
    val proxy: TorrentProxy?,
    val downloadLimit: Int,
    val uploadLimit: Int
) {
    fun toPack(): SettingsPack = SettingsPack()
        .setBoolean(settings_pack.bool_types.enable_dht.swigValue(), true)
        .setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), localDiscovery)
        .setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), localDiscovery)
        .setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), localDiscovery)
        .setBoolean(settings_pack.bool_types.enable_ip_notifier.swigValue(), false)
        .setBoolean(settings_pack.bool_types.announce_to_all_tiers.swigValue(), true)
        .setBoolean(settings_pack.bool_types.validate_https_trackers.swigValue(), false)
        .setBoolean(settings_pack.bool_types.apply_ip_filter_to_trackers.swigValue(), false)
        .setInteger(settings_pack.int_types.max_metadata_size.swigValue(), MAX_METADATA_BYTES)
        .setString(settings_pack.string_types.listen_interfaces.swigValue(), listenInterfaces)
        .setString(settings_pack.string_types.outgoing_interfaces.swigValue(), outgoingInterfaces)
        .setString(settings_pack.string_types.webtorrent_stun_server.swigValue(), "")
        .setInteger(settings_pack.int_types.out_enc_policy.swigValue(), encryption.policy.swigValue())
        .setInteger(settings_pack.int_types.in_enc_policy.swigValue(), encryption.policy.swigValue())
        .setInteger(settings_pack.int_types.allowed_enc_level.swigValue(), encryption.level.swigValue())
        .setInteger(settings_pack.int_types.proxy_type.swigValue(), proxyType().swigValue())
        .setString(settings_pack.string_types.proxy_hostname.swigValue(), proxy?.host.orEmpty())
        .setInteger(settings_pack.int_types.proxy_port.swigValue(), proxy?.port ?: 0)
        .setString(settings_pack.string_types.proxy_username.swigValue(), proxy?.username.orEmpty())
        .setString(settings_pack.string_types.proxy_password.swigValue(), proxy?.password.orEmpty())
        .setBoolean(settings_pack.bool_types.proxy_hostnames.swigValue(), true)
        .setBoolean(settings_pack.bool_types.proxy_peer_connections.swigValue(), true)
        .setBoolean(settings_pack.bool_types.proxy_tracker_connections.swigValue(), false)
        .anonymousMode(proxy != null)
        .connectionsLimit(connectionLimit)
        .downloadRateLimit(downloadLimit)
        .uploadRateLimit(uploadLimit)

    private fun proxyType(): settings_pack.proxy_type_t = when {
        proxy == null -> settings_pack.proxy_type_t.none
        proxy.username.isEmpty() -> settings_pack.proxy_type_t.socks5
        else -> settings_pack.proxy_type_t.socks5_pw
    }

    companion object {
        private const val MAX_METADATA_BYTES = 10 * 1024 * 1024
        private const val LOOPBACK = "127.0.0.1"

        fun read(context: Context, randomPort: Int): TorrentEngineSettings {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val port = prefs[DownloadSettingsKeys.TORRENT_PORT].takeIf { it > 0 } ?: randomPort
            val proxy = TorrentProxy.active(context)
            val vpnOnly = TorrentNetwork.isVpnOnly(context)
            val vpn = if (vpnOnly) TorrentNetwork.vpn(context) else null
            return TorrentEngineSettings(
                networkEpoch = DownloadNetworkMonitor.networkEpoch,
                listenInterfaces = if (vpnOnly) vpnInterfaces(vpn?.addresses.orEmpty(), port) else "0.0.0.0:$port,[::]:$port",
                outgoingInterfaces = if (vpnOnly) vpn?.interfaceName ?: LOOPBACK else "",
                localDiscovery = proxy == null && TorrentNetwork.usesLocalDiscovery(context),
                connectionLimit = prefs[DownloadSettingsKeys.TORRENT_CONNECTION_LIMIT],
                encryption = prefs[DownloadSettingsKeys.TORRENT_ENCRYPTION],
                proxy = proxy,
                downloadLimit = downloadShare(),
                uploadLimit = resolveSpeedLimitBytesPerSec(
                    context,
                    prefs[DownloadSettingsKeys.TORRENT_UPLOAD_LIMIT_AMOUNT],
                    prefs[DownloadSettingsKeys.TORRENT_UPLOAD_LIMIT_UNIT]
                ).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            )
        }

        private fun vpnInterfaces(addresses: List<String>, port: Int): String =
            (addresses.map { if (':' in it) "[$it]:$port" else "$it:$port" } + "$LOOPBACK:${port}l").joinToString(",")

        private fun downloadShare(): Int {
            val total = ClintDownloadManager.globalSpeedLimiter.currentLimit()
            if (total <= 0L) return 0
            val active = ClintDownloadManager.downloadsFlow.value.filter { it.status in DownloadStatus.ON_NETWORK }
            val torrents = active.count { it.isTorrent }
            val share = if (torrents == 0) total else total * torrents / active.size
            return share.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        }
    }
}
