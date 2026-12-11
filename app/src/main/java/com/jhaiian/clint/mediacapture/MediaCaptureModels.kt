package com.jhaiian.clint.mediacapture

import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.util.BoolPref
import com.jhaiian.clint.util.EnumPref
import com.jhaiian.clint.util.IntPref

enum class MediaCaptureSizeUnit(val key: String, @StringRes val labelRes: Int) {
    KB("kb", R.string.media_capture_unit_kb),
    MB("mb", R.string.media_capture_unit_mb)
}

object MediaCapturePrefs {
    val ENABLED = BoolPref("media_capture_enabled", true)
    val CONVERT_TS_TO_MP4 = BoolPref("media_capture_convert_ts_to_mp4", true)
    val MIN_SIZE_ENABLED = BoolPref("media_capture_min_size_enabled", false)
    val MIN_SIZE_AMOUNT = IntPref("media_capture_min_size_amount", 500)
    val MIN_SIZE_UNIT = EnumPref("media_capture_min_size_unit", MediaCaptureSizeUnit.KB, MediaCaptureSizeUnit.entries, MediaCaptureSizeUnit::key)
    const val MIN_SIZE_MAX_AMOUNT = 99999
}

enum class MediaKind { VIDEO, AUDIO, SUBTITLE }

enum class ManifestType { HLS, DASH }

data class PageMediaCandidate(
    val url: String,
    val label: String?,
    val language: String?
)

data class HlsSegmentEstimate(
    val segmentCount: Int,
    val estimatedBytes: Long?,
    val containerExtension: String?
)

data class DetectedMedia(
    val id: String,
    val url: String,
    val kind: MediaKind,
    val format: String,
    val mimeType: String? = null,
    val label: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val bandwidthBitsPerSec: Long? = null,
    val durationSeconds: Double? = null,
    val sizeBytes: Long? = null,
    val isLive: Boolean = false,
    val hasAudio: Boolean? = null,
    val groupUrl: String? = null,
    val pageUrl: String = "",
    val detectedAtMillis: Long = 0L,
    val requestHeaders: Map<String, String> = emptyMap(),
    val mediaGroupId: String? = null,
    val audioGroupRef: String? = null,
    val language: String? = null,
    val isDefaultTrack: Boolean = false,
    val representationId: String? = null,
    val estimate: HlsSegmentEstimate? = null,
    val cueCount: Int? = null,
    val isHlsPlaylist: Boolean = false,
    val codecs: String? = null,
    val frameRate: Double? = null,
    val channels: Int? = null
)
