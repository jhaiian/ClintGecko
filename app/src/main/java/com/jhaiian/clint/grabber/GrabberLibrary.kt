package com.jhaiian.clint.grabber

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.LibraryHeaderInset
import com.jhaiian.clint.downloads.LibraryViewMode
import com.jhaiian.clint.downloads.MorphSession
import com.jhaiian.clint.downloads.MorphTile
import com.jhaiian.clint.downloads.StaticFraction
import com.jhaiian.clint.downloads.TileFrame
import com.jhaiian.clint.downloads.TileTexts
import com.jhaiian.clint.downloads.ViewModeMorphOverlay
import com.jhaiian.clint.downloads.ViewModeMorphState
import com.jhaiian.clint.downloads.LibrarySummaryHeight
import com.jhaiian.clint.downloads.TileStyle
import com.jhaiian.clint.downloads.computeModeGeometry
import com.jhaiian.clint.downloads.exactSize
import com.jhaiian.clint.downloads.viewModePinch
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val GrabberHeaderHeight = 48.dp
private val HeaderStartInset = 20.dp
private val HeaderEndInset = 12.dp

@Composable
internal fun GrabberLibrary(
    state: GrabberUiState,
    session: GrabberSession,
    bottomPadding: Dp,
    onViewModeChange: (LibraryViewMode) -> Unit,
    onItemMenu: (GrabberLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
    val morph = remember(scope) { ViewModeMorphState<GrabberLink>(scope) }
    val groups = state.groups
    val hasHeaders = state.groupByType
    val collapsed = state.collapsedGroups
    val shown = remember(groups, collapsed, hasHeaders) {
        groups.map { if (hasHeaders && it.type in collapsed) emptyList() else it.links }
    }
    val tiles = remember(shown) { shown.flatten() }
    val sectionCounts = remember(shown) { shown.map { it.size } }
    val titleLines = if (state.showFullNames) 2 else 1
    val bottomPx = with(density) { bottomPadding.roundToPx() }
    val mode = state.viewMode
    val pending = state.pendingViewMode

    LaunchedEffect(pending) {
        if (pending == null) return@LaunchedEffect
        state.pendingViewMode = null
        if (!morph.morphTo(pending)) onViewModeChange(pending)
    }

    BoxWithConstraints(modifier.fillMaxSize().viewModePinch(morph)) {
        val viewportWidth = constraints.maxWidth
        val viewportHeight = constraints.maxHeight
        val geometries = remember(viewportWidth, viewportHeight, bottomPx, sectionCounts, hasHeaders, density, titleLines) {
            LibraryViewMode.entries.associateWith { entry ->
                computeModeGeometry(
                    entry, viewportWidth, viewportHeight, bottomPx, sectionCounts, hasHeaders, density,
                    titleLines, GrabberHeaderHeight
                )
            }
        }
        val geometry = geometries.getValue(mode)
        val style = geometry.style
        val staticFrame = remember(style) { TileFrame(style, 0, 0) }
        val sidePadding = with(density) { geometry.horizontalPadding.toDp() }

        SideEffect {
            morph.pinchEnabled = !state.viewModeDialogOpen
            morph.currentMode = { state.viewMode }
            morph.onStep = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            morph.captureSession = capture@{
                if (tiles.isEmpty()) return@capture null
                val current = geometries.getValue(state.viewMode)
                val scroll = current.scrollFromLazy(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
                scope.launch { gridState.stopScroll() }
                val anchor = current.anchorAt(scroll)
                MorphSession(
                    tiles = tiles,
                    anchorIndex = anchor,
                    anchorViewportY = (current.contentTopOf(anchor) - scroll).toFloat()
                )
            }
            morph.commit = { target ->
                val targetGeometry = geometries.getValue(target)
                val active = morph.session
                val scroll = if (active != null) targetGeometry.scrollFor(active).roundToInt() else 0
                val (index, offset) = targetGeometry.lazyPosition(scroll)
                gridState.requestScrollToItem(index, offset)
                onViewModeChange(target)
            }
        }

        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (morph.session != null) 0f else 1f }) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(geometry.columns),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = sidePadding, end = sidePadding, bottom = bottomPadding),
                horizontalArrangement = Arrangement.spacedBy(style.gridSpacing),
                verticalArrangement = Arrangement.spacedBy(style.gridSpacing)
            ) {
                item(key = "summary", span = { GridItemSpan(maxLineSpan) }) {
                    GrabberSummaryRow(state, LibraryHeaderInset - sidePadding)
                }
                groups.forEachIndexed { section, group ->
                    if (hasHeaders) {
                        item(key = "header:${group.type.id}", span = { GridItemSpan(maxLineSpan) }) {
                            GrabberSectionHeader(
                                state, group,
                                HeaderStartInset - sidePadding,
                                (HeaderEndInset - sidePadding).coerceAtLeast(0.dp)
                            )
                        }
                    }
                    items(shown[section], key = { it.url }) { link ->
                        val selected = link.url in state.selected
                        if (geometry.isGrid) {
                            GrabberTileView(
                                state = state,
                                link = link,
                                session = session,
                                selected = selected,
                                from = staticFrame,
                                to = null,
                                fraction = StaticFraction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(style.artCorner))
                                    .tileClicks(state, link, selected, onItemMenu)
                            )
                        } else {
                            Box(Modifier.exactSize(geometry.rowWidth, geometry.rowHeight)) {
                                GrabberTileView(
                                    state = state,
                                    link = link,
                                    session = session,
                                    selected = selected,
                                    from = staticFrame,
                                    to = null,
                                    fraction = StaticFraction,
                                    modifier = Modifier.fillMaxSize().tileClicks(state, link, selected, onItemMenu)
                                )
                                val moreSize = with(density) { minOf(style.trailingReserve, geometry.rowHeight.toDp()) }
                                IconButton(
                                    onClick = { onItemMenu(link) },
                                    modifier = Modifier.align(Alignment.CenterEnd).size(moreSize)
                                ) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.download_more_desc),
                                        tint = colors.iconTint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        morph.session?.let { active ->
            ViewModeMorphOverlay(
                morph = morph,
                session = active,
                geometries = geometries,
                itemKey = { it.url },
                isSelected = { it.url in state.selected },
                sectionCount = if (hasHeaders) groups.size else 0,
                summary = { GrabberSummaryRow(state, LibraryHeaderInset) },
                sectionHeader = { section -> GrabberSectionHeader(state, groups[section], HeaderStartInset, HeaderEndInset) },
                tile = { link, selected, from, to, fraction, tileModifier ->
                    GrabberTileView(
                        state = state,
                        link = link,
                        session = session,
                        selected = selected,
                        from = from,
                        to = to,
                        fraction = fraction,
                        modifier = tileModifier
                    )
                }
            )
        }
    }
}

private fun Modifier.tileClicks(
    state: GrabberUiState,
    link: GrabberLink,
    selected: Boolean,
    onItemMenu: (GrabberLink) -> Unit
): Modifier = this
    .semantics { this.selected = selected }
    .combinedClickable(onClick = { state.toggleSelected(link.url) }, onLongClick = { onItemMenu(link) })

@Composable
private fun GrabberSectionHeader(state: GrabberUiState, group: GrabberGroup, startInset: Dp, endInset: Dp) {
    GrabberGroupHeader(
        type = group.type,
        count = group.links.size,
        allSelected = group.links.all { it.url in state.selected },
        collapsed = group.type in state.collapsedGroups,
        onToggleAll = { on -> state.setSelected(group.links.map { it.url }, on) },
        onToggleCollapsed = { state.toggleCollapsed(group.type) },
        startInset = startInset,
        endInset = endInset
    )
}

@Composable
private fun GrabberSummaryRow(state: GrabberUiState, inset: Dp) {
    val colors = LocalClintColors.current
    val count = state.visibleLinks.size
    val summary = pluralStringResource(R.plurals.downloads_library_summary, count, count, formatFileSize(state.visibleBytes))
    val selectedCount = state.selectedLinks.size
    val text = if (selectedCount > 0) {
        summary + "  •  " + stringResource(R.string.grabber_selected_count, selectedCount)
    } else {
        summary
    }
    Box(
        Modifier.fillMaxWidth().height(LibrarySummaryHeight).padding(horizontal = inset),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, color = colors.secondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GrabberTileView(
    state: GrabberUiState,
    link: GrabberLink,
    session: GrabberSession,
    selected: Boolean,
    from: TileFrame,
    to: TileFrame?,
    fraction: () -> Float,
    modifier: Modifier = Modifier
) {
    val size = state.sizes[link.url]?.takeIf { it > 0L }
    val downloaded = link.url in state.downloadedUrls
    val downloadedLabel = stringResource(R.string.grabber_downloaded)
    val titleLines = if (state.showFullNames) 2 else 1
    val texts = remember(link, size, downloaded, downloadedLabel, titleLines) {
        TileTexts(
            title = link.name,
            gridSubtitle = link.host,
            listSubtitle = link.location,
            meta = size?.let(::formatFileSize).orEmpty(),
            chips = listOfNotNull(
                link.extension.takeIf { it.isNotEmpty() && it.length <= 5 }?.uppercase(),
                downloadedLabel.takeIf { downloaded }
            ),
            titleLines = titleLines
        )
    }
    MorphTile(texts, selected, from, to, fraction, modifier) { style, gridWeight ->
        GrabberArt(
            link = link,
            type = state.typeOf(link),
            selected = selected,
            size = size,
            downloaded = downloaded,
            style = style,
            gridWeight = gridWeight,
            session = session,
            referer = state.url
        )
    }
}

@Composable
private fun GrabberArt(
    link: GrabberLink,
    type: GrabberFileType,
    selected: Boolean,
    size: Long?,
    downloaded: Boolean,
    style: TileStyle,
    gridWeight: () -> Float,
    session: GrabberSession,
    referer: String
) {
    val colors = LocalClintColors.current
    val thumbnail = rememberGrabberThumbnail(session, link, referer)
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceVariant)
            .drawWithContent {
                drawContent()
                if (selected) drawRect(colors.primary, alpha = 0.4f + 0.45f * (1f - gridWeight()))
            },
        contentAlignment = Alignment.Center
    ) {
        if (thumbnail != null) {
            Image(bitmap = thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(type.icon(), contentDescription = null, tint = colors.primary, modifier = Modifier.size(style.iconSize))
                if (link.extension.isNotEmpty()) {
                    Text(
                        link.extension.uppercase(),
                        color = colors.secondaryText,
                        fontSize = (style.iconSize.value * 0.45f).coerceIn(8f, 14f).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size((style.iconSize.value * 0.9f).dp)
            )
        }
        if (size != null) {
            Text(
                text = formatFileSize(size),
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .graphicsLayer { alpha = gridWeight() }
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        if (downloaded) {
            Icon(
                Icons.Filled.DownloadDone,
                contentDescription = stringResource(R.string.grabber_downloaded),
                tint = colors.onPrimary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .graphicsLayer { alpha = gridWeight() }
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .padding(4.dp)
            )
        }
    }
}
