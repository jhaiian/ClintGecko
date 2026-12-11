package com.jhaiian.clint.mediacapture

import android.net.Uri
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

data class MediaCaptureEntry(
    val media: DetectedMedia,
    val audio: DetectedMedia?,
    val estimatedBytes: Long?,
    val containerExtension: String?
)

internal fun mediaCaptureEntry(media: DetectedMedia, audio: DetectedMedia? = null) = MediaCaptureEntry(
    media,
    audio,
    if (audio != null) optionEstimatedBytes(MediaCaptureOption(media, audio)) else media.estimate?.estimatedBytes,
    media.estimate?.containerExtension
)

fun mediaCaptureEntryBytes(entry: MediaCaptureEntry): Long? =
    optionEstimatedBytes(MediaCaptureOption(entry.media, entry.audio))

fun pickPairedAudio(media: DetectedMedia, all: List<DetectedMedia>): DetectedMedia? =
    compatibleAudioTracks(media, all).firstOrNull()

fun pickSoleSubtitle(media: DetectedMedia, all: List<DetectedMedia>): DetectedMedia? {
    val group = media.groupUrl ?: return null
    val subtitles = all.filter { it.kind == MediaKind.SUBTITLE && it.groupUrl == group }
    return subtitles.singleOrNull()
}

fun suggestMediaCaptureFilename(media: DetectedMedia, pageTitle: String, containerExtension: String? = null): String {
    val fromUrl = runCatching { Uri.parse(media.url).lastPathSegment }.getOrNull()
    if (!fromUrl.isNullOrBlank() && fromUrl.contains('.') && !fromUrl.endsWith(".m3u8") && !fromUrl.endsWith(".mpd")) {
        return fromUrl
    }
    val ext = when {
        media.kind == MediaKind.SUBTITLE && (media.isHlsPlaylist || media.format.equals("HLS", true)) -> "vtt"
        media.format.equals("HLS", true) || media.format.equals("DASH", true) -> containerExtension ?: "mp4"
        else -> media.format.lowercase()
    }
    return "${sanitizeMediaCaptureFilenameBase(pageTitle)}.$ext"
}

private fun sanitizeMediaCaptureFilenameBase(title: String): String {
    val cleaned = title.replace(Regex("[/\\\\:*?\"<>|]"), "_").trim().take(80).trim()
    return cleaned.ifBlank { "media" }
}

fun isMediaCaptureManifestBased(media: DetectedMedia): Boolean =
    media.kind != MediaKind.SUBTITLE && media.groupUrl != null &&
        (media.format.equals("HLS", true) || media.format.equals("DASH", true))
