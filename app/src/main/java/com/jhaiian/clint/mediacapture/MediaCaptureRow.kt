package com.jhaiian.clint.mediacapture

import com.jhaiian.clint.ui.ClintDropdownMenu
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.formatElapsed
import com.jhaiian.clint.ui.ClintCheckbox
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.ignoreErrors
import java.util.Locale
import android.content.Context
import com.jhaiian.clint.lucky.luckyIcon
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

private fun mediaKindIcon(kind: MediaKind): ImageVector = when (kind) {
    MediaKind.VIDEO -> Icons.Filled.VideoFile
    MediaKind.AUDIO -> Icons.Filled.AudioFile
    MediaKind.SUBTITLE -> Icons.Filled.Subtitles
}

private fun formatBitrate(bitsPerSec: Long): String {
    val mbps = bitsPerSec / 1_000_000.0
    return if (mbps >= 1.0) {
        String.format(Locale.US, "%.1f Mbps", mbps)
    } else {
        String.format(Locale.US, "%.0f Kbps", bitsPerSec / 1000.0)
    }
}

@Composable
internal fun mediaCaptureTitle(media: DetectedMedia): String {
    media.label?.takeIf { it.isNotBlank() }?.let { return it }
    if (media.width != null && media.height != null) return "${media.width}×${media.height}"
    val name = remember(media.url) { runCatching { Uri.parse(media.url).lastPathSegment }.getOrNull() }
    return name?.takeIf { it.isNotBlank() } ?: media.format
}

private fun mediaCaptureLanguage(media: DetectedMedia): String? {
    if (media.kind == MediaKind.VIDEO) return null
    val tag = media.language?.takeIf { it.isNotBlank() } ?: return null
    val locale = Locale.forLanguageTag(tag.replace('_', '-'))
    val localName = locale.getDisplayName(Locale.getDefault()).takeIf { it.isNotBlank() && !it.equals(tag, ignoreCase = true) }
    val englishName = locale.getDisplayName(Locale.ENGLISH).takeIf { it.isNotBlank() && !it.equals(tag, ignoreCase = true) }
    val name = localName ?: tag.uppercase(Locale.ROOT)
    val label = media.label
    if (label != null && listOfNotNull(localName, englishName).any { label.contains(it, ignoreCase = true) }) return null
    return name
}

private enum class MediaInfoChipKind { NORMAL, SIZE, ALERT }

private data class MediaInfoChip(val text: String, val kind: MediaInfoChipKind = MediaInfoChipKind.NORMAL)

private data class MediaOptionDetails(val videoLine: String?, val audioLine: String?, val chips: List<MediaInfoChip>)

@Composable
private fun mediaCaptureInfoChips(media: DetectedMedia, estimate: HlsSegmentEstimate?): List<MediaInfoChip> {
    val chips = mutableListOf<MediaInfoChip>()
    val exactBytes = media.sizeBytes?.takeIf { it > 0L }
    if (exactBytes != null) {
        chips += MediaInfoChip(formatFileSize(exactBytes), MediaInfoChipKind.SIZE)
    } else {
        mediaEstimatedBytes(media)?.takeIf { it > 0L }?.let {
            chips += MediaInfoChip(stringResource(R.string.media_capture_estimated_size, formatFileSize(it)), MediaInfoChipKind.SIZE)
        }
    }
    chips += MediaInfoChip(media.format)
    mediaCaptureLanguage(media)?.let { chips += MediaInfoChip(it) }
    mediaCaptureCodecParts(media).forEach { chips += MediaInfoChip(it) }
    media.bandwidthBitsPerSec?.takeIf { it > 0L }?.let { chips += MediaInfoChip(formatBitrate(it)) }
    media.durationSeconds?.takeIf { it > 0.0 }?.let { chips += MediaInfoChip(formatElapsed(it.toLong())) }
    media.cueCount?.takeIf { it > 0 }?.let { chips += MediaInfoChip(stringResource(R.string.media_capture_cue_count, it)) }
    if (estimate != null) chips += MediaInfoChip(stringResource(R.string.media_capture_segments_count, estimate.segmentCount))
    if (media.isLive) chips += MediaInfoChip(stringResource(R.string.media_capture_live_badge), MediaInfoChipKind.ALERT)
    if (media.kind == MediaKind.VIDEO && media.hasAudio == false) {
        chips += MediaInfoChip(stringResource(R.string.media_capture_no_audio_badge), MediaInfoChipKind.ALERT)
    }
    return chips
}

