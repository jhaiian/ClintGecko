package com.jhaiian.clint.settings

import android.content.Intent
import com.jhaiian.clint.browser.webview.ClintGecko
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.settings.accessibility.AccessibilityPrefs
import com.jhaiian.clint.settings.accessibility.AccessibilityScreen
import com.jhaiian.clint.settings.accessibility.AccessibilityUiState
import com.jhaiian.clint.settings.datasaver.DataSaverScreen
import com.jhaiian.clint.settings.datasaver.DataSaverUiState
import com.jhaiian.clint.settings.desktopmode.DesktopModeActivity
import com.jhaiian.clint.settings.datasaver.DataSaverExceptionActivity
import com.jhaiian.clint.settings.site.SiteSettingsScreen
import com.jhaiian.clint.settings.site.SiteSettingsUiState
import com.jhaiian.clint.settings.sitepermissions.SitePermissionActivity
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.settings.accessibility.WebsiteColorFilterDialog

@Composable
fun SiteSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }

    fun behaviorFor(type: String): String = SitePermissionManager.defaultBehavior(activity, type)

    fun desktopModeSaveState(): String =
        prefs.getString(DesktopModeActivity.PREF_DESKTOP_MODE_SAVE_STATE, DesktopModeActivity.VALUE_SAVE_STATE) ?: DesktopModeActivity.VALUE_SAVE_STATE

    val uiState = remember {
        SiteSettingsUiState(
            initialCameraBehavior = behaviorFor(SitePermissionDatabase.TYPE_CAMERA),
            initialMicBehavior = behaviorFor(SitePermissionDatabase.TYPE_MIC),
            initialLocationBehavior = behaviorFor(SitePermissionDatabase.TYPE_LOCATION),
            initialNotificationsBehavior = behaviorFor(SitePermissionDatabase.TYPE_NOTIFICATION),
            initialClipboardBehavior = behaviorFor(SitePermissionDatabase.TYPE_CLIPBOARD),
            initialDesktopModeSaveState = desktopModeSaveState(),
            initialOpenInAppBehavior = behaviorFor(SitePermissionDatabase.TYPE_OPEN_IN_APP)
        )
    }

    fun openPermission(type: String) {
        activity.startActivity(Intent(activity, SitePermissionActivity::class.java).putExtra(SitePermissionActivity.EXTRA_TYPE, type))
    }

    OnResume {
        uiState.cameraBehavior = behaviorFor(SitePermissionDatabase.TYPE_CAMERA)
        uiState.micBehavior = behaviorFor(SitePermissionDatabase.TYPE_MIC)
        uiState.locationBehavior = behaviorFor(SitePermissionDatabase.TYPE_LOCATION)
        uiState.notificationsBehavior = behaviorFor(SitePermissionDatabase.TYPE_NOTIFICATION)
        uiState.clipboardBehavior = behaviorFor(SitePermissionDatabase.TYPE_CLIPBOARD)
        uiState.desktopModeSaveState = desktopModeSaveState()
        uiState.openInAppBehavior = behaviorFor(SitePermissionDatabase.TYPE_OPEN_IN_APP)
    }

    SiteSettingsScreen(
        state = uiState,
        onCameraClick = { openPermission(SitePermissionDatabase.TYPE_CAMERA) },
        onMicClick = { openPermission(SitePermissionDatabase.TYPE_MIC) },
        onLocationClick = { openPermission(SitePermissionDatabase.TYPE_LOCATION) },
        onNotificationsClick = { openPermission(SitePermissionDatabase.TYPE_NOTIFICATION) },
        onClipboardClick = { openPermission(SitePermissionDatabase.TYPE_CLIPBOARD) },
        onOpenInAppClick = { openPermission(SitePermissionDatabase.TYPE_OPEN_IN_APP) },
        onDesktopModeClick = { activity.startActivity(Intent(activity, DesktopModeActivity::class.java)) },
        onDataSaverClick = { activity.startActivity(Intent(activity, DataSaverExceptionActivity::class.java)) }
    )
}

@Composable
fun DataSaverPane(activity: SettingsActivity) {
    val uiState = remember { DataSaverUiState(PreferenceManager.getDefaultSharedPreferences(activity)) }
    DataSaverScreen(state = uiState, onToggle = uiState::toggle)
}

@Composable
fun AccessibilityPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val uiState = remember {
        AccessibilityUiState(
            initialAutoFontSize = AccessibilityPrefs.autoFontSize(prefs),
            initialFontSizePercent = AccessibilityPrefs.fontSizePercent(prefs),
            initialForceZoom = AccessibilityPrefs.forceZoom(prefs),
            initialColorFilter = AccessibilityPrefs.colorFilter(prefs),
            initialColorFilterKeepImages = AccessibilityPrefs.colorFilterKeepImages(prefs)
        )
    }
    var showColorFilterDialog by remember { mutableStateOf(false) }

    if (showColorFilterDialog) {
        WebsiteColorFilterDialog(
            current = uiState.colorFilter,
            onSelect = { value ->
                showColorFilterDialog = false
                if (value != uiState.colorFilter) {
                    prefs.edit().putString(AccessibilityPrefs.PREF_COLOR_FILTER, value).apply()
                    uiState.colorFilter = value
                    ClintGecko.applyColorFilter(activity)
                }
            },
            onDismiss = { showColorFilterDialog = false }
        )
    }

    AccessibilityScreen(
        state = uiState,
        onAutoFontSizeClick = {
            val newValue = !uiState.autoFontSize
            prefs.edit().putBoolean(AccessibilityPrefs.PREF_AUTO_FONT_SIZE, newValue).apply()
            uiState.autoFontSize = newValue
            ClintGecko.applyFontSize(activity)
        },
        onFontSizeChange = { percent ->
            if (!uiState.autoFontSize) uiState.fontSizePercent = percent
        },
        onFontSizeChangeFinished = {
            if (!uiState.autoFontSize) {
                prefs.edit().putInt(AccessibilityPrefs.PREF_FONT_SIZE_PERCENT, uiState.fontSizePercent).apply()
                ClintGecko.applyFontSize(activity)
            }
        },
        onForceZoomClick = {
            val newValue = !uiState.forceZoom
            prefs.edit().putBoolean(AccessibilityPrefs.PREF_FORCE_ZOOM, newValue).apply()
            uiState.forceZoom = newValue
            ClintGecko.applyForceZoom(activity)
        },
        onColorFilterClick = { showColorFilterDialog = true },
        onKeepImageColorsClick = {
            if (uiState.colorFilter != AccessibilityPrefs.COLOR_FILTER_OFF) {
                val newValue = !uiState.colorFilterKeepImages
                prefs.edit().putBoolean(AccessibilityPrefs.PREF_COLOR_FILTER_KEEP_IMAGES, newValue).apply()
                uiState.colorFilterKeepImages = newValue
                ClintGecko.applyColorFilter(activity)
            }
        }
    )
}
