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
        .setInteger(settings_pack.int_types.max_metadata_size.swigValue(), MAX_METADATA_BYTES)
        .setString(settings_pack.string_types.listen_interfaces.swigValue(), listenInterfaces)
        .setString(settings_pack.string_types.outgoing_interfaces.swigValue(), outgoingInterfaces)
        .setString(settings_pack.string_types.webtorrent_stun_server.swigValue(), "")
        .downloadRateLimit(downloadLimit)
        .uploadRateLimit(uploadLimit)

    companion object {
        private const val MAX_METADATA_BYTES = 10 * 1024 * 1024
        private const val LOOPBACK = "127.0.0.1"

        fun read(context: Context, port: Int): TorrentEngineSettings {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val vpnOnly = TorrentNetwork.isVpnOnly(context)
            val vpn = if (vpnOnly) TorrentNetwork.vpn(context) else null
            return TorrentEngineSettings(
                networkEpoch = DownloadNetworkMonitor.networkEpoch,
                listenInterfaces = if (vpnOnly) vpnInterfaces(vpn?.addresses.orEmpty(), port) else "0.0.0.0:$port,[::]:$port",
                outgoingInterfaces = if (vpnOnly) vpn?.interfaceName ?: LOOPBACK else "",
                localDiscovery = TorrentNetwork.usesLocalDiscovery(context),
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
