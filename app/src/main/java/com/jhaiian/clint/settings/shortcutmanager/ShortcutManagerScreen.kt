package com.jhaiian.clint.settings.shortcutmanager

import com.jhaiian.clint.ui.ClintDropdownMenu
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.MobileOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.FilterChipPill
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.shortcuts.ShortcutIcon
import com.jhaiian.clint.shortcuts.ShortcutIconImage
import com.jhaiian.clint.shortcuts.ShortcutIconRenderer
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.shortcuts.customShortcutOrder
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.GlassTopBarGroup
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.glassSelection
import com.jhaiian.clint.ui.glass.liftedCard
import com.jhaiian.clint.ui.listscreen.ClintSearchField
import com.jhaiian.clint.ui.listscreen.ListFastScroller
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.listscreen.ListSortOrder
import com.jhaiian.clint.ui.listscreen.SelectionOptionsMenu
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatRelativeTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShortcutManagerScreen(
    state: ShortcutManagerUiState,
    maxContentWidth: Dp?,
    onExit: () -> Unit,
    onOpenSettings: (WebAppShortcut) -> Unit,
    onCreateShortcut: (WebAppShortcut) -> Unit,
    onDelete: (WebAppShortcut) -> Unit,
    onDuplicate: (WebAppShortcut) -> Unit,
    onDeleteSelectedClick: () -> Unit,
    onAddClick: () -> Unit,
    onSortChange: (ShortcutSortKey, ListSortOrder) -> Unit,
    onReorder: (List<String>) -> Unit,
    onRepinMissing: () -> Unit,
    onRemoveFolder: (String) -> Unit
) {
    val colors = LocalClintColors.current
    val displayed = remember(state.shortcuts, state.searchQuery, state.folderFilter, state.sortKey, state.sortOrder) {
        filterAndSortShortcuts(state.shortcuts, state.searchQuery, state.folderFilter, state.sortKey, state.sortOrder)
    }
    val listState = rememberLazyListState()
    val edgePx = with(LocalDensity.current) { 64.dp.toPx() }
    val reorder = remember(listState) { ShortcutReorderState(listState, edgePx) }
    val shown = reorder.order ?: displayed
    val latestDisplayed by rememberUpdatedState(displayed)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val reorderEnabled = state.sortKey == ShortcutSortKey.CUSTOM && !state.isInSelectionMode && state.searchQuery.isBlank()
    val fastScrollerInteractive = !state.isSearchMode && state.sortKey == ShortcutSortKey.NAME
    val folders = state.folders

    val showDeleteFab = state.isInSelectionMode && state.selectedKeys.isNotEmpty()
    val showAddFab = !state.isInSelectionMode

    fun handleBack() {
        when {
            state.isSearchMode -> state.closeSearch()
            state.isInSelectionMode -> state.exitSelectionMode()
            else -> onExit()
        }
    }

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                GlassTopBarGroup(colors.background) {
                    ShortcutManagerToolbar(
                        state = state,
                        onBack = ::handleBack,
                        onSelectAll = { state.selectAll(displayed.map { it.id }) },
                        onInvertSelection = { state.invertSelection(displayed.map { it.id }) },
                        onSortChange = onSortChange,
                        onRepinMissing = onRepinMissing,
                        onRemoveFolder = onRemoveFolder
                    )
                    HorizontalDivider(color = colors.divider, thickness = 1.dp)

                    if (folders.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "all") {
                                FilterChipPill(stringResource(R.string.shortcut_folder_all), state.shortcuts.size, null, state.folderFilter == null) {
                                    state.folderFilter = null
                                }
                            }
                            items(folders, key = { "folder:$it" }) { folder ->
                                FilterChipPill(folder, state.shortcuts.count { it.folder == folder }, Icons.Filled.Folder, state.folderFilter == folder) {
                                    state.folderFilter = folder
                                }
                            }
                        }
                    }
                }
            }
        ) { topInset ->
            val topInsetPx = with(LocalDensity.current) { topInset.toPx() }
            LaunchedEffect(reorder.draggingId) {
                if (reorder.draggingId == null) return@LaunchedEffect
                while (true) {
                    withFrameNanos { }
                    val step = reorder.edgeScrollStep(topInsetPx)
                    if (step != 0f) {
                        listState.scrollBy(step)
                        reorder.drag(0f)
                    }
                }
            }
            Box(Modifier.fillMaxSize()) {
                if (shown.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (state.shortcuts.isEmpty()) R.string.shortcut_manager_empty else R.string.shortcut_manager_no_results
                        ),
                        color = colors.secondaryText,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(top = topInset).padding(horizontal = 32.dp)
                    )
                } else {
                    AdaptiveWidthContainer(maxContentWidth) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + if (folders.isEmpty()) 16.dp else 4.dp, bottom = if (showDeleteFab || showAddFab) 80.dp else 0.dp)
                        ) {
                            items(shown, key = { it.id }) { shortcut ->
                                val dragging = reorder.draggingId == shortcut.id
                                ShortcutCard(
                                    shortcut = shortcut,
                                    iconRevision = state.iconRevision,
                                    isSelected = shortcut.id in state.selectedKeys,
                                    isInSelectionMode = state.isInSelectionMode,
                                    pinned = if (state.pinSupported) shortcut.id in state.pinnedIds else null,
                                    showFolder = state.folderFilter == null,
                                    dragging = dragging,
                                    dragHandle = if (reorderEnabled) {
                                        Modifier.pointerInput(shortcut.id) {
                                            detectDragGestures(
                                                onDragStart = { reorder.start(shortcut.id, latestDisplayed) },
                                                onDragEnd = { reorder.end()?.let(latestOnReorder) },
                                                onDragCancel = { reorder.end() },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    reorder.drag(amount.y)
                                                }
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = if (dragging) {
                                        Modifier.zIndex(1f).graphicsLayer { translationY = reorder.translationOf(shortcut.id) }
                                    } else {
                                        Modifier.animateItem()
                                    },
                                    onClick = { if (state.isInSelectionMode) state.toggleSelection(shortcut.id) },
                                    onLongClick = {
                                        state.enterSelectionWith(shortcut.id)
                                    },
                                    onOpenSettings = { onOpenSettings(shortcut) },
                                    onCreateShortcut = { onCreateShortcut(shortcut) },
                                    onDuplicate = { onDuplicate(shortcut) },
                                    onMoveToFolder = { state.moveToFolderIds = listOf(shortcut.id) },
                                    onDelete = { onDelete(shortcut) }
                                )
                            }
                            item { Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)) }
                        }
                        ListFastScroller(
                            listState = listState,
                            itemCount = shown.size,
                            isInteractive = fastScrollerInteractive,
                            sectionLetterAt = { index -> sectionLetterForShortcut(shown[index]) },
                            modifier = Modifier.fillMaxSize().padding(top = topInset)
                        )
                    }
                }

                if (showDeleteFab) {
                    FloatingActionButton(
                        onClick = onDeleteSelectedClick,
                        containerColor = colors.buttonBackground,
                        contentColor = colors.buttonIconTint,
                        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 24.dp, end = 20.dp)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.shortcut_manager_delete_selected_desc))
                    }
                }

                if (showAddFab) {
                    FloatingActionButton(
                        onClick = onAddClick,
                        containerColor = colors.buttonBackground,
                        contentColor = colors.buttonIconTint,
                        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 24.dp, end = 20.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.shortcut_manager_add_desc))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutManagerToolbar(
    state: ShortcutManagerUiState,
    onBack: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSortChange: (ShortcutSortKey, ListSortOrder) -> Unit,
    onRepinMissing: () -> Unit,
    onRemoveFolder: (String) -> Unit
) {
    val colors = LocalClintColors.current
    val missingCount = state.missingFromHomeScreen.size
    val folder = state.folderFilter

    GlassTopBar(colors.background) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    hint = stringResource(R.string.shortcut_manager_search_hint),
                    onClose = { state.closeSearch() }
                )
            } else {
                Text(
                    text = if (state.isInSelectionMode) {
                        stringResource(R.string.history_selected_count, state.selectedCount)
                    } else {
                        stringResource(R.string.shortcut_manager_title)
                    },
                    color = colors.onSurface,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
            }
            if (!state.isInSelectionMode && !state.isSearchMode) {
                IconButton(onClick = { state.isSearchMode = true }) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.history_search), tint = colors.iconTint)
                }
                Box {
                    IconButton(onClick = { state.sortMenuOpen = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.history_sort), tint = colors.primary)
                    }
                    ShortcutSortMenu(
                        expanded = state.sortMenuOpen,
                        onDismiss = { state.sortMenuOpen = false },
                        sortKey = state.sortKey,
                        sortOrder = state.sortOrder,
                        onSortChange = onSortChange
                    )
                }
                if (missingCount > 0 || folder != null) {
                    Box {
                        IconButton(onClick = { state.overflowMenuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.history_more_options), tint = colors.iconTint)
                        }
                        ClintDropdownMenu(
                            expanded = state.overflowMenuOpen,
                            onDismissRequest = { state.overflowMenuOpen = false }
                        ) {
                            if (missingCount > 0) {
                                ListMenuItem(
                                    Icons.AutoMirrored.Filled.AddToHomeScreen,
                                    pluralStringResource(R.plurals.shortcut_manager_repin_missing, missingCount, missingCount),
                                    checked = false
                                ) {
                                    state.overflowMenuOpen = false
                                    onRepinMissing()
                                }
                            }
                            if (folder != null) {
                                if (missingCount > 0) HorizontalDivider(color = colors.divider)
                                ListMenuItem(Icons.Filled.Edit, stringResource(R.string.shortcut_folder_rename), checked = false) {
                                    state.overflowMenuOpen = false
                                    state.renamingFolder = folder
                                }
                                HorizontalDivider(color = colors.divider)
                                ListMenuItem(Icons.Filled.FolderOff, stringResource(R.string.shortcut_folder_remove), checked = false) {
                                    state.overflowMenuOpen = false
                                    onRemoveFolder(folder)
                                }
                            }
                        }
                    }
                }
            }
            if (state.isInSelectionMode) {
                if (state.selectedKeys.isNotEmpty()) {
                    IconButton(onClick = { state.moveToFolderIds = state.selectedKeys.toList() }) {
                        Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = stringResource(R.string.shortcut_manager_move_to_folder), tint = colors.iconTint)
                    }
                }
                Box {
                    IconButton(onClick = { state.selectionOptionsMenuOpen = true }) {
                        Icon(Icons.Filled.Checklist, contentDescription = stringResource(R.string.history_more_options), tint = colors.primary)
                    }
                    SelectionOptionsMenu(
                        expanded = state.selectionOptionsMenuOpen,
                        onDismiss = { state.selectionOptionsMenuOpen = false },
                        onSelectAll = onSelectAll,
                        onInvertSelection = onInvertSelection,
                        onDeselectAll = { state.deselectAll() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutSortMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    sortKey: ShortcutSortKey,
    sortOrder: ListSortOrder,
    onSortChange: (ShortcutSortKey, ListSortOrder) -> Unit
) {
    val colors = LocalClintColors.current
    fun pick(key: ShortcutSortKey, order: ListSortOrder) {
        onDismiss()
        onSortChange(key, order)
    }
    ClintDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        ListMenuItem(Icons.Filled.SwapVert, stringResource(R.string.shortcut_manager_sort_custom), sortKey == ShortcutSortKey.CUSTOM) {
            pick(ShortcutSortKey.CUSTOM, sortOrder)
        }
        ListMenuItem(Icons.Filled.Abc, stringResource(R.string.shortcut_manager_sort_name), sortKey == ShortcutSortKey.NAME) {
            pick(ShortcutSortKey.NAME, ListSortOrder.ASCENDING)
        }
        ListMenuItem(Icons.Filled.DateRange, stringResource(R.string.shortcut_manager_sort_by_created), sortKey == ShortcutSortKey.CREATED) {
            pick(ShortcutSortKey.CREATED, ListSortOrder.DESCENDING)
        }
        ListMenuItem(Icons.Filled.History, stringResource(R.string.shortcut_manager_sort_last_opened), sortKey == ShortcutSortKey.LAST_OPENED) {
            pick(ShortcutSortKey.LAST_OPENED, ListSortOrder.DESCENDING)
        }
        if (sortKey != ShortcutSortKey.CUSTOM) {
            HorizontalDivider(color = colors.divider)
            ListMenuItem(Icons.Filled.ArrowUpward, stringResource(R.string.history_sort_ascending), sortOrder == ListSortOrder.ASCENDING) {
                pick(sortKey, ListSortOrder.ASCENDING)
            }
            ListMenuItem(Icons.Filled.ArrowDownward, stringResource(R.string.history_sort_descending), sortOrder == ListSortOrder.DESCENDING) {
                pick(sortKey, ListSortOrder.DESCENDING)
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    shortcut: WebAppShortcut,
    iconRevision: Int,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    pinned: Boolean?,
    showFolder: Boolean,
    dragging: Boolean,
    dragHandle: Modifier?,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateShortcut: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveToFolder: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalClintColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val icon by produceState<ShortcutIcon?>(initialValue = null, shortcut, iconRevision) {
        value = withContext(Dispatchers.IO) { ShortcutIconRenderer.render(context, shortcut) }
    }

    val cardColor = if (isSelected) lerp(colors.cardBackground, colors.primary, 0.22f) else colors.cardBackground
    val folder = shortcut.folder?.takeIf { showFolder }
    val notPinned = pinned == false

    SettingsSection(
        cardColor,
        modifier = modifier
            .padding(bottom = 12.dp)
            .then(if (dragging) Modifier.liftedCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(24.dp)) else Modifier),
        elevation = if (dragging) 6.dp else 0.dp,
        bottomSpacing = 0.dp
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .glassSelection(GlassSurface.SETTINGS_CARDS, isSelected)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                icon?.let { ShortcutIconImage(it, 44.dp) }
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(
                    text = shortcut.name,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = shortcut.url,
                    color = colors.secondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                CardMeta(
                    if (shortcut.openCount > 0) {
                        stringResource(
                            R.string.shortcut_manager_usage,
                            pluralStringResource(R.plurals.shortcut_manager_open_count, shortcut.openCount, shortcut.openCount),
                            stringResource(R.string.shortcut_manager_last_opened, formatRelativeTimestamp(shortcut.lastOpenedAt))
                        )
                    } else {
                        stringResource(R.string.shortcut_manager_never_opened)
                    }
                )
                if (shortcut.createdAt > 0L) {
                    CardMeta(stringResource(R.string.shortcut_manager_created, formatRelativeTimestamp(shortcut.createdAt)))
                }
                if (folder != null || notPinned) {
                    Row(
                        Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (folder != null) {
                            CardBadge(Icons.Filled.Folder, folder, colors.secondaryText, Modifier.weight(1f, fill = false))
                        }
                        if (notPinned) {
                            CardBadge(Icons.Outlined.MobileOff, stringResource(R.string.shortcut_manager_not_pinned), colors.primary)
                        }
                    }
                }
            }
            if (isInSelectionMode) {
                Spacer(Modifier.width(12.dp))
            } else {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.shortcut_manager_more_options),
                            tint = colors.iconTint
                        )
                    }
                    ClintDropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        ListMenuItem(Icons.Filled.Settings, stringResource(R.string.settings), checked = false) {
                            menuOpen = false
                            onOpenSettings()
                        }
                        HorizontalDivider(color = colors.divider)
                        ListMenuItem(Icons.AutoMirrored.Filled.AddToHomeScreen, stringResource(R.string.menu_create_shortcut), checked = false) {
                            menuOpen = false
                            onCreateShortcut()
                        }
                        HorizontalDivider(color = colors.divider)
                        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.shortcut_manager_duplicate), checked = false) {
                            menuOpen = false
                            onDuplicate()
                        }
                        HorizontalDivider(color = colors.divider)
                        ListMenuItem(Icons.AutoMirrored.Filled.DriveFileMove, stringResource(R.string.shortcut_manager_move_to_folder), checked = false) {
                            menuOpen = false
                            onMoveToFolder()
                        }
                        HorizontalDivider(color = colors.divider)
                        ListMenuItem(Icons.Filled.Delete, stringResource(R.string.action_delete), checked = false) {
                            menuOpen = false
                            onDelete()
                        }
                    }
                }
                if (dragHandle != null) {
                    Icon(
                        Icons.Filled.DragHandle,
                        contentDescription = stringResource(R.string.shortcut_manager_reorder),
                        tint = if (dragging) colors.primary else colors.iconTint,
                        modifier = Modifier
                            .size(48.dp)
                            .then(dragHandle)
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CardMeta(text: String) {
    Text(
        text = text,
        color = LocalClintColors.current.secondaryText,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun CardBadge(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

private fun filterAndSortShortcuts(
    items: List<WebAppShortcut>,
    query: String,
    folder: String?,
    sortKey: ShortcutSortKey,
    sortOrder: ListSortOrder
): List<WebAppShortcut> {
    val q = query.trim().lowercase()
    val filtered = items.filter { shortcut ->
        (folder == null || shortcut.folder == folder) &&
            (q.isEmpty() || shortcut.name.lowercase().contains(q) || shortcut.url.lowercase().contains(q))
    }
    val sorted = when (sortKey) {
        ShortcutSortKey.CUSTOM -> return filtered.sortedWith(customShortcutOrder)
        ShortcutSortKey.NAME -> filtered.sortedBy { it.name.lowercase() }
        ShortcutSortKey.CREATED -> filtered.sortedBy { it.createdAt }
        ShortcutSortKey.LAST_OPENED -> filtered.sortedBy { it.lastOpenedAt }
    }
    return if (sortOrder == ListSortOrder.DESCENDING) sorted.reversed() else sorted
}

private fun sectionLetterForShortcut(shortcut: WebAppShortcut): String {
    val first = shortcut.name.trimStart().firstOrNull() ?: return "#"
    return if (first.isLetter()) first.uppercaseChar().toString() else if (first.isDigit()) first.toString() else "#"
}
