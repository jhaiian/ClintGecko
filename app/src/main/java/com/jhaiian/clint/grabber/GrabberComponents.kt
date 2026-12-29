package com.jhaiian.clint.grabber

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintCheckbox
import com.jhaiian.clint.ui.ClintDropdownMenu
import com.jhaiian.clint.ui.glass.GlassCard
import com.jhaiian.clint.ui.glass.GlassPanel
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.glass.pageFill
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.rememberClintFavicon
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Composable
internal fun GrabberSourceCard(
    url: String,
    title: String,
    isIncognito: Boolean,
    depth: Int,
    stacked: Boolean,
    onEditUrl: () -> Unit,
    onDepthChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    GlassCard(GlassSurface.LIST_CARDS, RoundedCornerShape(20.dp), colors.cardBackground, modifier.fillMaxWidth()) {
        if (stacked) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SourceIdentity(url, title, isIncognito, onEditUrl, Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.grabber_depth_label),
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    DepthSelector(depth, onDepthChange)
                }
            }
        } else {
            Row(
                Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SourceIdentity(url, title, isIncognito, onEditUrl, Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stringResource(R.string.grabber_depth_label),
                        color = colors.secondaryText,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(end = 4.dp, bottom = 2.dp)
                    )
                    DepthSelector(depth, onDepthChange)
                }
            }
        }
    }
}

@Composable
private fun SourceIdentity(
    url: String,
    title: String,
    isIncognito: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    val favicon = if (url.isBlank()) null else rememberClintFavicon(url, incognito = isIncognito)
    val host = remember(url) { url.toHttpUrlOrNull()?.host.orEmpty() }
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = stringResource(R.string.grabber_edit_address_desc), role = Role.Button, onClick = onEdit)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(insideGlass(colors.surfaceVariant)),
            contentAlignment = Alignment.Center
        ) {
            if (favicon != null) {
                Image(bitmap = favicon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(24.dp))
            } else {
                Icon(Icons.Filled.Language, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { host.ifBlank { stringResource(R.string.grabber_url_dialog_title) } },
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = url.ifBlank { stringResource(R.string.grabber_url_unset) },
                color = colors.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        }
        Icon(Icons.Filled.Edit, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun DepthSelector(depth: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Row(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(insideGlass(colors.surfaceVariant))
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (level in GrabberPrefs.MIN_DEPTH..GrabberPrefs.MAX_DEPTH) {
            val selected = level == depth
            val description = stringResource(R.string.grabber_depth_option, level)
            Box(
                Modifier
                    .size(width = 40.dp, height = 38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(if (selected) colors.primary else Color.Transparent)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onChange(level) })
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    level.toString(),
                    color = if (selected) colors.onPrimary else colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GrabberTypeChips(
    enabled: Set<GrabberFileType>,
    counts: Map<GrabberFileType, Int>,
    wrap: Boolean,
    onTypeClick: (GrabberFileType) -> Unit,
    modifier: Modifier = Modifier
) {
    if (wrap) {
        FlowRow(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GrabberFileType.entries.forEach { type ->
                TypeChip(type, type in enabled, counts[type] ?: 0) { onTypeClick(type) }
            }
        }
    } else {
        Row(
            modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GrabberFileType.entries.forEach { type ->
                TypeChip(type, type in enabled, counts[type] ?: 0) { onTypeClick(type) }
            }
        }
    }
}

@Composable
private fun TypeChip(type: GrabberFileType, selected: Boolean, count: Int, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    val shape = RoundedCornerShape(20.dp)
    val content = if (selected) colors.primary else colors.onSurface
    val interaction = if (type == GrabberFileType.CUSTOM) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
    }
    Row(
        Modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected) colors.primary.copy(alpha = 0.5f) else colors.divider, shape)
            .then(interaction)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(type.icon(), contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(stringResource(type.labelRes()), color = content, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        if (count > 0) {
            Text(count.toString(), color = content.copy(alpha = 0.7f), fontSize = 12.sp)
        }
    }
}

@Composable
internal fun GrabberGroupHeader(
    type: GrabberFileType,
    count: Int,
    allSelected: Boolean,
    collapsed: Boolean,
    onToggleAll: (Boolean) -> Unit,
    onToggleCollapsed: () -> Unit,
    modifier: Modifier = Modifier,
    startInset: Dp = 20.dp,
    endInset: Dp = 12.dp
) {
    val colors = LocalClintColors.current
    val label = stringResource(type.labelRes())
    val description = stringResource(R.string.grabber_group_select_desc, label)
    val collapseLabel = stringResource(
        if (collapsed) R.string.grabber_group_expand_desc else R.string.grabber_group_collapse_desc,
        label
    )
    Row(
        modifier
            .fillMaxWidth()
            .background(pageFill(colors.background))
            .clickable(onClickLabel = collapseLabel, role = Role.Button, onClick = onToggleCollapsed)
            .height(GrabberHeaderHeight)
            .padding(start = startInset, end = endInset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(type.icon(), contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
        Spacer(Modifier.width(8.dp))
        Text(count.toString(), color = colors.secondaryText, fontSize = 13.sp)
        Spacer(Modifier.width(4.dp))
        Icon(
            if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
            contentDescription = null,
            tint = colors.secondaryText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.weight(1f))
        ClintCheckbox(
            checked = allSelected,
            onCheckedChange = onToggleAll,
            modifier = Modifier.semantics { contentDescription = description }
        )
    }
}

@Composable
internal fun GrabberSelectionBar(
    visible: Boolean,
    count: Int,
    bytes: Long,
    onDownload: () -> Unit,
    onAddPaused: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut()
    ) {
        GlassPanel(
            surface = GlassSurface.FLOATING_BARS,
            shape = RoundedCornerShape(28.dp),
            color = colors.cardBackground,
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).widthIn(max = 560.dp).fillMaxWidth(),
            elevation = 8.dp
        ) {
            Row(
                Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.grabber_selected_count, count),
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (bytes > 0L) {
                        Text(
                            stringResource(R.string.grabber_selected_size, formatFileSize(bytes)),
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                DownloadSplitButton(onDownload, onAddPaused)
            }
        }
    }
}

@Composable
private fun DownloadSplitButton(onDownload: () -> Unit, onAddPaused: () -> Unit) {
    val colors = LocalClintColors.current
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.clip(RoundedCornerShape(24.dp)).background(colors.primary).height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.fillMaxHeight().clickable(role = Role.Button, onClick = onDownload).padding(start = 18.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Download, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.action_download),
                color = colors.onPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        Box(Modifier.width(1.dp).height(24.dp).background(colors.onPrimary.copy(alpha = 0.3f)))
        Box {
            Box(
                Modifier
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.grabber_more_download_options)) { menuOpen = true }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.grabber_more_download_options),
                    tint = colors.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            ClintDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                ListMenuItem(Icons.Filled.Pause, stringResource(R.string.grabber_add_paused), false) {
                    menuOpen = false
                    onAddPaused()
                }
            }
        }
    }
}

@Composable
internal fun GrabberMessage(
    icon: ImageVector,
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    val colors = LocalClintColors.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text(hint, color = colors.secondaryText, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        content()
    }
}
