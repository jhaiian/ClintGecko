package com.jhaiian.clint.ui

import android.content.Context
import android.view.Window
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager

@Immutable
data class SystemBars(val hideStatusBar: Boolean, val hideSystemNavigation: Boolean) {
    fun applyTo(window: Window) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val statusBars = WindowInsetsCompat.Type.statusBars()
        val navigationBars = WindowInsetsCompat.Type.navigationBars()
        if (hideStatusBar) controller.hide(statusBars) else controller.show(statusBars)
        if (hideSystemNavigation) controller.hide(navigationBars) else controller.show(navigationBars)
    }

    companion object {
        const val PREF_HIDE_STATUS_BAR = "hide_status_bar"
        const val PREF_HIDE_SYSTEM_NAVIGATION = "hide_system_navigation"

        fun read(context: Context): SystemBars {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            return SystemBars(
                hideStatusBar = prefs.getBoolean(PREF_HIDE_STATUS_BAR, false),
                hideSystemNavigation = prefs.getBoolean(PREF_HIDE_SYSTEM_NAVIGATION, false)
            )
        }
    }
}

val LocalSystemBars = compositionLocalOf { SystemBars(hideStatusBar = false, hideSystemNavigation = false) }