@Composable
private fun mediaCaptureCodecParts(media: DetectedMedia): List<String> {
    val parts = mutableListOf<String>()
    when (media.kind) {
        MediaKind.VIDEO -> {
            MediaCodecNames.videoLabel(media.codecs)?.let { parts += it }
            media.frameRate?.let { parts += stringResource(R.string.media_capture_fps, formatFrameRate(it)) }
        }
        MediaKind.AUDIO -> {
            MediaCodecNames.audioLabel(media.codecs)?.let { parts += it }
            mediaCaptureChannels(media.channels)?.let { parts += it }
        }
        MediaKind.SUBTITLE -> Unit
    }
    return parts
}

private fun formatFrameRate(rate: Double): String {
    val rounded = Math.round(rate)
    return if (kotlin.math.abs(rate - rounded) < 0.01) rounded.toString() else String.format(Locale.getDefault(), "%.2f", rate)
}

@Composable
private fun mediaCaptureChannels(channels: Int?): String? = when (channels) {
    null, 0 -> null
    1 -> stringResource(R.string.media_capture_channels_mono)
    2 -> stringResource(R.string.media_capture_channels_stereo)
    6 -> "5.1"
    8 -> "7.1"
    else -> stringResource(R.string.media_capture_channels_count, channels)
}

@Composable
private fun mediaCaptureOptionDetails(video: DetectedMedia, audio: DetectedMedia, estimatedBytes: Long?): MediaOptionDetails {
    val videoParts = mutableListOf<String>()
    MediaCodecNames.videoLabel(video.codecs)?.let { videoParts += it }
    video.frameRate?.let { videoParts += stringResource(R.string.media_capture_fps, formatFrameRate(it)) }
    video.bandwidthBitsPerSec?.takeIf { it > 0L }?.let { videoParts += formatBitrate(it) }
    val audioParts = mutableListOf<String>()
    MediaCodecNames.audioLabel(audio.codecs)?.let { audioParts += it }
    mediaCaptureChannels(audio.channels)?.let { audioParts += it }
    audio.bandwidthBitsPerSec?.takeIf { it > 0L }?.let { audioParts += formatBitrate(it) }
    val chips = mutableListOf<MediaInfoChip>()
    estimatedBytes?.takeIf { it > 0L }?.let {
        chips += MediaInfoChip(stringResource(R.string.media_capture_estimated_size, formatFileSize(it)), MediaInfoChipKind.SIZE)
    }
    chips += MediaInfoChip(video.format)
    (video.durationSeconds ?: audio.durationSeconds)?.takeIf { it > 0.0 }?.let { chips += MediaInfoChip(formatElapsed(it.toLong())) }
    if (video.isLive) chips += MediaInfoChip(stringResource(R.string.media_capture_live_badge), MediaInfoChipKind.ALERT)
    return MediaOptionDetails(
        videoLine = videoParts.takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.media_capture_option_video_info, it.joinToString(INFO_SEPARATOR)) },
        audioLine = audioParts.takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.media_capture_option_audio_info, it.joinToString(INFO_SEPARATOR)) },
        chips = chips
    )
}

