package com.jhaiian.clint.browser.toolbar

import android.content.SharedPreferences
import com.jhaiian.clint.util.StringPref
import com.jhaiian.clint.util.get

object ToolbarPrefs {
    val ADDRESS_BAR_POSITION = StringPref("address_bar_position", "top")
    val SCROLL_HIDE_MODE = StringPref("scroll_hide_mode", "off")

    private val SPLIT_SCROLL_HIDE_MODES = setOf("off", "search_bar", "navigation_bar", "both")

    fun scrollHideModeFor(mode: String, position: String): String = when {
        position == "split" -> if (mode in SPLIT_SCROLL_HIDE_MODES) mode else "off"
        mode == "search_bar" || (mode == "navigation_bar" && position == "bottom") -> "search_bar"
        else -> "off"
    }

    fun fullScrollHideMode(position: String): String = if (position == "split") "both" else "search_bar"
}

internal enum class BarHidePlan(val hidesTop: Boolean, val hidesBottom: Boolean) {
    TOP(hidesTop = true, hidesBottom = false),
    BOTTOM(hidesTop = false, hidesBottom = true),
    BOTH(hidesTop = true, hidesBottom = true);

    fun leadFraction(topFraction: Float, bottomFraction: Float): Float = if (hidesBottom) bottomFraction else topFraction

    companion object {
        fun of(prefs: SharedPreferences): BarHidePlan? = when (prefs[ToolbarPrefs.SCROLL_HIDE_MODE]) {
            "search_bar" -> if (prefs[ToolbarPrefs.ADDRESS_BAR_POSITION] == "bottom") BOTTOM else TOP
            "navigation_bar" -> BOTTOM
            "both" -> BOTH
            else -> null
        }
    }
}
