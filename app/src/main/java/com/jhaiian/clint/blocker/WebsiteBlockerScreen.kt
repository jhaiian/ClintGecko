package com.jhaiian.clint.blocker

import android.icu.text.CompactDecimalFormat
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoAdultContent
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.glass.glassSelection
import com.jhaiian.clint.ui.listscreen.ClintSearchField
import com.jhaiian.clint.ui.listscreen.ListSortKey
import com.jhaiian.clint.ui.listscreen.ListSortOrder
import com.jhaiian.clint.ui.listscreen.SelectionOptionsMenu
import com.jhaiian.clint.ui.listscreen.SortMenu
import com.jhaiian.clint.ui.status.FilterListItemOptionsMenu
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import java.util.Date
import java.util.Locale

fun categoryTitleRes(id: String): Int = when (id) {
    WebsiteBlockerCategoryIds.GAMBLING -> R.string.website_blocker_category_gambling
    WebsiteBlockerCategoryIds.MALWARE -> R.string.website_blocker_category_malware
    WebsiteBlockerCategoryIds.PIRACY -> R.string.website_blocker_category_piracy
    WebsiteBlockerCategoryIds.PORN -> R.string.website_blocker_category_porn
    WebsiteBlockerCategoryIds.SCAM -> R.string.website_blocker_category_scam
    WebsiteBlockerCategoryIds.SOCIAL -> R.string.website_blocker_category_social
    else -> R.string.website_blocker_category_social
}

fun categoryDescriptionRes(id: String): Int = when (id) {
    WebsiteBlockerCategoryIds.GAMBLING -> R.string.website_blocker_category_gambling_desc
    WebsiteBlockerCategoryIds.MALWARE -> R.string.website_blocker_category_malware_desc
    WebsiteBlockerCategoryIds.PIRACY -> R.string.website_blocker_category_piracy_desc
    WebsiteBlockerCategoryIds.PORN -> R.string.website_blocker_category_porn_desc
    WebsiteBlockerCategoryIds.SCAM -> R.string.website_blocker_category_scam_desc
    WebsiteBlockerCategoryIds.SOCIAL -> R.string.website_blocker_category_social_desc
    else -> R.string.website_blocker_category_social_desc
}

private fun categoryIcon(id: String): ImageVector = when (id) {
    WebsiteBlockerCategoryIds.GAMBLING -> Icons.Filled.Casino
    WebsiteBlockerCategoryIds.MALWARE -> Icons.Filled.BugReport
    WebsiteBlockerCategoryIds.PIRACY -> Icons.Filled.Copyright
    WebsiteBlockerCategoryIds.PORN -> Icons.Filled.NoAdultContent
    WebsiteBlockerCategoryIds.SCAM -> Icons.Filled.GppBad
    WebsiteBlockerCategoryIds.SOCIAL -> Icons.Filled.Groups
    else -> Icons.Filled.Language
}

private fun compactCount(value: Long): String =
    CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT).format(value)

