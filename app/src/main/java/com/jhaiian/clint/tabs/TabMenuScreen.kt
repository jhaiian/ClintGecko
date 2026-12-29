package com.jhaiian.clint.tabs

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.delegates.closeTabsWithUndo
import com.jhaiian.clint.browser.delegates.createTabGroupWithNewTab
import com.jhaiian.clint.browser.delegates.onTabGroupsChanged
import com.jhaiian.clint.browser.delegates.openNewTabInGroup
import com.jhaiian.clint.browser.delegates.saveTabs
import com.jhaiian.clint.browser.delegates.toggleTabMute
import com.jhaiian.clint.ui.glass.GlassBackdrops
import com.jhaiian.clint.ui.glass.GlassBarsScaffold
import com.jhaiian.clint.ui.glass.GlassBottomBar
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.liftedCard
import com.jhaiian.clint.ui.showClintTwoActionSnackbar
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.ui.UNDO_SNACKBAR_TIMEOUT_MS
import com.jhaiian.clint.ui.ClintDialog
import androidx.compose.foundation.clickable
import com.jhaiian.clint.ui.theme.LocalClintColors
import android.content.Intent
import androidx.preference.PreferenceManager
import com.jhaiian.clint.profiles.ProfilePickerDialog
import com.jhaiian.clint.profiles.ProfileRepository
import com.jhaiian.clint.profiles.ProfilesActivity

private val GridEdgePadding = 7.dp
private val DragRestSlop = 10.dp
private const val DraggedCardAlpha = 0.75f
private val CellPadding = 5.dp
private val CellMinWidth = 160.dp
private val ListCellMinWidth = 340.dp
private const val PREF_TAB_MENU_LIST_VIEW = "tab_menu_list_view"
private const val PREF_TAB_MENU_BUTTONS_AT_BOTTOM = "tab_menu_buttons_at_bottom"
private const val PREF_TAB_MENU_TABS_AT_BOTTOM = "tab_menu_tabs_at_bottom"
private val GroupCorner = 18.dp

private class ArrangementSnapshot(
    val order: List<String>,
    val assignments: Map<String, String?>,
    val groups: List<TabGroup>,
    val pinnedIds: Set<String>
)

private sealed class TabGroupEditorRequest {
    data class CreateWithNewTab(val isIncognito: Boolean) : TabGroupEditorRequest()
    data class CreateFromTabs(val tabIds: List<String>) : TabGroupEditorRequest()
    data class Edit(val group: TabGroup) : TabGroupEditorRequest()
}

@Composable
fun TabMenuScreen(activity: MainActivity, behind: GlassBackdrops?, onDismiss: () -> Unit) {
    GlassPage(color = LocalClintColors.current.surface, behind = behind) { TabMenuContent(activity, onDismiss) }
}

