package com.jhaiian.clint.mediacapture

import com.jhaiian.clint.ui.ClintDropdownMenu
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

private val SIZE_PRESETS = listOf(
    100 to MediaCaptureSizeUnit.KB,
    500 to MediaCaptureSizeUnit.KB,
    1 to MediaCaptureSizeUnit.MB,
    5 to MediaCaptureSizeUnit.MB,
    10 to MediaCaptureSizeUnit.MB
)

@Composable
internal fun MediaCaptureHeader(
    count: Int,
    statusText: String?,
    sortMode: MediaCaptureSort,
    onSortSelected: (MediaCaptureSort) -> Unit,
    onDismiss: () -> Unit,
    showActions: Boolean,
    selectionMode: Boolean,
    onToggleSelection: () -> Unit,
    settingsOpen: Boolean,
    filterActive: Boolean,
    onToggleSettings: () -> Unit
) {
    val colors = LocalClintColors.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 4.dp)) {
            Text(
                stringResource(R.string.media_capture_dialog_title),
                color = colors.popupText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (statusText != null) {
                Text(
                    statusText,
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (showActions && count > 0) {
            IconButton(onClick = onToggleSelection, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Checklist,
                    contentDescription = stringResource(R.string.media_capture_select),
                    tint = if (selectionMode) colors.primary else colors.iconTint
                )
            }
        }
        if (showActions) {
            IconButton(onClick = onToggleSettings, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.media_capture_settings),
                    tint = if (settingsOpen || filterActive) colors.primary else colors.iconTint
                )
            }
        }
        if (count > 1) {
            Box {
                IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(R.string.downloads_sort),
                        tint = colors.iconTint
                    )
                }
                ClintDropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false }
                ) {
                    ListMenuItem(Icons.Filled.HighQuality, stringResource(R.string.media_capture_sort_quality), sortMode == MediaCaptureSort.QUALITY) {
                        sortMenuOpen = false
                        onSortSelected(MediaCaptureSort.QUALITY)
                    }
                    ListMenuItem(Icons.Filled.FormatSize, stringResource(R.string.downloads_sort_by_size), sortMode == MediaCaptureSort.SIZE) {
                        sortMenuOpen = false
                        onSortSelected(MediaCaptureSort.SIZE)
                    }
                    ListMenuItem(Icons.Filled.ArrowDownward, stringResource(R.string.media_capture_sort_newest), sortMode == MediaCaptureSort.NEWEST) {
                        sortMenuOpen = false
                        onSortSelected(MediaCaptureSort.NEWEST)
                    }
                    ListMenuItem(Icons.Filled.ArrowUpward, stringResource(R.string.media_capture_sort_oldest), sortMode == MediaCaptureSort.OLDEST) {
                        sortMenuOpen = false
                        onSortSelected(MediaCaptureSort.OLDEST)
                    }
                }
            }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.media_capture_close),
                tint = colors.iconTint
            )
        }
    }
}

@Composable
private fun mediaCaptureFilterSizeLabel(filter: MediaCaptureSizeFilter): String =
    "${filter.amount} " + stringResource(filter.unit.labelRes)