@Composable
fun WebsiteBlockerScreen(
    state: WebsiteBlockerUiState,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onMasterToggle: (Boolean) -> Unit,
    onAdditionalWebsitesClick: () -> Unit,
    onItemToggle: (WebsiteBlockerCategory, Boolean) -> Unit,
    onDeleteSelected: () -> Unit,
    onApplyChanges: () -> Unit,
    onRefreshClick: () -> Unit,
    onCheckUpdateActive: () -> Unit,
    onCheckUpdateAll: () -> Unit,
    onForceUpdateActive: () -> Unit,
    onForceUpdateAll: () -> Unit,
    onRecompile: () -> Unit,
    onItemCheckUpdate: (WebsiteBlockerCategory) -> Unit,
    onItemForceUpdate: (WebsiteBlockerCategory) -> Unit,
    onItemRemove: (WebsiteBlockerCategory) -> Unit,
    onItemCopyName: (WebsiteBlockerCategory) -> Unit,
    onItemCopyLink: (WebsiteBlockerCategory) -> Unit,
    onItemShareLink: (WebsiteBlockerCategory) -> Unit,
    onSelectionCheckUpdate: () -> Unit,
    onSelectionForceUpdate: () -> Unit,
    onSelectionRemove: () -> Unit,
    onSelectionCopyName: () -> Unit,
    onSelectionCopyLink: () -> Unit,
    onSelectionShareLink: () -> Unit
) {
    val colors = LocalClintColors.current
    val categoryTitles = state.categories.associate { it.id to stringResource(categoryTitleRes(it.id)) }
    fun titleOf(category: WebsiteBlockerCategory): String = categoryTitles[category.id] ?: category.id
    val displayed = filterAndSortCategories(state.categories, state.searchQuery, state.categoryFilter, state.sortKey, state.sortOrder) { titleOf(it) }
    val locked = state.isCompileRunning || state.isDownloadRunning
    val showApplyCard = !state.isInSelectionMode && state.isConfigurationDirty() && !locked
    val showDeleteFab = state.isInSelectionMode && state.selectedKeys.isNotEmpty()
    val enabledCount = state.categories.count { it.isEnabled }

    fun handleBack() {
        when {
            state.isSearchMode -> { state.isSearchMode = false; state.searchQuery = "" }
            state.isInSelectionMode -> state.exitSelectionMode()
            else -> onExit()
        }
    }

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                WebsiteBlockerToolbar(
                    state = state,
                    onBack = ::handleBack,
                    onSelectAll = { state.selectAll(displayed.map { it.id }) },
                    onInvertSelection = { state.invertSelection(displayed.map { it.id }) },
                    onRefreshClick = onRefreshClick,
                    onCheckUpdateActive = onCheckUpdateActive,
                    onCheckUpdateAll = onCheckUpdateAll,
                    onForceUpdateActive = onForceUpdateActive,
                    onForceUpdateAll = onForceUpdateAll,
                    onRecompile = onRecompile,
                    onSelectionCheckUpdate = onSelectionCheckUpdate,
                    onSelectionForceUpdate = onSelectionForceUpdate,
                    onSelectionRemove = onSelectionRemove,
                    onSelectionCopyName = onSelectionCopyName,
                    onSelectionCopyLink = onSelectionCopyLink,
                    onSelectionShareLink = onSelectionShareLink
                )
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }
        ) { topInset ->
            Box(Modifier.fillMaxSize()) {
                AdaptiveWidthContainer(maxContentWidth) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 320.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp + topInset, end = 16.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!state.isSearchMode && !state.isInSelectionMode) {
                            item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                                WebsiteBlockerHeroCard(
                                    masterEnabled = state.masterEnabled,
                                    working = locked,
                                    activeCategories = state.compiledEnabledIds.size,
                                    domainCount = state.compiled?.domainCount ?: 0L,
                                    additionalWebsites = state.additionalWebsitesCount,
                                    onToggle = onMasterToggle
                                )
                            }
                        }
                        if (showApplyCard) {
                            item(key = "apply", span = { GridItemSpan(maxLineSpan) }) {
                                PendingChangesCard(onApply = onApplyChanges, modifier = Modifier.animateItem())
                            }
                        }
                        state.bannerText?.let { message ->
                            item(key = "banner", span = { GridItemSpan(maxLineSpan) }) {
                                ErrorBannerCard(message, Modifier.animateItem())
                            }
                        }
                        if (!state.isSearchMode) {
                            item(key = "additional_websites", span = { GridItemSpan(maxLineSpan) }) {
                                AdditionalWebsitesCard(
                                    count = state.additionalWebsitesCount,
                                    masterEnabled = state.masterEnabled,
                                    interactionLocked = locked || state.isInSelectionMode,
                                    onClick = onAdditionalWebsitesClick
                                )
                            }
                        }
                        item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                            CategoryFilterBar(
                                selected = state.categoryFilter,
                                allCount = state.categories.size,
                                onCount = enabledCount,
                                offCount = state.categories.size - enabledCount,
                                onSelect = { state.categoryFilter = it }
                            )
                        }
                        if (displayed.isEmpty()) {
                            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    stringResource(R.string.website_blocker_empty_filtered),
                                    color = colors.secondaryText,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                                )
                            }
                        }
                        items(displayed, key = { it.id }) { category ->
                            WebsiteBlockerCategoryCard(
                                category = category,
                                title = titleOf(category),
                                isSelected = category.id in state.selectedKeys,
                                isDownloading = category.id == state.downloadProgress?.categoryId,
                                masterEnabled = state.masterEnabled,
                                interactionLocked = locked,
                                isInSelectionMode = state.isInSelectionMode,
                                onClick = {
                                    if (state.isInSelectionMode) state.toggleSelection(category.id) else onItemToggle(category, !category.isEnabled)
                                },
                                onLongClick = { state.enterSelectionWith(category.id) },
                                onCheckUpdate = { onItemCheckUpdate(category) },
                                onForceUpdate = { onItemForceUpdate(category) },
                                onRemove = { onItemRemove(category) },
                                onCopyName = { onItemCopyName(category) },
                                onCopyLink = { onItemCopyLink(category) },
                                onShareLink = { onItemShareLink(category) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                if (showDeleteFab) {
                    DeleteSelectionFab(onClick = onDeleteSelected)
                }
            }
        }
    }
}

