package com.jhaiian.clint.mediacapture

import android.content.SharedPreferences
import com.jhaiian.clint.util.DEFAULT_MEASUREMENT_SYSTEM
import com.jhaiian.clint.util.MEASUREMENT_SYSTEM_DECIMAL
import com.jhaiian.clint.util.PREF_MEASUREMENT_SYSTEM
import com.jhaiian.clint.util.get

data class MediaCaptureSizeFilter(
    val enabled: Boolean = MediaCapturePrefs.MIN_SIZE_ENABLED.default,
    val amount: Int = MediaCapturePrefs.MIN_SIZE_AMOUNT.default,
    val unit: MediaCaptureSizeUnit = MediaCapturePrefs.MIN_SIZE_UNIT.default
)

fun readMediaCaptureSizeFilter(prefs: SharedPreferences): MediaCaptureSizeFilter = MediaCaptureSizeFilter(
    enabled = prefs[MediaCapturePrefs.MIN_SIZE_ENABLED],
    amount = prefs[MediaCapturePrefs.MIN_SIZE_AMOUNT].coerceIn(1, MediaCapturePrefs.MIN_SIZE_MAX_AMOUNT),
    unit = prefs[MediaCapturePrefs.MIN_SIZE_UNIT]
)

fun writeMediaCaptureSizeFilter(prefs: SharedPreferences, filter: MediaCaptureSizeFilter) {
    prefs.edit()
        .putBoolean(MediaCapturePrefs.MIN_SIZE_ENABLED.key, filter.enabled)
        .putInt(MediaCapturePrefs.MIN_SIZE_AMOUNT.key, filter.amount)
        .putString(MediaCapturePrefs.MIN_SIZE_UNIT.key, MediaCapturePrefs.MIN_SIZE_UNIT.encode(filter.unit))
        .apply()
}

fun mediaCaptureMinBytes(filter: MediaCaptureSizeFilter, prefs: SharedPreferences): Long {
    if (!filter.enabled) return 0L
    val decimal = prefs.getString(PREF_MEASUREMENT_SYSTEM, DEFAULT_MEASUREMENT_SYSTEM) == MEASUREMENT_SYSTEM_DECIMAL
    val kb = if (decimal) 1000L else 1024L
    val multiplier = if (filter.unit == MediaCaptureSizeUnit.MB) kb * kb else kb
    return filter.amount.toLong() * multiplier
}

fun optionPassesMinSize(option: MediaCaptureOption, minBytes: Long): Boolean {
    if (minBytes <= 0L) return true
    val bytes = optionEstimatedBytes(option) ?: return true
    return bytes >= minBytes
}

fun mediaPassesMinSize(media: DetectedMedia, minBytes: Long): Boolean {
    if (minBytes <= 0L || media.kind == MediaKind.SUBTITLE) return true
    val bytes = mediaEstimatedBytes(media) ?: return true
    return bytes >= minBytes
}