@Composable
private fun MediaInfoChipView(chip: MediaInfoChip) {
    val colors = LocalClintColors.current
    val accent = when (chip.kind) {
        MediaInfoChipKind.SIZE -> colors.primary
        MediaInfoChipKind.ALERT -> colors.colorError
        MediaInfoChipKind.NORMAL -> colors.secondaryText
    }
    val highlighted = chip.kind != MediaInfoChipKind.NORMAL
    Text(
        chip.text,
        color = accent,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (highlighted) accent.copy(alpha = 0.14f) else colors.onSurface.copy(alpha = 0.07f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

private fun startExternalStream(context: Context, media: DetectedMedia) {
    val mime = media.mimeType ?: when (media.kind) {
        MediaKind.AUDIO -> "audio/*"
        MediaKind.SUBTITLE -> "text/*"
        MediaKind.VIDEO -> "video/*"
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(media.url), mime)
    }
    ignoreErrors { context.startActivity(Intent.createChooser(intent, media.url)) }
}

private fun shareDownloadLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    ignoreErrors { context.startActivity(Intent.createChooser(intent, context.getString(R.string.link_share))) }
}

@Composable
internal fun MediaCaptureRow(
    media: DetectedMedia,
    onCopyLink: (String) -> Unit,
    audio: DetectedMedia? = null,
    audioOrdinal: Int = 0,
    isBest: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onPreview: (() -> Unit)? = null,
    onPlayWithLucky: (() -> Unit)? = null,
    onDownload: (Long?, String?) -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val estimate = media.estimate
    val optionBytes = if (audio != null) optionEstimatedBytes(MediaCaptureOption(media, audio)) else estimate?.estimatedBytes
    val audioName = audio?.let { audioTrackName(it) ?: stringResource(R.string.media_capture_audio_track_number, audioOrdinal.coerceAtLeast(1)) }
    val details = if (audio != null) mediaCaptureOptionDetails(media, audio, optionBytes) else null
    val chips = details?.chips ?: mediaCaptureInfoChips(media, estimate)
    val title = mediaCaptureTitle(media).let { if (audioName != null) "$it + $audioName" else it }
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.primary.copy(alpha = 0.14f) else colors.cardBackground)
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() else onDownload(optionBytes, estimate?.containerExtension) },
                onLongClick = onLongClick
            )
            .padding(start = if (selectionMode) 6.dp else 14.dp, end = if (selectionMode) 14.dp else 2.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (selectionMode) {
            ClintCheckbox(checked = selected, onCheckedChange = { onToggleSelect() })
        }
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(
                mediaKindIcon(media.kind),
                contentDescription = null,
                tint = colors.iconTint,
                modifier = Modifier.size(22.dp)
            )
            if (media.kind == MediaKind.VIDEO && media.hasAudio == false) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(colors.cardBackground),
                    contentAlignment = Alignment.Center
                ) {
                    if (audio != null) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(12.dp)
                        )
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.media_capture_no_audio_badge),
                            tint = colors.colorError,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)) {
            MediaCaptureFlowRow(Modifier.padding(top = 2.dp), spacing = 6) {
                Text(
                    title,
                    color = colors.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                if (isBest) {
                    Text(
                        stringResource(R.string.media_capture_best_badge),
                        color = colors.primary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            details?.videoLine?.let { line ->
                Text(
                    line,
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            details?.audioLine?.let { line ->
                Text(
                    line,
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (chips.isNotEmpty()) {
                MediaCaptureFlowRow(Modifier.padding(top = 6.dp)) {
                    chips.forEach { MediaInfoChipView(it) }
                }
            }
        }
        if (!selectionMode) Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.media_capture_more_options),
                    tint = colors.iconTint.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
            ClintDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                if (onPlayWithLucky != null) {
                    ListMenuItem(luckyIcon(), stringResource(R.string.lucky_play_with), checked = false) {
                        menuExpanded = false
                        onPlayWithLucky()
                    }
                }
                ListMenuItem(Icons.Filled.PlayCircle, stringResource(R.string.media_capture_menu_stream), checked = false) {
                    menuExpanded = false
                    startExternalStream(context, media)
                }
                if (onPreview != null) {
                    ListMenuItem(Icons.Filled.Visibility, stringResource(R.string.media_capture_menu_preview), checked = false) {
                        menuExpanded = false
                        onPreview()
                    }
                }
                ListMenuItem(Icons.Filled.Download, stringResource(R.string.media_capture_download), checked = false) {
                    menuExpanded = false
                    onDownload(optionBytes, estimate?.containerExtension)
                }
                if (audio != null) {
                    ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.media_capture_menu_copy_audio_link), checked = false) {
                        menuExpanded = false
                        onCopyLink(audio.url)
                    }
                }
                ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.media_capture_menu_copy_link), checked = false) {
                    menuExpanded = false
                    onCopyLink(media.url)
                }
                ListMenuItem(Icons.Filled.Share, stringResource(R.string.media_capture_menu_share_link), checked = false) {
                    menuExpanded = false
                    shareDownloadLink(context, media.url)
                }
            }
        }
    }
}