@Composable
private fun WebsiteBlockerHeroCard(
    masterEnabled: Boolean,
    working: Boolean,
    activeCategories: Int,
    domainCount: Long,
    additionalWebsites: Int,
    onToggle: (Boolean) -> Unit
) {
    val colors = LocalClintColors.current
    val base = if (masterEnabled) colors.primary else lerp(colors.primary, Color.Gray, 0.7f)
    val start = lerp(base, Color.Black, 0.32f)
    val end = lerp(base, Color.Black, 0.66f)
    val deep = lerp(base, Color.Black, 0.45f)
    val statusText = when {
        working -> stringResource(R.string.website_blocker_status_working)
        !masterEnabled -> stringResource(R.string.website_blocker_hero_off)
        domainCount > 0L -> stringResource(R.string.website_blocker_status_active, domainCount)
        else -> stringResource(R.string.website_blocker_hero_empty)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(start, end)))
    ) {
        Icon(
            Icons.Filled.Shield,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 36.dp, y = (-26).dp)
                .size(170.dp)
                .rotate(-14f)
                .alpha(0.10f)
        )
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(
                stringResource(R.string.website_blocker_title),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                statusText,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat(activeCategories.toString(), stringResource(R.string.website_blocker_stat_categories), Modifier.weight(1f))
                HeroStat(compactCount(domainCount), stringResource(R.string.website_blocker_compile_result_label_domains), Modifier.weight(1f))
                HeroStat(additionalWebsites.toString(), stringResource(R.string.website_blocker_stat_websites), Modifier.weight(1f))
            }
            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .toggleable(value = masterEnabled, enabled = !working, role = Role.Switch, onValueChange = onToggle)
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = deep, modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.website_blocker_master_switch_title),
                    color = deep,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                ClintSwitch(checked = masterEnabled)
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            label,
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun PendingChangesCard(onApply: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Row(
        modifier
            .fillMaxWidth()
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(20.dp), lerp(colors.cardBackground, colors.primary, 0.16f))
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.PendingActions, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.website_blocker_pending_title), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.website_blocker_pending_message),
                color = colors.secondaryText,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Text(
            stringResource(R.string.website_blocker_pending_action),
            color = colors.onPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.primary)
                .clickable(role = Role.Button, onClick = onApply)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ErrorBannerCard(message: String, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.colorErrorContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = colors.colorError, modifier = Modifier.size(20.dp))
        Text(message, color = colors.colorOnErrorContainer, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun AdditionalWebsitesCard(
    count: Int,
    masterEnabled: Boolean,
    interactionLocked: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (masterEnabled) 1f else 0.38f)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(20.dp), colors.cardBackground)
            .clickable(enabled = masterEnabled && !interactionLocked, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIconTile(Icons.Filled.Language, highlighted = count > 0)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(stringResource(R.string.additional_websites_title), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.additional_websites_summary, count),
                color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)
            )
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CategoryFilterBar(
    selected: WebsiteBlockerFilter,
    allCount: Int,
    onCount: Int,
    offCount: Int,
    onSelect: (WebsiteBlockerFilter) -> Unit
) {
    val colors = LocalClintColors.current
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(
            stringResource(R.string.website_blocker_section_categories),
            color = colors.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterPill(stringResource(R.string.website_blocker_filter_all), allCount, selected == WebsiteBlockerFilter.ALL) { onSelect(WebsiteBlockerFilter.ALL) }
            FilterPill(stringResource(R.string.website_blocker_filter_on), onCount, selected == WebsiteBlockerFilter.ON) { onSelect(WebsiteBlockerFilter.ON) }
            FilterPill(stringResource(R.string.website_blocker_filter_off), offCount, selected == WebsiteBlockerFilter.OFF) { onSelect(WebsiteBlockerFilter.OFF) }
        }
    }
}

