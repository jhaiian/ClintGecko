package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.BatteryManager
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get

internal object TorrentBattery {

    private const val LOW_PERCENT = 20

    fun waitFor(context: Context, prefs: SharedPreferences): SeedingWait {
        val needsCharger = prefs[DownloadSettingsKeys.TORRENT_SEED_WHILE_CHARGING]
        if (!needsCharger && !prefs[DownloadSettingsKeys.TORRENT_PAUSE_ON_LOW_BATTERY]) return SeedingWait.NONE
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return SeedingWait.NONE
        return when {
            battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0 -> SeedingWait.NONE
            needsCharger -> SeedingWait.CHARGER
            isLow(battery) -> SeedingWait.BATTERY
            else -> SeedingWait.NONE
        }
    }

    private fun isLow(battery: Intent): Boolean {
        val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return level >= 0 && scale > 0 && level * 100 < LOW_PERCENT * scale
    }
}