@Composable
internal fun MediaCaptureSettingsPanel(
    convertTsToMp4: Boolean,
    onConvertTsChange: (Boolean) -> Unit,
    filter: MediaCaptureSizeFilter,
    onFilterChange: (MediaCaptureSizeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    var amountText by remember { mutableStateOf(filter.amount.toString()) }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        MediaCaptureToggleRow(
            title = stringResource(R.string.media_capture_filter_title),
            summary = stringResource(R.string.media_capture_filter_summary),
            checked = filter.enabled
        ) { onFilterChange(filter.copy(enabled = !filter.enabled)) }
        if (filter.enabled) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ClintOutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(5)
                        amountText = digits
                        digits.toIntOrNull()
                            ?.takeIf { it in 1..MediaCapturePrefs.MIN_SIZE_MAX_AMOUNT }
                            ?.let { onFilterChange(filter.copy(amount = it)) }
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.media_capture_filter_min_size_hint)) },
                    singleLine = true,
                    isError = (amountText.toIntOrNull() ?: 0) < 1,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(Modifier.width(8.dp))
                val toggleShape = RoundedCornerShape(12.dp)
                Row(
                    Modifier
                        .height(56.dp)
                        .clip(toggleShape)
                        .border(1.dp, colors.divider, toggleShape)
                ) {
                    MediaCaptureSizeUnit.entries.forEach { unit ->
                        val active = filter.unit == unit
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .background(if (active) colors.primary else Color.Transparent)
                                .clickable { onFilterChange(filter.copy(unit = unit)) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                stringResource(unit.labelRes),
                                color = if (active) colors.onPrimary else colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            MediaCaptureFlowRow(Modifier.padding(top = 10.dp, start = 4.dp), spacing = 8) {
                SIZE_PRESETS.forEach { (amount, unit) ->
                    val active = filter.amount == amount && filter.unit == unit
                    Text(
                        "$amount " + stringResource(unit.labelRes),
                        color = if (active) colors.primary else colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) colors.primary.copy(alpha = 0.16f) else colors.onSurface.copy(alpha = 0.07f))
                            .clickable {
                                amountText = amount.toString()
                                onFilterChange(filter.copy(amount = amount, unit = unit))
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = colors.popupStroke, modifier = Modifier.padding(vertical = 8.dp))
        MediaCaptureToggleRow(
            title = stringResource(R.string.media_capture_convert_ts_to_mp4),
            summary = null,
            checked = convertTsToMp4
        ) { onConvertTsChange(!convertTsToMp4) }
    }
}

@Composable
private fun MediaCaptureToggleRow(title: String, summary: String?, checked: Boolean, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (summary != null) {
                Text(summary, color = colors.secondaryText, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        ClintSwitch(checked = checked)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MediaCaptureFlowRow(modifier: Modifier = Modifier, spacing: Int = 4, content: @Composable () -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.dp)
    ) { content() }
}

@Composable
internal fun MediaCaptureFilterBanner(filter: MediaCaptureSizeFilter, onShowAll: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Tune,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            stringResource(R.string.media_capture_filter_active, mediaCaptureFilterSizeLabel(filter)),
            color = colors.secondaryText,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f).padding(start = 8.dp, top = 6.dp, bottom = 6.dp)
        )
        TextButton(onClick = onShowAll) {
            Text(stringResource(R.string.media_capture_filter_show_all), color = colors.primary, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun MediaCaptureEmptyState() {
    val colors = LocalClintColors.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.VideoLibrary,
            contentDescription = null,
            tint = colors.secondaryText.copy(alpha = 0.5f),
            modifier = Modifier.size(40.dp)
        )
        Text(
            stringResource(R.string.media_capture_empty_state),
            color = colors.secondaryText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
internal fun MediaCaptureAllHiddenState(modifier: Modifier, filter: MediaCaptureSizeFilter, onShowAll: () -> Unit) {
    val colors = LocalClintColors.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.VideoLibrary,
            contentDescription = null,
            tint = colors.secondaryText.copy(alpha = 0.5f),
            modifier = Modifier.size(40.dp)
        )
        Text(
            stringResource(R.string.media_capture_filter_all_hidden, mediaCaptureFilterSizeLabel(filter)),
            color = colors.secondaryText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp).padding(top = 12.dp)
        )
        TextButton(onClick = onShowAll, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.media_capture_filter_show_all), color = colors.primary, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun MediaCaptureYouTubeState(modifier: Modifier, onGetYtdlnis: () -> Unit) {
    val colors = LocalClintColors.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.VideoLibrary,
            contentDescription = null,
            tint = colors.secondaryText.copy(alpha = 0.5f),
            modifier = Modifier.size(40.dp)
        )
        Text(
            stringResource(R.string.media_capture_youtube_title),
            color = colors.popupText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            stringResource(R.string.media_capture_youtube_message),
            color = colors.secondaryText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp).padding(top = 8.dp)
        )
        Button(
            onClick = onGetYtdlnis,
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(top = 20.dp)
        ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.media_capture_youtube_get_ytdlnis),
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
internal fun MediaCaptureSectionHeader(text: String) {
    Text(
        text,
        color = LocalClintColors.current.secondaryText,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}
