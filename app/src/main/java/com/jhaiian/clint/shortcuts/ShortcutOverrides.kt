package com.jhaiian.clint.shortcuts

import org.json.JSONArray
import org.json.JSONObject

enum class ShortcutOrientation(val key: String) {
    DEFAULT("default"),
    AUTO("auto"),
    PORTRAIT("portrait"),
    LANDSCAPE("landscape");

    companion object {
        fun of(key: String?): ShortcutOrientation = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

data class ShortcutOverrides(
    val desktopMode: Boolean? = null,
    val userAgent: String? = null,
    val orientation: ShortcutOrientation = ShortcutOrientation.DEFAULT,
    val keepScreenOn: Boolean = false,
    val textZoom: Int? = null,
    val websiteBlockerOff: Boolean = false,
    val dataSaverOff: Boolean = false,
    val fullscreen: Boolean = false,
    val pullToRefreshOff: Boolean = false,
    val backgroundPlayback: Boolean? = null,
    val openAtStart: Boolean = false,
    val appLock: Boolean = false,
    val blockScreenshots: Boolean = false,
    val notificationChannel: Boolean = false,
    val captureLinks: Boolean = false,
    val splash: Boolean = false,
    val disabledExtensions: Set<String> = emptySet()
) {
    fun toJson(): String {
        val json = JSONObject()
        desktopMode?.let { json.put(KEY_DESKTOP, it) }
        userAgent?.takeIf { it.isNotBlank() }?.let { json.put(KEY_USER_AGENT, it) }
        if (orientation != ShortcutOrientation.DEFAULT) json.put(KEY_ORIENTATION, orientation.key)
        if (keepScreenOn) json.put(KEY_KEEP_SCREEN_ON, true)
        textZoom?.let { json.put(KEY_TEXT_ZOOM, it) }
        if (websiteBlockerOff) json.put(KEY_BLOCKER_OFF, true)
        if (dataSaverOff) json.put(KEY_DATA_SAVER_OFF, true)
        if (fullscreen) json.put(KEY_FULLSCREEN, true)
        if (pullToRefreshOff) json.put(KEY_PULL_REFRESH_OFF, true)
        backgroundPlayback?.let { json.put(KEY_BACKGROUND_PLAYBACK, it) }
        if (openAtStart) json.put(KEY_OPEN_AT_START, true)
        if (appLock) json.put(KEY_APP_LOCK, true)
        if (blockScreenshots) json.put(KEY_BLOCK_SCREENSHOTS, true)
        if (notificationChannel) json.put(KEY_NOTIFICATION_CHANNEL, true)
        if (captureLinks) json.put(KEY_CAPTURE_LINKS, true)
        if (splash) json.put(KEY_SPLASH, true)
        if (disabledExtensions.isNotEmpty()) json.put(KEY_DISABLED_EXTENSIONS, JSONArray(disabledExtensions.sorted()))
        return json.toString()
    }

    companion object {
        const val TEXT_ZOOM_MIN = 50
        const val TEXT_ZOOM_MAX = 300

        private const val KEY_DESKTOP = "desktop"
        private const val KEY_USER_AGENT = "ua"
        private const val KEY_ORIENTATION = "orientation"
        private const val KEY_KEEP_SCREEN_ON = "screen_on"
        private const val KEY_TEXT_ZOOM = "text_zoom"
        private const val KEY_BLOCKER_OFF = "blocker_off"
        private const val KEY_DATA_SAVER_OFF = "data_saver_off"
        private const val KEY_FULLSCREEN = "fullscreen"
        private const val KEY_PULL_REFRESH_OFF = "pull_refresh_off"
        private const val KEY_BACKGROUND_PLAYBACK = "bg_playback"
        private const val KEY_OPEN_AT_START = "open_at_start"
        private const val KEY_APP_LOCK = "app_lock"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_NOTIFICATION_CHANNEL = "notification_channel"
        private const val KEY_CAPTURE_LINKS = "capture_links"
        private const val KEY_SPLASH = "splash"
        private const val KEY_DISABLED_EXTENSIONS = "disabled_extensions"

        fun fromJson(text: String?): ShortcutOverrides {
            if (text.isNullOrBlank()) return ShortcutOverrides()
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return ShortcutOverrides()
            fun optBool(key: String): Boolean? = if (json.has(key)) json.optBoolean(key) else null
            val extensions = json.optJSONArray(KEY_DISABLED_EXTENSIONS)?.let { array ->
                (0 until array.length()).mapNotNull { array.optString(it).takeIf { id -> id.isNotEmpty() } }.toSet()
            }.orEmpty()
            return ShortcutOverrides(
                desktopMode = optBool(KEY_DESKTOP),
                userAgent = json.optString(KEY_USER_AGENT).takeIf { it.isNotBlank() },
                orientation = ShortcutOrientation.of(json.optString(KEY_ORIENTATION)),
                keepScreenOn = json.optBoolean(KEY_KEEP_SCREEN_ON),
                textZoom = if (json.has(KEY_TEXT_ZOOM)) json.optInt(KEY_TEXT_ZOOM).coerceIn(TEXT_ZOOM_MIN, TEXT_ZOOM_MAX) else null,
                websiteBlockerOff = json.optBoolean(KEY_BLOCKER_OFF),
                dataSaverOff = json.optBoolean(KEY_DATA_SAVER_OFF),
                fullscreen = json.optBoolean(KEY_FULLSCREEN),
                pullToRefreshOff = json.optBoolean(KEY_PULL_REFRESH_OFF),
                backgroundPlayback = optBool(KEY_BACKGROUND_PLAYBACK),
                openAtStart = json.optBoolean(KEY_OPEN_AT_START),
                appLock = json.optBoolean(KEY_APP_LOCK),
                blockScreenshots = json.optBoolean(KEY_BLOCK_SCREENSHOTS),
                notificationChannel = json.optBoolean(KEY_NOTIFICATION_CHANNEL),
                captureLinks = json.optBoolean(KEY_CAPTURE_LINKS),
                splash = json.optBoolean(KEY_SPLASH),
                disabledExtensions = extensions
            )
        }
    }
}
