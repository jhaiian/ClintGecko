package com.jhaiian.clint.downloads

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal object DownloadWifiLock {

    @Volatile
    private var started = false

    fun register(context: Context) {
        if (started || Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        started = true
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java) ?: return
        val lock = runCatching {
            @Suppress("DEPRECATION")
            wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Clint:downloads").apply { setReferenceCounted(false) }
        }.getOrNull() ?: return
        ClintDownloadManager.applicationScope.launch {
            ClintDownloadManager.downloadsFlow
                .map { list -> list.any { it.isSeeding || it.status in DownloadStatus.ON_NETWORK && it.status != DownloadStatus.RETRYING } }
                .distinctUntilChanged()
                .collect { transferring ->
                    ignoreErrors {
                        if (transferring && !lock.isHeld) lock.acquire()
                        if (!transferring && lock.isHeld) lock.release()
                    }
                }
        }
    }
}