@Composable
private fun FilterPill(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .then(if (selected) Modifier.clip(CircleShape).background(colors.primary) else Modifier.glassCard(GlassSurface.SETTINGS_CARDS, CircleShape, colors.cardBackground))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) colors.onPrimary else colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(
            count.toString(),
            color = if (selected) colors.onPrimary.copy(alpha = 0.8f) else colors.secondaryText,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 7.dp)
        )
    }
}

@Composable
private fun CategoryIconTile(icon: ImageVector, highlighted: Boolean) {
    val colors = LocalClintColors.current
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) colors.primary.copy(alpha = 0.18f) else colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (highlighted) colors.primary else colors.iconTint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun WebsiteBlockerToolbar(
    state: WebsiteBlockerUiState,
    onBack: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onRefreshClick: () -> Unit,
    onCheckUpdateActive: () -> Unit,
    onCheckUpdateAll: () -> Unit,
    onForceUpdateActive: () -> Unit,
    onForceUpdateAll: () -> Unit,
    onRecompile: () -> Unit,
    onSelectionCheckUpdate: () -> Unit,
    onSelectionForceUpdate: () -> Unit,
    onSelectionRemove: () -> Unit,
    onSelectionCopyName: () -> Unit,
    onSelectionCopyLink: () -> Unit,
    onSelectionShareLink: () -> Unit
) {
    val colors = LocalClintColors.current
    val showToolbarIcons = !state.isInSelectionMode && !state.isSearchMode
    var selectionItemOptionsMenuOpen by remember { mutableStateOf(false) }

    GlassTopBar(colors.surface, elevation = 4.dp) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    if (state.isInSelectionMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(if (state.isInSelectionMode) R.string.history_cancel_selection_desc else R.string.back),
                    tint = colors.onSurface
                )
            }

            if (state.isSearchMode) {
                ClintSearchField(
                    query = state.searchQuery,
                    onQueryChange = { state.searchQuery = it },
                    hint = stringResource(R.string.website_blocker_search_hint),
                    onClose = { state.isSearchMode = false; state.searchQuery = "" }
                )
            } else {
                Text(
                    text = if (state.isInSelectionMode) stringResource(R.string.history_selected_count, state.selectedKeys.size) else stringResource(R.string.website_blocker_title),
                    color = colors.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
            }

            if (showToolbarIcons) {
                IconButton(onClick = { state.isSearchMode = true }) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.history_search), tint = colors.iconTint)
                }
                IconButton(onClick = onRefreshClick) {
                    Icon(Icons.Filled.Update, contentDescription = stringResource(R.string.filter_list_check_update_all), tint = colors.iconTint)
                }
                Box {
                    IconButton(onClick = { state.sortMenuOpen = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.history_sort), tint = colors.iconTint)
                    }
                    SortMenu(
                        expanded = state.sortMenuOpen,
                        onDismiss = { state.sortMenuOpen = false },
                        sortKey = state.sortKey, sortOrder = state.sortOrder,
                        onSortByTitle = { state.sortKey = ListSortKey.TITLE; state.sortOrder = ListSortOrder.ASCENDING },
                        onSortByDateAdded = { state.sortKey = ListSortKey.DATE_ADDED; state.sortOrder = ListSortOrder.DESCENDING },
                        onSortAscending = { state.sortOrder = ListSortOrder.ASCENDING },
                        onSortDescending = { state.sortOrder = ListSortOrder.DESCENDING }
                    )
                }
                Box {
                    IconButton(onClick = { state.actionsMenuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.history_more_options), tint = colors.iconTint)
                    }
                    WebsiteBlockerActionsMenu(
                        expanded = state.actionsMenuOpen,
                        onDismiss = { state.actionsMenuOpen = false },
                        onCheckUpdateActive = onCheckUpdateActive,
                        onCheckUpdateAll = onCheckUpdateAll,
                        onForceUpdateActive = onForceUpdateActive,
                        onForceUpdateAll = onForceUpdateAll,
                        onRecompile = onRecompile
                    )
                }
            }
            if (state.isInSelectionMode) {
                Box {
                    IconButton(onClick = { state.selectionOptionsMenuOpen = true }) {
                        Icon(Icons.Filled.Checklist, contentDescription = stringResource(R.string.history_more_options), tint = colors.iconTint)
                    }
                    SelectionOptionsMenu(
                        expanded = state.selectionOptionsMenuOpen,
                        onDismiss = { state.selectionOptionsMenuOpen = false },
                        onSelectAll = onSelectAll, onInvertSelection = onInvertSelection,
                        onDeselectAll = { state.deselectAll() }
                    )
                }
                if (state.selectedKeys.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { selectionItemOptionsMenuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.history_more_options), tint = colors.iconTint)
                        }
                        FilterListItemOptionsMenu(
                            expanded = selectionItemOptionsMenuOpen,
                            isLocal = false,
                            onDismiss = { selectionItemOptionsMenuOpen = false },
                            onCheckUpdate = onSelectionCheckUpdate,
                            onForceUpdate = onSelectionForceUpdate,
                            onRemove = onSelectionRemove,
                            onCopyName = onSelectionCopyName,
                            onCopyLink = onSelectionCopyLink,
                            onShareLink = onSelectionShareLink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebsiteBlockerCategoryCard(
    category: WebsiteBlockerCategory,
    title: String,
    isSelected: Boolean,
    isDownloading: Boolean,
    masterEnabled: Boolean,
    interactionLocked: Boolean,
    isInSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCheckUpdate: () -> Unit,
    onForceUpdate: () -> Unit,
    onRemove: () -> Unit,
    onCopyName: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
    modifier: Modifier = Modifier
) {
    var optionsMenuOpen by remember { mutableStateOf(false) }
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val cardColor = if (isSelected) lerp(colors.cardBackground, colors.primary, 0.22f) else colors.cardBackground
    val cardAlpha = when {
        !masterEnabled -> 0.38f
        isDownloading -> 0.6f
        else -> 1f
    }
    val statusText = when {
        isDownloading -> stringResource(R.string.filter_list_status_downloading)
        category.isDownloaded -> stringResource(
            R.string.website_blocker_status_downloaded_with_domains,
            compactCount(category.domainCount),
            formatFileSize(category.fileSizeBytes),
            DateFormat.getMediumDateFormat(context).format(Date(category.downloadedAt))
        )
        else -> stringResource(R.string.filter_list_status_not_downloaded)
    }

    Row(
        modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(20.dp), cardColor)
            .glassSelection(GlassSurface.SETTINGS_CARDS, isSelected)
            .combinedClickable(enabled = masterEnabled && !interactionLocked, onClick = onClick, onLongClick = onLongClick)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIconTile(categoryIcon(category.id), highlighted = category.isEnabled)
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(categoryDescriptionRes(category.id)),
                color = colors.secondaryText, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                statusText,
                color = if (category.isDownloaded) colors.primary else colors.secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (isInSelectionMode) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (isSelected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
                }
            }
        } else {
            ClintSwitch(checked = category.isEnabled)
            Box {
                IconButton(onClick = { optionsMenuOpen = true }, enabled = masterEnabled && !interactionLocked) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.history_more_options), tint = colors.iconTint)
                }
                FilterListItemOptionsMenu(
                    expanded = optionsMenuOpen,
                    isLocal = false,
                    onDismiss = { optionsMenuOpen = false },
                    onCheckUpdate = onCheckUpdate,
                    onForceUpdate = onForceUpdate,
                    onRemove = onRemove,
                    onCopyName = onCopyName,
                    onCopyLink = onCopyLink,
                    onShareLink = onShareLink
                )
            }
        }
    }
}

@Composable
private fun BoxScope.DeleteSelectionFab(onClick: () -> Unit) {
    val colors = LocalClintColors.current
    FloatingActionButton(
        onClick = onClick,
        containerColor = colors.buttonBackground, contentColor = colors.buttonIconTint,
        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 24.dp, end = 20.dp)
    ) {
        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
    }
}
