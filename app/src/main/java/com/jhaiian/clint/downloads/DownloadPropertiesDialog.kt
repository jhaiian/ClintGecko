package com.jhaiian.clint.downloads

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.R

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.downloads.torrent.TorrentSource
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import java.util.Date
import com.jhaiian.clint.util.copyToClipboard

@Composable
fun DownloadPropertiesDialog(
    item: DownloadItem,
    tick: Long,
    onDismiss: () -> Unit,
    onShare: (DownloadItem) -> Unit,
    onOpen: (DownloadItem) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalClintColors.current
    val scope = rememberCoroutineScope()

    val dash = stringResource(R.string.download_props_dash)
    val resolvedPath = remember(item.id, item.filename, item.contentUri, item.locationMode, item.customLocationUri, item.file) { resolvePropertiesPath(context, item, dash) }
    val totalBytesStr = if (item.totalBytes > 0) stringResource(R.string.download_props_size_format, formatFileSize(item.totalBytes), item.totalBytes) else dash
    val downloadedStr = if (item.bytesDownloaded > 0) stringResource(R.string.download_props_size_format, formatFileSize(item.bytesDownloaded), item.bytesDownloaded) else dash
    val activeElapsedSec = remember(item, tick) {
        val inProgress = if (item.activeStartedAt > 0L) System.currentTimeMillis() - item.activeStartedAt else 0L
        (item.activeElapsedMs + inProgress) / 1000L
    }
    val activeTimeStr = if (activeElapsedSec > 0) formatElapsed(activeElapsedSec) else dash
    val avgSpeedBytes = remember(item, tick) { item.averageSpeedBytesPerSec() }
    val avgSpeedStr = if (activeElapsedSec > 0 && item.bytesDownloaded > 0) stringResource(R.string.download_speed_only, formatFileSize(avgSpeedBytes)) else dash
    val showSegments = item.isStream && (item.streamSegDone > 0 || item.streamSegTotal > 0)
    val segmentsStr = stringResource(
        R.string.download_props_segments_format, item.streamSegDone,
        if (item.streamSegTotal > 0) item.streamSegTotal.toString() else dash
    )
    val avgSegmentStr = if (item.streamSegDone > 0 && item.streamSegBytes > 0L) formatFileSize(item.streamSegBytes / item.streamSegDone) else dash
    val dateAddedStr = if (item.startedAt > 0L) formatPropTimestamp(item.startedAt) else dash
    val completedAtResolved = remember(item.id, item.completedAt, item.status) {
        when {
            item.completedAt > 0L -> item.completedAt
            item.status == DownloadStatus.COMPLETE -> fallbackCompletedAt(context, item)
            else -> 0L
        }
    }
    val dateCompletedStr = if (completedAtResolved > 0L) formatPropTimestamp(completedAtResolved) else dash
    val yes = stringResource(R.string.download_props_yes)
    val no = stringResource(R.string.download_props_no)
    val canComputeHash = remember(item.file, item.status, tick) { item.file?.isFile == true }
    val isComplete = item.status == DownloadStatus.COMPLETE

    fun copy(value: String) {
        context.copyToClipboard("", value, context.getString(R.string.download_props_copied))
    }

    var md5 by remember(item.id, item.status, item.filename, item.file) { mutableStateOf<String?>(null) }
    var sha256 by remember(item.id, item.status, item.filename, item.file) { mutableStateOf<String?>(null) }
    var md5Computing by remember(item.id, item.status, item.filename, item.file) { mutableStateOf(false) }
    var sha256Computing by remember(item.id, item.status, item.filename, item.file) { mutableStateOf(false) }
    val checksumNa = stringResource(R.string.download_props_checksum_na)

    fun computeHash(algorithm: String, onDone: (String?) -> Unit) {
        val file = item.file ?: return
        scope.launch {
            withContext(Dispatchers.Default) {
                val hash = runCatching { computeFileHash(file, algorithm) }.getOrNull()
                withContext(Dispatchers.Main) { onDone(hash) }
            }
        }
    }

    ClintDialog(
        title = stringResource(R.string.download_props_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                if (isComplete) {
                    ClintDialogButton(stringResource(R.string.action_open)) { onDismiss(); onOpen(item) }
                }
                if (!item.isTorrentFolder) {
                    ClintDialogButton(stringResource(R.string.download_menu_share)) { onDismiss(); onShare(item) }
                }
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            PropSection(stringResource(R.string.download_props_section_file))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    PropRow(stringResource(R.string.download_props_label_filename), item.filename) { copy(item.filename) }
                    PropRow(stringResource(R.string.download_props_label_path), resolvedPath) { copy(resolvedPath) }
                    PropRow(stringResource(R.string.download_props_label_size), totalBytesStr) { copy(totalBytesStr) }
                    PropRow(stringResource(R.string.download_props_label_downloaded), downloadedStr) { copy(downloadedStr) }
                    item.torrent?.let { TorrentPropRows(it, ::copy) }
                }
            }

            PropSection(stringResource(R.string.download_props_section_source))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    val audioLink = item.streamAudioUrl
                    if (item.isStream && audioLink != null) {
                        PropRow(stringResource(R.string.download_props_label_video_url), item.streamVideoUrl) { copy(item.streamVideoUrl) }
                        PropRow(stringResource(R.string.download_props_label_audio_url), audioLink) { copy(audioLink) }
                    } else {
                        val link = item.mega?.link?.takeIf { it.isNotBlank() } ?: item.url
                        PropRow(stringResource(R.string.download_props_label_url), link) { copy(link) }
                    }
                    val page = item.pageUrl.ifBlank { item.streamPageUrl }
                    if (page.isNotEmpty()) {
                        PropRow(stringResource(R.string.download_props_label_page), page) { copy(page) }
                    }
                    if (item.referer.isNotEmpty() && item.referer != page) {
                        PropRow(stringResource(R.string.download_props_label_referer), item.referer) { copy(item.referer) }
                    }
                }
            }

            PropSection(stringResource(R.string.download_props_section_transfer))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    PropRow(stringResource(R.string.download_props_label_avg_speed), avgSpeedStr) { copy(avgSpeedStr) }
                    if (item.protocol.isNotEmpty()) {
                        PropRow(stringResource(R.string.download_props_label_protocol), item.protocol) { copy(item.protocol) }
                    }
                    if (showSegments) {
                        PropRow(stringResource(R.string.download_props_label_segments), segmentsStr) { copy(segmentsStr) }
                        PropRow(stringResource(R.string.download_props_label_avg_segment_size), avgSegmentStr) { copy(avgSegmentStr) }
                    }
                    PropRow(stringResource(R.string.download_props_label_active_time), activeTimeStr) { copy(activeTimeStr) }
                    PropRow(stringResource(R.string.download_props_label_date_added), dateAddedStr) { copy(dateAddedStr) }
                    PropRow(stringResource(R.string.download_props_label_date_completed), dateCompletedStr) { copy(dateCompletedStr) }
                }
            }

            PropSection(stringResource(R.string.download_props_section_settings))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    PropRow(stringResource(R.string.download_props_label_unmetered), if (item.unmeteredOnly) yes else no, null)
                    PropRow(stringResource(R.string.download_props_label_resumable), if (item.resumable) yes else no, null)
                }
            }

            if (!item.isTorrentFolder) {
                PropSection(stringResource(R.string.download_props_section_checksums))
                SettingsSection(colors.dialogSectionBackground) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        PropHashRow(
                            label = stringResource(R.string.download_props_label_md5),
                            value = md5,
                            computing = md5Computing,
                            canCompute = canComputeHash,
                            onCompute = { md5Computing = true; computeHash("MD5") { md5Computing = false; md5 = it ?: checksumNa } },
                            onCopy = { md5?.let { copy(it) } }
                        )
                        PropHashRow(
                            label = stringResource(R.string.download_props_label_sha256),
                            value = sha256,
                            computing = sha256Computing,
                            canCompute = canComputeHash,
                            onCompute = { sha256Computing = true; computeHash("SHA-256") { sha256Computing = false; sha256 = it ?: checksumNa } },
                            onCopy = { sha256?.let { copy(it) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TorrentPropRows(source: TorrentSource, copy: (String) -> Unit) {
    val uploaded = formatFileSize(source.uploadedBytes)
    PropRow(stringResource(R.string.torrent_props_label_uploaded), uploaded) { copy(uploaded) }
    if (source.multiFile) {
        val files = stringResource(R.string.torrent_props_files_value, source.selectedCount, source.fileCount)
        PropRow(stringResource(R.string.torrent_props_label_files), files) { copy(files) }
    }
}

@Composable
internal fun PropSection(title: String) {
    val colors = LocalClintColors.current
    Text(
        title, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
    )
}

@Composable
internal fun PropRow(label: String, value: String, onClick: (() -> Unit)?) {
    val colors = LocalClintColors.current
    Column(
        Modifier.fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 6.dp)
    ) {
        Text(label, color = colors.secondaryText, fontSize = 11.sp)
        Text(value, color = colors.onSurface, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun PropHashRow(label: String, value: String?, computing: Boolean, canCompute: Boolean, onCompute: () -> Unit, onCopy: () -> Unit) {
    val colors = LocalClintColors.current
    val noFile = stringResource(R.string.download_props_checksum_na_no_file)
    val computingStr = stringResource(R.string.download_props_computing)
    val displayValue = when {
        !canCompute -> noFile
        computing -> computingStr
        value != null -> value
        else -> stringResource(R.string.download_props_checksum_na)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).let { if (value != null) it.clickable(onClick = onCopy) else it }
        ) {
            Text(label, color = colors.secondaryText, fontSize = 11.sp)
            Text(displayValue, color = colors.onSurface, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (canCompute && value == null) {
            Button(onClick = onCompute, enabled = !computing) {
                Text(if (computing) computingStr else stringResource(R.string.download_props_compute))
            }
        }
    }
}

private fun computeFileHash(file: File, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm)
    FileInputStream(file).use { fis ->
        val buffer = ByteArray(8192)
        var read: Int
        while (fis.read(buffer).also { read = it } != -1) digest.update(buffer, 0, read)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun formatPropTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
}

internal fun resolvePropertiesPath(context: Context, item: DownloadItem, dash: String): String = when {
    item.contentUri != null -> {
        val uri = Uri.parse(item.contentUri)
        val seg = uri.lastPathSegment ?: item.contentUri
        when {
            seg.startsWith("primary:") -> "/storage/emulated/0/${seg.removePrefix("primary:")}"
            seg.contains(":") -> { val p = seg.split(":", limit = 2); "/storage/${p[0]}/${p[1]}" }
            else -> item.contentUri
        }
    }
    item.locationMode == DownloadSettingsKeys.MODE_CUSTOM -> {
        val treeUri = DownloadFileHelper.getSafTreeUri(context, item)
        if (treeUri != null) {
            val docId = try { DocumentsContract.getTreeDocumentId(treeUri) } catch (_: Throwable) { null }
            when {
                docId != null && docId.startsWith("primary:") -> "/storage/emulated/0/${docId.removePrefix("primary:")}/${item.filename}"
                docId != null && docId.contains(":") -> { val p = docId.split(":", limit = 2); "/storage/${p[0]}/${p[1]}/${item.filename}" }
                else -> treeUri.toString()
            }
        } else item.file?.absolutePath ?: dash
    }
    item.file != null -> item.file.absolutePath
    else -> dash
}

private fun fallbackCompletedAt(context: Context, item: DownloadItem): Long {
    val fileTime = item.file?.takeIf { it.exists() }?.lastModified() ?: 0L
    if (fileTime > 0L) return fileTime
    val uriStr = item.contentUri ?: return 0L
    return runCatching { DocumentFile.fromSingleUri(context, Uri.parse(uriStr))?.lastModified() ?: 0L }.getOrDefault(0L)
}
