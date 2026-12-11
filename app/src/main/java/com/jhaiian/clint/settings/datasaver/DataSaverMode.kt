package com.jhaiian.clint.settings.datasaver

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.preference.PreferenceManager
import com.jhaiian.clint.util.BoolPref
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors

object DataSaverMode {

    val ENABLED = BoolPref("data_saver_enabled", false)
    val METERED_ONLY = BoolPref("data_saver_metered_only", true)
    val DISABLE_IMAGES = BoolPref("data_saver_disable_images", false)
    val DISABLE_AUTOPLAY = BoolPref("data_saver_disable_autoplay", true)
    val SEND_HEADER = BoolPref("data_saver_send_header", true)
    val BLOCK_FONTS = BoolPref("data_saver_block_fonts", true)
    val BLOCK_FRAMES = BoolPref("data_saver_block_frames", true)
    val BLOCK_PRELOAD = BoolPref("data_saver_block_preload", true)
    val BLOCK_VIDEO = BoolPref("data_saver_block_video", false)
    val BLOCK_SCRIPTS = BoolPref("data_saver_block_scripts", false)
    val BLOCK_CSS = BoolPref("data_saver_block_css", false)
    val CACHE_FIRST = BoolPref("data_saver_cache_first", true)
    val DISABLE_SUGGESTIONS = BoolPref("data_saver_disable_suggestions", true)
    val DISABLE_FAVICONS = BoolPref("data_saver_disable_favicons", true)

    val SETTINGS = listOf(
        ENABLED, METERED_ONLY, DISABLE_IMAGES, DISABLE_AUTOPLAY, SEND_HEADER, BLOCK_FONTS, BLOCK_FRAMES,
        BLOCK_PRELOAD, BLOCK_VIDEO, BLOCK_SCRIPTS, BLOCK_CSS, CACHE_FIRST, DISABLE_SUGGESTIONS, DISABLE_FAVICONS
    )

    val PAGE_KEYS: Set<String> = (SETTINGS - DISABLE_SUGGESTIONS - DISABLE_FAVICONS).mapTo(HashSet()) { it.key }

    @Volatile
    private var metered = true
    private var registered = false
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var onActiveChanged: (() -> Unit)? = null

    fun isActive(prefs: SharedPreferences): Boolean {
        if (!prefs[ENABLED]) return false
        if (!prefs[METERED_ONLY]) return true
        return metered
    }

    fun isActive(prefs: SharedPreferences, feature: BoolPref): Boolean = isActive(prefs) && prefs[feature]

    fun register(context: Context) {
        if (registered) return
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        metered = manager.isActiveNetworkMetered
        registered = true
        ignoreErrors {
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    update(prefs, !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
                }

                override fun onLost(network: Network) {
                    update(prefs, true)
                }
            })
        }
    }

    private fun update(prefs: SharedPreferences, newMetered: Boolean) {
        val before = isActive(prefs)
        metered = newMetered
        if (before != isActive(prefs)) {
            mainHandler.post { onActiveChanged?.invoke() }
        }
    }
}
