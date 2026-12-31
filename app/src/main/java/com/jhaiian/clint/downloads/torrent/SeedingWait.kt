package com.jhaiian.clint.downloads.torrent

import androidx.annotation.StringRes
import com.jhaiian.clint.R

internal enum class SeedingWait(@StringRes val reason: Int?, val canResume: Boolean = false) {
    NONE(null),
    PAUSED(R.string.torrent_seeding_paused, canResume = true),
    SYSTEM(R.string.torrent_seeding_suspended, canResume = true),
    NETWORK(R.string.download_paused_waiting_network),
    UNMETERED(R.string.download_paused_waiting_unmetered),
    VPN(R.string.torrent_status_waiting_vpn),
    SCHEDULE(R.string.download_paused_waiting_schedule),
    CHARGER(R.string.torrent_seeding_waiting_charger),
    BATTERY(R.string.torrent_seeding_waiting_battery)
}