@Composable
private fun TabMenuContent(activity: MainActivity, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val density = LocalDensity.current
    val tabManager = activity.tabManager
    val uiState = remember { TabMenuUiState() }
    val tabs = remember { mutableStateListOf<TabPreview>().apply { addAll(tabManager.previews()) } }
    val groups = remember { mutableStateListOf<TabGroup>().apply { addAll(tabManager.groups) } }
    var activeTabId by remember { mutableStateOf(tabManager.activeTab?.id) }
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var showGroupBar by remember { mutableStateOf(prefs.getBoolean(TabGroupPrefs.PREF_SHOW_GROUP_BAR, true)) }
    val groupsEnabled = remember { TabGroupPrefs.isEnabled(prefs) }
    var editorRequest by remember { mutableStateOf<TabGroupEditorRequest?>(null) }
    var showMovePicker by remember { mutableStateOf(false) }
    var showRecentlyClosed by remember { mutableStateOf(false) }
    var scrollToGroupId by remember { mutableStateOf<String?>(null) }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var listView by remember { mutableStateOf(prefs.getBoolean(PREF_TAB_MENU_LIST_VIEW, false)) }
    var buttonsAtBottom by remember { mutableStateOf(prefs.getBoolean(PREF_TAB_MENU_BUTTONS_AT_BOTTOM, false)) }
    var tabsAtBottom by remember { mutableStateOf(prefs.getBoolean(PREF_TAB_MENU_TABS_AT_BOTTOM, false)) }
    val hasDuplicates by remember { derivedStateOf { duplicateTabIds(tabs, activeTabId).isNotEmpty() } }

    fun closeSearch() {
        searchActive = false
        searchQuery = ""
    }

    fun syncFromManager() {
        tabs.clear(); tabs.addAll(tabManager.previews())
        groups.clear(); groups.addAll(tabManager.groups)
        activeTabId = tabManager.activeTab?.id
        uiState.retainExisting(tabs.map { it.id })
        if (uiState.selectionMode && uiState.selectedIds.isEmpty() && tabs.isEmpty()) uiState.exitSelectionMode()
    }

    fun commitGroups(change: TabManager.() -> Unit) {
        tabManager.change()
        activity.onTabGroupsChanged()
        syncFromManager()
    }

    val focusGroupId = remember {
        val requested = activity.uiState.tabMenuFocusGroupId
        activity.uiState.tabMenuFocusGroupId = null
        if (requested != null && tabManager.group(requested)?.collapsed == true) {
            tabManager.updateGroup(requested) { it.copy(collapsed = false) }
            groups.clear(); groups.addAll(tabManager.groups)
            activity.saveTabs()
        }
        requested
    }

    LaunchedEffect(activity.uiState.tabsRevision) { syncFromManager() }

    fun openTab(tabId: String) {
        val idx = tabManager.indexOf(tabId)
        if (idx < 0) return
        activity.onTabSelected(idx)
        onDismiss()
    }

    fun closeTabs(ids: List<String>, message: String? = null) {
        if (ids.isEmpty()) return
        val closingAll = ids.toSet().containsAll(tabs.map { it.id })
        activity.closeTabsWithUndo(
            ids,
            message ?: activity.resources.getQuantityString(R.plurals.tab_menu_closed_tabs, ids.size, ids.size)
        )
        if (closingAll) { onDismiss(); return }
        syncFromManager()
    }

    fun toggleCollapsed(group: TabGroup) {
        commitGroups { updateGroup(group.id) { it.copy(collapsed = !it.collapsed) } }
    }

    fun revealGroup(groupId: String) {
        if (tabManager.group(groupId)?.collapsed == true) {
            commitGroups { updateGroup(groupId) { it.copy(collapsed = false) } }
        }
        scrollToGroupId = groupId
    }

    fun setAllCollapsed(collapsed: Boolean) {
        val groupIds = groups.map { it.id }
        commitGroups { groupIds.forEach { id -> updateGroup(id) { it.copy(collapsed = collapsed) } } }
    }

    BackHandler {
        when {
            uiState.selectionMode -> uiState.exitSelectionMode()
            searchActive -> closeSearch()
            else -> onDismiss()
        }
    }

    var showSortDialog by remember { mutableStateOf(false) }

    fun snapshotArrangement() = ArrangementSnapshot(
        order = tabManager.tabs.map { it.id },
        assignments = tabManager.tabs.associate { it.id to it.groupId },
        groups = tabManager.groups.toList(),
        pinnedIds = tabManager.tabs.filter { it.isPinned }.map { it.id }.toSet()
    )

    fun undoArrangement(previous: ArrangementSnapshot) {
        commitGroups {
            previous.groups.forEach { restoreGroup(it) }
            this.tabs.filter { it.id in previous.assignments }.forEach { it.isPinned = it.id in previous.pinnedIds }
            val currentIds = this.tabs.map { it.id }
            val currentSet = currentIds.toSet()
            val previousSet = previous.order.toSet()
            applyArrangement(previous.order.filter { it in currentSet } + currentIds.filter { it !in previousSet }, previous.assignments)
        }
    }

    fun showUndoSnackbar(message: String, previous: ArrangementSnapshot) {
        activity.showClintSnackbar(
            message = message,
            actionLabel = activity.getString(R.string.action_undo),
            timeoutMs = UNDO_SNACKBAR_TIMEOUT_MS
        ) { undoArrangement(previous) }
    }

    fun showMoveUndo(message: Int, previous: ArrangementSnapshot) {
        val changed = tabManager.tabs.map { it.id } != previous.order ||
            tabManager.tabs.any { it.groupId != previous.assignments[it.id] }
        if (changed) showUndoSnackbar(activity.getString(message), previous)
    }

    fun sortTabsWithUndo(mode: TabSortMode) {
        val previous = snapshotArrangement()
        commitGroups { sortTabs(mode) }
        showUndoSnackbar(activity.getString(R.string.tab_menu_tabs_sorted), previous)
    }

    fun groupBySiteWithUndo() {
        val previous = snapshotArrangement()
        var created = 0
        commitGroups { created = groupBySite() }
        if (created > 0) {
            showUndoSnackbar(activity.resources.getQuantityString(R.plurals.tab_menu_grouped_by_site, created, created), previous)
        } else {
            activity.showClintSnackbar(message = activity.getString(R.string.tab_menu_nothing_to_group))
        }
    }

    if (showSortDialog) {
        ClintDialog(
            title = stringResource(R.string.tab_menu_sort_tabs),
            onDismiss = { showSortDialog = false }
        ) {
            listOf(
                TabSortMode.LAST_USED to R.string.tab_sort_last_used,
                TabSortMode.SITE to R.string.tab_sort_site,
                TabSortMode.TITLE to R.string.tab_sort_title
            ).forEach { (mode, label) ->
                Text(
                    stringResource(label),
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSortDialog = false; sortTabsWithUndo(mode) }
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                )
            }
        }
    }

    var showProfilePicker by remember { mutableStateOf(false) }
    if (showProfilePicker) {
        ProfilePickerDialog(
            profiles = remember { ProfileRepository.all(activity) },
            onPick = { id -> showProfilePicker = false; activity.onSwitchProfile(id); onDismiss() },
            selectedId = activity.tabManager.activeProfileId,
            onManage = {
                showProfilePicker = false
                activity.startActivity(Intent(activity, ProfilesActivity::class.java))
                onDismiss()
            },
            onDismiss = { showProfilePicker = false }
        )
    }

    if (showRecentlyClosed) {
        RecentlyClosedSheet(activity, onDismiss = { showRecentlyClosed = false }, onReopened = onDismiss)
    }

    editorRequest?.let { request ->
        val usedColors = groups.map { it.color }
        val initialName = when (request) {
            is TabGroupEditorRequest.Edit -> request.group.name
            is TabGroupEditorRequest.CreateFromTabs -> remember(request) {
                suggestGroupName(request.tabIds.mapNotNull { id -> tabs.firstOrNull { it.id == id }?.url?.takeIf { url -> url.isNotEmpty() } })
            }
            is TabGroupEditorRequest.CreateWithNewTab -> ""
        }
        val initialColor = when (request) {
            is TabGroupEditorRequest.Edit -> request.group.color
            else -> TabGroupColor.next(usedColors)
        }
        TabGroupEditorDialog(
            title = stringResource(if (request is TabGroupEditorRequest.Edit) R.string.tab_group_edit_title else R.string.tab_group_new),
            positiveLabel = stringResource(if (request is TabGroupEditorRequest.Edit) R.string.action_save else R.string.tab_group_create),
            initialName = initialName,
            initialColor = initialColor,
            onDismiss = { editorRequest = null },
            onConfirm = { name, color ->
                editorRequest = null
                when (request) {
                    is TabGroupEditorRequest.Edit -> commitGroups { updateGroup(request.group.id) { it.copy(name = name, color = color) } }
                    is TabGroupEditorRequest.CreateFromTabs -> {
                        var createdId: String? = null
                        commitGroups { createdId = createGroup(name, color, request.tabIds)?.id }
                        uiState.exitSelectionMode()
                        createdId?.let { scrollToGroupId = it }
                    }
                    is TabGroupEditorRequest.CreateWithNewTab -> {
                        activity.createTabGroupWithNewTab(name, color, request.isIncognito)
                        onDismiss()
                    }
                }
            }
        )
    }

    if (showMovePicker) {
        val selected = uiState.selectedIds.toList()
        val selectedModes = tabs.filter { it.id in selected }.map { it.isIncognito }.toSet()
        val candidates = visibleGroups(tabs, groups).filter { it.isIncognito in selectedModes }
        TabGroupPickerDialog(
            groups = candidates,
            counts = tabs.groupingBy { it.groupId ?: "" }.eachCount(),
            onPick = { groupId ->
                showMovePicker = false
                commitGroups { addToGroup(selected, groupId) }
                uiState.exitSelectionMode()
                scrollToGroupId = groupId
            },
            onNewGroup = {
                showMovePicker = false
                editorRequest = TabGroupEditorRequest.CreateFromTabs(selected)
            },
            onDismiss = { showMovePicker = false }
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))) {
        val columns = ((maxWidth - GridEdgePadding * 2) / if (listView) ListCellMinWidth else CellMinWidth).toInt().coerceAtLeast(1)
        val initialIndex = remember {
            val renderList = buildRenderList(tabs, groups, columns, reversed = tabsAtBottom)
            val activeGroupId = tabs.firstOrNull { it.id == activeTabId }?.groupId
            val focusIndex = focusGroupId?.let { id -> renderList.indexOfFirst { it.key == groupHeaderKey(id) } } ?: -1
            val activeIndex = renderList.indexOfFirst { it is TabMenuItem.Tab && it.preview.id == activeTabId }
            val activeGroupIndex = activeGroupId?.let { id -> renderList.indexOfFirst { it.key == groupHeaderKey(id) } } ?: -1
            when {
                focusIndex >= 0 -> focusIndex
                activeIndex >= 0 -> activeIndex
                else -> activeGroupIndex.coerceAtLeast(0)
            }
        }
        val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = initialIndex)
        val dragState = remember(gridState) { TabDragState(gridState) }
        val renderList by remember(columns, tabsAtBottom) {
            derivedStateOf {
                val query = searchQuery.trim()
                buildRenderList(
                    if (query.isEmpty()) tabs.toList() else tabs.filter { it.matchesQuery(query) },
                    groups,
                    columns,
                    forceCollapsed = dragState.draggingGroupId != null,
                    forceExpanded = query.isNotEmpty(),
                    reversed = tabsAtBottom
                )
            }
        }
        val searching = searchQuery.isNotBlank()
        val dragAllowed = !uiState.selectionMode && !searching
        val draggingPreview = dragState.draggingId?.let { id -> tabs.find { it.id == id } }
        val collapsedGroupIds = groups.filter { it.collapsed }.map { it.id }.toSet()
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val contentPaddingPx = with(density) { GridEdgePadding.toPx() }
        val restSlopPx = with(density) { DragRestSlop.toPx() }
        SideEffect {
            dragState.collapsedGroupIds = collapsedGroupIds
            dragState.columns = columns
            dragState.isRtl = isRtl
            dragState.contentPadding = contentPaddingPx
            dragState.restSlop = restSlopPx
            dragState.canMergeWith = { targetId ->
                val dragged = tabs.find { it.id == dragState.draggingId }
                val target = tabs.find { it.id == targetId }
                groupsEnabled && dragged != null && target != null && canMergeTabs(dragged, target)
            }
        }
        val shownGroups = visibleGroups(tabs, groups)
        val groupCounts = tabs.groupingBy { it.groupId ?: "" }.eachCount()
        val activeGroupId = tabs.firstOrNull { it.id == activeTabId }?.groupId

        LaunchedEffect(scrollToGroupId, renderList.size) {
            val target = scrollToGroupId ?: return@LaunchedEffect
            val index = renderList.indexOfFirst { it.key == groupHeaderKey(target) }
            if (index >= 0) gridState.animateScrollToItem(index)
            scrollToGroupId = null
        }

        val haptic = LocalHapticFeedback.current

        fun orderedTarget(): DropTarget? = dragState.hoverTarget?.let { if (tabsAtBottom) it.flipped() else it }

        fun onDragMoved() {
            val draggedId = dragState.draggingId ?: return
            val arranged = arrangeTabDrag(tabs, groups, draggedId, orderedTarget() ?: return, tabsAtBottom) ?: return
            if (arranged.map { it.id to it.groupId } != tabs.map { it.id to it.groupId }) {
                tabs.clear()
                tabs.addAll(arranged)
            }
        }

        fun commitDrag() {
            dragState.settleReorder()
            onDragMoved()
            val draggedId = dragState.draggingId
            val drop = dragState.hoverTarget
            dragState.end()
            if (draggedId == null) return
            val dragged = tabs.find { it.id == draggedId }
            val mergeTarget = (drop as? DropTarget.MergeWith)?.let { merge -> tabs.find { it.id == merge.tabId } }
                ?.takeIf { groupsEnabled && dragged != null && canMergeTabs(dragged, it) }
            val dropGroupId = (drop as? DropTarget.IntoGroup)?.groupId ?: mergeTarget?.groupId
            val previous = snapshotArrangement()
            val orderedIds = tabs.map { it.id }
            val assignments = tabs.associate { it.id to it.groupId }
            var createdGroupId: String? = null
            commitGroups {
                applyArrangement(orderedIds, assignments)
                if (dropGroupId != null) {
                    addToGroup(listOf(draggedId), dropGroupId)
                } else if (mergeTarget != null && dragged != null) {
                    createdGroupId = createGroup(
                        suggestGroupName(listOf(mergeTarget.url, dragged.url).filter { it.isNotEmpty() }),
                        TabGroupColor.next(groups.map { it.color }),
                        listOf(mergeTarget.id, draggedId)
                    )?.id
                }
            }
            val newGroupId = createdGroupId
            if (newGroupId != null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scrollToGroupId = newGroupId
                activity.showClintTwoActionSnackbar(
                    message = activity.getString(R.string.tab_group_created_message),
                    actionLabel = activity.getString(R.string.action_undo),
                    onAction = { undoArrangement(previous) },
                    secondaryActionLabel = activity.getString(R.string.action_edit),
                    onSecondaryAction = { tabManager.group(newGroupId)?.let { editorRequest = TabGroupEditorRequest.Edit(it) } }
                )
            } else {
                if (dropGroupId != null && tabManager.group(dropGroupId)?.collapsed == true) {
                    scrollToGroupId = dropGroupId
                }
                val joinedGroup = dropGroupId != null && previous.assignments[draggedId] != dropGroupId
                showMoveUndo(if (joinedGroup) R.string.tab_moved_to_group_message else R.string.tab_moved_message, previous)
            }
        }

        fun onGroupDragMoved() {
            val groupId = dragState.draggingGroupId ?: return
            val arranged = arrangeGroupDrag(tabs, groups, groupId, orderedTarget() ?: return, tabsAtBottom) ?: return
            if (arranged.map { it.id } != tabs.map { it.id }) {
                tabs.clear()
                tabs.addAll(arranged)
            }
        }

        fun commitGroupDrag() {
            val groupId = dragState.draggingGroupId
            dragState.end()
            if (groupId == null) return
            val previous = snapshotArrangement()
            val orderedIds = tabs.map { it.id }
            val assignments = tabs.associate { it.id to it.groupId }
            commitGroups { applyArrangement(orderedIds, assignments) }
            showMoveUndo(R.string.tab_group_moved_message, previous)
            scrollToGroupId = groupId
        }

        LaunchedEffect(dragState.draggingGroupId) {
            val groupId = dragState.draggingGroupId ?: return@LaunchedEffect
            val index = renderList.indexOfFirst { it.key == groupHeaderKey(groupId) }
            if (index < 0) return@LaunchedEffect
            gridState.scrollToItem(index)
            val info = gridState.layoutInfo.visibleItemsInfo.find { it.key == groupHeaderKey(groupId) } ?: return@LaunchedEffect
            gridState.scrollBy(info.offset.y - dragState.originOffset.y)
            dragState.drag(Offset.Zero)
        }

        val autoScrollEdgePx = with(density) { 72.dp.toPx() }
        val autoScrollMaxStepPx = with(density) { 20.dp.toPx() }
        LaunchedEffect(dragState.active) {
            if (!dragState.active) return@LaunchedEffect
            while (dragState.active) {
                withFrameNanos { }
                val step = dragState.autoScrollStep(autoScrollEdgePx, autoScrollMaxStepPx)
                val scrolled = step != 0f && gridState.scrollBy(step) != 0f
                if (scrolled || dragState.hoverTarget is DropTarget.Pending) {
                    dragState.drag(Offset.Zero)
                    if (dragState.draggingGroupId != null) onGroupDragMoved() else onDragMoved()
                }
            }
        }

        LaunchedEffect(dragState.hoverTarget) {
            val target = dragState.hoverTarget ?: return@LaunchedEffect
            if (dragState.active && target !is DropTarget.BesideTab && target !is DropTarget.Pending) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        fun cancelDrag() {
            dragState.end()
            syncFromManager()
        }

        val topBar: @Composable () -> Unit = {
            TabMenuTopBar(
                tabCount = tabs.size,
                selectionMode = uiState.selectionMode,
                selectedCount = uiState.selectedIds.size,
                groupsEnabled = groupsEnabled,
                hasGroups = shownGroups.isNotEmpty(),
                allGroupsCollapsed = shownGroups.isNotEmpty() && shownGroups.all { it.collapsed },
                showGroupBar = showGroupBar,
                searchActive = searchActive,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onOpenSearch = { searchActive = true },
                onCloseSearch = { closeSearch() },
                listView = listView,
                onToggleListView = {
                    listView = !listView
                    prefs.edit().putBoolean(PREF_TAB_MENU_LIST_VIEW, listView).apply()
                },
                onCloseDuplicates = if (hasDuplicates) ({
                    val ids = duplicateTabIds(tabs, activeTabId)
                    closeTabs(ids, activity.resources.getQuantityString(R.plurals.tab_menu_closed_duplicates, ids.size, ids.size))
                }) else null,
                onSortTabs = if (tabs.size >= 2) ({ showSortDialog = true }) else null,
                onGroupBySite = if (groupsEnabled) ({ groupBySiteWithUndo() }) else null,
                onRecentlyClosed = { showRecentlyClosed = true },
                onToggleSelectionMode = { uiState.selectionMode = true },
                onSelectAll = { uiState.selectAll(tabs.map { it.id }) },
                onInvertSelection = { uiState.invertSelection(tabs.map { it.id }) },
                onDeleteSelected = { closeTabs(uiState.selectedIds.toList()); uiState.exitSelectionMode() },
                onNewTab = { activity.onNewTab(); onDismiss() },
                onNewIncognitoTab = { activity.onNewIncognitoTab(); onDismiss() },
                onNewTabGroup = { editorRequest = TabGroupEditorRequest.CreateWithNewTab(false) },
                onToggleGroupBar = {
                    showGroupBar = !showGroupBar
                    prefs.edit().putBoolean(TabGroupPrefs.PREF_SHOW_GROUP_BAR, showGroupBar).apply()
                },
                onCollapseAllGroups = { setAllCollapsed(true) },
                onExpandAllGroups = { setAllCollapsed(false) },
                onNewProfileTab = {
                    if (ProfileRepository.all(activity).isEmpty()) {
                        activity.startActivity(Intent(activity, ProfilesActivity::class.java))
                        onDismiss()
                    } else {
                        showProfilePicker = true
                    }
                },
                onCloseAllTabs = { closeTabs(tabs.filter { !it.isPinned }.map { it.id }) },
                buttonsAtBottom = buttonsAtBottom,
                onToggleButtonsAtBottom = {
                    buttonsAtBottom = !buttonsAtBottom
                    prefs.edit().putBoolean(PREF_TAB_MENU_BUTTONS_AT_BOTTOM, buttonsAtBottom).apply()
                },
                tabsAtBottom = tabsAtBottom,
                onToggleTabsAtBottom = {
                    tabsAtBottom = !tabsAtBottom
                    prefs.edit().putBoolean(PREF_TAB_MENU_TABS_AT_BOTTOM, tabsAtBottom).apply()
                }
            )
        }

        val newTabButtons: @Composable () -> Unit = {
            Row(
                Modifier.fillMaxWidth().padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = if (buttonsAtBottom) 4.dp else 0.dp,
                    bottom = if (buttonsAtBottom) 4.dp else 10.dp
                )
            ) {
                NewTabButton(
                    text = stringResource(R.string.new_tab),
                    iconRes = Icons.Filled.Add,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    onClick = { activity.onNewTab(); onDismiss() }
                )
                NewTabButton(
                    text = stringResource(R.string.new_incognito_tab),
                    iconRes = Icons.Filled.VisibilityOff,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                    onClick = { activity.onNewIncognitoTab(); onDismiss() }
                )
            }
        }

        val groupChips: @Composable () -> Unit = {
            TabGroupChipsRow(
                groups = shownGroups,
                counts = groupCounts,
                activeGroupId = activeGroupId,
                hoverTarget = dragState.hoverTarget,
                onChipClick = { revealGroup(it.id) },
                onNewGroup = { editorRequest = TabGroupEditorRequest.CreateWithNewTab(false) },
                onChipBounds = { id, bounds -> if (bounds == null) dragState.chipBounds.remove(id) else dragState.chipBounds[id] = bounds },
                modifier = Modifier.padding(top = if (buttonsAtBottom) 6.dp else 0.dp, bottom = 6.dp)
            )
        }

        val quickActions: @Composable ColumnScope.() -> Unit = {
            AnimatedVisibility(
                visible = !uiState.selectionMode && !searchActive,
                enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.85f)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
            ) {
                Column {
                    if (buttonsAtBottom) {
                        if (groupsEnabled) groupChips()
                        newTabButtons()
                    } else {
                        newTabButtons()
                        if (groupsEnabled) groupChips()
                    }
                }
            }
        }

        GlassBarsScaffold(
            topBar = {
                GlassTopBar(colors.surface) {
                    if (buttonsAtBottom) {
                        Spacer(Modifier.fillMaxWidth())
                    } else {
                        Column {
                            topBar()
                            quickActions()
                        }
                    }
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = uiState.selectionMode,
                    enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.85f)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
                ) {
                    val selectedIds = uiState.selectedIds.toList()
                    TabSelectionActionBar(
                        hasSelection = selectedIds.isNotEmpty(),
                        canUngroup = tabs.any { it.id in selectedIds && it.groupId != null },
                        groupsEnabled = groupsEnabled,
                        onGroup = { editorRequest = TabGroupEditorRequest.CreateFromTabs(selectedIds) },
                        onMove = { showMovePicker = true },
                        onUngroup = {
                            commitGroups { removeFromGroup(selectedIds) }
                            uiState.exitSelectionMode()
                        },
                        onClose = {
                            closeTabs(selectedIds)
                            uiState.exitSelectionMode()
                        }
                    )
                }
                if (buttonsAtBottom) {
                    GlassBottomBar(colors.surface) {
                        Column {
                            quickActions()
                            topBar()
                        }
                    }
                } else {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        ) { insets ->
            val topInset = insets.calculateTopPadding()
            val bottomInset = insets.calculateBottomPadding()
            val contentTopPx = with(density) { (GridEdgePadding + topInset).toPx() }
            SideEffect {
                dragState.topInset = with(density) { topInset.toPx() }
                dragState.bottomInset = with(density) { bottomInset.toPx() }
            }
            Box(Modifier.fillMaxSize().onGloballyPositioned { dragState.gridOriginInRoot = it.positionInRoot() }) {
                if (tabs.isEmpty()) {
                    Text(
                        stringResource(R.string.no_tabs),
                        color = colors.secondaryText,
                        modifier = Modifier.align(Alignment.Center).padding(insets)
                    )
                } else if (renderList.isEmpty()) {
                    Text(
                        stringResource(R.string.tab_menu_search_no_results),
                        color = colors.secondaryText,
                        modifier = Modifier.align(Alignment.Center).padding(insets).padding(horizontal = 24.dp)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = GridEdgePadding,
                            top = GridEdgePadding + topInset,
                            end = GridEdgePadding,
                            bottom = GridEdgePadding + bottomInset
                        ),
                        verticalArrangement = if (tabsAtBottom) Arrangement.Bottom else Arrangement.Top
                    ) {
                        items(
                            items = renderList,
                            key = { it.key },
                            span = { item -> if (item.fullSpan) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                            contentType = { it::class }
                        ) { item ->
                            AnimatedGridItem {
                                when (item) {
                                    is TabMenuItem.SectionHeader -> TabMenuSectionHeader(
                                        isIncognitoSection = item.isIncognitoSection,
                                        modifier = Modifier.padding(horizontal = CellPadding)
                                    )
                                    is TabMenuItem.GroupHeader -> {
                                        val group = item.group
                                        val groupTabIds = item.tabs.map { it.id }
                                        val isDraggingGroup = dragState.draggingGroupId == group.id
                                        val pinnableContainer = LocalPinnableContainer.current
                                        DisposableEffect(isDraggingGroup) {
                                            val pinHandle = if (isDraggingGroup) pinnableContainer?.pin() else null
                                            onDispose { pinHandle?.release() }
                                        }
                                        val headerAlpha by animateFloatAsState(if (isDraggingGroup) 0.25f else 1f, label = "groupGhostAlpha")
                                        TabGroupHeader(
                                            group = group,
                                            tabs = item.tabs,
                                            containsActive = groupTabIds.contains(activeTabId),
                                            highlighted = dragState.draggingId != null && (dragState.hoverTarget as? DropTarget.IntoGroup)?.groupId == group.id,
                                            selectionMode = uiState.selectionMode,
                                            allSelected = groupTabIds.isNotEmpty() && groupTabIds.all { uiState.selectedIds.contains(it) },
                                            onToggleCollapsed = { toggleCollapsed(group) },
                                            onLongPress = { uiState.setSelected(groupTabIds, true) },
                                            onToggleSelection = {
                                                uiState.setSelected(groupTabIds, !groupTabIds.all { uiState.selectedIds.contains(it) })
                                            },
                                            onNewTab = { activity.openNewTabInGroup(group.id); onDismiss() },
                                            onEdit = { editorRequest = TabGroupEditorRequest.Edit(group) },
                                            onSelectTabs = { uiState.setSelected(groupTabIds, true) },
                                            onUngroup = { commitGroups { ungroup(group.id) } },
                                            onCloseGroup = {
                                                closeTabs(
                                                    groupTabIds,
                                                    activity.getString(R.string.tab_group_closed_message, group.name.ifBlank { activity.getString(R.string.tab_group_untitled) })
                                                )
                                            },
                                            modifier = Modifier
                                                .padding(top = 6.dp, bottom = if (group.collapsed) 6.dp else 0.dp)
                                                .alpha(headerAlpha),
                                            dragHandleModifier = if (searching) null else Modifier
                                                .onGloballyPositioned { dragState.handleOrigins[groupHeaderKey(group.id)] = it.positionInRoot() }
                                                .pointerInput(group.id) {
                                                    var ownsDrag = false
                                                    detectDragGestures(
                                                        onDragStart = { offset -> ownsDrag = dragState.startGroup(group.id, offset) },
                                                        onDrag = { change, amount ->
                                                            change.consume()
                                                            if (ownsDrag) {
                                                                dragState.drag(amount)
                                                                onGroupDragMoved()
                                                            }
                                                        },
                                                        onDragEnd = { if (ownsDrag) commitGroupDrag() },
                                                        onDragCancel = { if (ownsDrag) cancelDrag() }
                                                    )
                                                },
                                            longPressDragModifier = if (dragAllowed) {
                                                val groupId = group.id
                                                Modifier.longPressDrag(
                                                    dragState = dragState,
                                                    haptic = haptic,
                                                    originKey = groupCardOriginKey(groupId),
                                                    isLifted = { dragState.draggingGroupId == groupId },
                                                    onLift = { offset -> dragState.startGroup(groupId, offset, groupCardOriginKey(groupId)) },
                                                    onMove = { onGroupDragMoved() },
                                                    onDrop = { commitGroupDrag() },
                                                    onLongPress = { uiState.setSelected(tabs.filter { it.groupId == groupId }.map { it.id }, true) },
                                                    onCancel = { cancelDrag() }
                                                )
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                    is TabMenuItem.GroupFiller -> Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(tabGroupTint(item.group.color, colors.isLight))
                                            .padding(CellPadding)
                                    ) {
                                        Spacer(if (listView) Modifier.fillMaxWidth().height(TabListRowHeight) else Modifier.fillMaxWidth().aspectRatio(0.76f))
                                    }
                                    is TabMenuItem.RowGap -> Spacer(Modifier.fillMaxWidth())
                                    is TabMenuItem.GroupFooter -> Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp)
                                            .height(10.dp)
                                            .background(
                                                tabGroupTint(item.group.color, colors.isLight),
                                                RoundedCornerShape(bottomStart = GroupCorner, bottomEnd = GroupCorner)
                                            )
                                    )
                                    is TabMenuItem.Tab -> {
                                        val preview = item.preview
                                        val isDragging = dragState.draggingId == preview.id
                                        val pinnableContainer = LocalPinnableContainer.current
                                        DisposableEffect(isDragging) {
                                            val pinHandle = if (isDragging) pinnableContainer?.pin() else null
                                            onDispose { pinHandle?.release() }
                                        }
                                        val ghostAlpha by animateFloatAsState(if (isDragging) 0.25f else 1f, label = "ghostAlpha")
                                        val mergeHighlighted = draggingPreview != null &&
                                            (dragState.hoverTarget as? DropTarget.MergeWith)?.tabId == preview.id &&
                                            canMergeTabs(draggingPreview, preview)
                                        val handleModifier = Modifier
                                            .onGloballyPositioned { dragState.handleOrigins[preview.id] = it.positionInRoot() }
                                            .pointerInput(preview.id) {
                                                var ownsDrag = false
                                                detectDragGestures(
                                                    onDragStart = { offset -> ownsDrag = dragState.start(preview.id, offset) },
                                                    onDrag = { change, amount ->
                                                        change.consume()
                                                        if (ownsDrag) {
                                                            dragState.drag(amount)
                                                            onDragMoved()
                                                        }
                                                    },
                                                    onDragEnd = { if (ownsDrag) commitDrag() },
                                                    onDragCancel = { if (ownsDrag) cancelDrag() }
                                                )
                                            }
                                        val cardDragModifier = if (dragAllowed) {
                                            val tabId = preview.id
                                            Modifier.longPressDrag(
                                                dragState = dragState,
                                                haptic = haptic,
                                                originKey = tabCardOriginKey(tabId),
                                                isLifted = { dragState.draggingId == tabId },
                                                onLift = { offset -> dragState.start(tabId, offset, tabCardOriginKey(tabId)) },
                                                onMove = { onDragMoved() },
                                                onDrop = { commitDrag() },
                                                onLongPress = { uiState.selectRangeTo(tabId, shownTabIds(renderList)) },
                                                onCancel = { cancelDrag() }
                                            )
                                        } else {
                                            null
                                        }
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .then(item.group?.let { Modifier.background(tabGroupTint(it.color, colors.isLight)) } ?: Modifier)
                                                .padding(CellPadding)
                                        ) {
                                            SwipeToCloseContainer(
                                                enabled = !uiState.selectionMode && !dragState.active,
                                                onClose = { closeTabs(listOf(preview.id)) }
                                            ) {
                                                if (listView) {
                                                    TabMenuListRow(
                                                        preview = preview,
                                                        isActive = preview.id == activeTabId,
                                                        selectionMode = uiState.selectionMode,
                                                        selected = uiState.selectedIds.contains(preview.id),
                                                        dragHandleModifier = handleModifier,
                                                        onOpen = { openTab(preview.id) },
                                                        onLongPress = { uiState.selectRangeTo(preview.id, shownTabIds(renderList)) },
                                                        onToggleSelect = { uiState.toggleSelected(preview.id) },
                                                        onClose = { closeTabs(listOf(preview.id)) },
                                                        onToggleMute = { activity.toggleTabMute(preview.id) },
                                                        onTogglePin = { commitGroups { setPinned(listOf(preview.id), !preview.isPinned) } },
                                                        mergeHighlighted = mergeHighlighted,
                                                        showDragHandle = !searching,
                                                        longPressDragModifier = cardDragModifier,
                                                        modifier = Modifier.alpha(ghostAlpha)
                                                    )
                                                } else {
                                                    val thumbnail by produceState(TabThumbnailCache.peek(preview.id), preview.id) {
                                                        if (value == null) value = withContext(Dispatchers.IO) { TabThumbnailCache.get(activity, preview.id) }
                                                    }
                                                    TabMenuCard(
                                                        preview = preview,
                                                        isActive = preview.id == activeTabId,
                                                        thumbnail = thumbnail,
                                                        selectionMode = uiState.selectionMode,
                                                        selected = uiState.selectedIds.contains(preview.id),
                                                        dragHandleModifier = handleModifier,
                                                        onOpen = { openTab(preview.id) },
                                                        onLongPress = { uiState.selectRangeTo(preview.id, shownTabIds(renderList)) },
                                                        onToggleSelect = { uiState.toggleSelected(preview.id) },
                                                        onClose = { closeTabs(listOf(preview.id)) },
                                                        onToggleMute = { activity.toggleTabMute(preview.id) },
                                                        onTogglePin = { commitGroups { setPinned(listOf(preview.id), !preview.isPinned) } },
                                                        mergeHighlighted = mergeHighlighted,
                                                        showDragHandle = !searching,
                                                        longPressDragModifier = cardDragModifier,
                                                        modifier = Modifier.alpha(ghostAlpha)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val draggedPreview = draggingPreview
                    if (draggedPreview != null) {
                        val offsetX = with(density) { (dragState.originOffset.x + dragState.dragOffset.x + contentPaddingPx).toDp() }
                        val offsetY = with(density) { (dragState.originOffset.y + dragState.dragOffset.y + contentTopPx).toDp() }
                        val cardWidth = with(density) { dragState.originSize.width.toDp() }
                        val cardHeight = with(density) { dragState.originSize.height.toDp() }
                        val liftScale by animateFloatAsState(1.06f, animationSpec = spring(dampingRatio = 0.5f), label = "dragLiftScale")
                        Box(
                            Modifier
                                .align(AbsoluteAlignment.TopLeft)
                                .absoluteOffset(x = offsetX, y = offsetY)
                                .size(cardWidth, cardHeight)
                                .padding(CellPadding)
                                .graphicsLayer { scaleX = liftScale; scaleY = liftScale; alpha = DraggedCardAlpha }
                                .zIndex(10f)
                                .liftedCard(GlassSurface.LIST_CARDS, RoundedCornerShape(if (listView) 14.dp else 16.dp), elevation = 12.dp)
                        ) {
                            if (listView) {
                                TabMenuListRow(
                                    preview = draggedPreview,
                                    isActive = draggedPreview.id == activeTabId,
                                    selectionMode = false,
                                    selected = false,
                                    dragHandleModifier = Modifier,
                                    onOpen = {},
                                    onLongPress = {},
                                    onToggleSelect = {},
                                    onClose = {}
                                )
                            } else {
                                val thumbnail by produceState(TabThumbnailCache.peek(draggedPreview.id), draggedPreview.id) {
                                    if (value == null) value = withContext(Dispatchers.IO) { TabThumbnailCache.get(activity, draggedPreview.id) }
                                }
                                TabMenuCard(
                                    preview = draggedPreview,
                                    isActive = draggedPreview.id == activeTabId,
                                    thumbnail = thumbnail,
                                    selectionMode = false,
                                    selected = false,
                                    dragHandleModifier = Modifier,
                                    onOpen = {},
                                    onLongPress = {},
                                    onToggleSelect = {},
                                    onClose = {}
                                )
                            }
                        }
                    }

                    TabDragHint(
                        dragState = dragState,
                        gridState = gridState,
                        cellPadding = CellPadding,
                        cornerRadius = if (listView) 14.dp else 16.dp
                    )

                    val draggedGroup = dragState.draggingGroupId?.let { id -> groups.find { it.id == id } }
                    if (draggedGroup != null) {
                        val members = tabs.filter { it.groupId == draggedGroup.id }
                        val offsetX = with(density) { (dragState.originOffset.x + dragState.dragOffset.x + contentPaddingPx).toDp() }
                        val offsetY = with(density) { (dragState.originOffset.y + dragState.dragOffset.y + contentTopPx).toDp() }
                        val headerWidth = with(density) { dragState.originSize.width.toDp() }
                        val liftScale by animateFloatAsState(1.03f, animationSpec = spring(dampingRatio = 0.5f), label = "groupDragLiftScale")
                        Box(
                            Modifier
                                .align(AbsoluteAlignment.TopLeft)
                                .absoluteOffset(x = offsetX, y = offsetY)
                                .width(headerWidth)
                                .padding(vertical = 6.dp)
                                .graphicsLayer { scaleX = liftScale; scaleY = liftScale }
                                .zIndex(10f)
                                .shadow(12.dp, RoundedCornerShape(18.dp))
                        ) {
                            TabGroupHeader(
                                group = draggedGroup.copy(collapsed = true),
                                tabs = members,
                                containsActive = members.any { it.id == activeTabId },
                                highlighted = false,
                                selectionMode = false,
                                allSelected = false,
                                onToggleCollapsed = {},
                                onLongPress = {},
                                onToggleSelection = {},
                                onNewTab = {},
                                onEdit = {},
                                onSelectTabs = {},
                                onUngroup = {},
                                onCloseGroup = {},
                                dragHandleModifier = Modifier
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LazyGridItemScope.AnimatedGridItem(content: @Composable () -> Unit) {
    Box(
        Modifier.animateItem(
            fadeInSpec = tween(220),
            placementSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
            fadeOutSpec = tween(150)
        )
    ) {
        content()
    }
}
