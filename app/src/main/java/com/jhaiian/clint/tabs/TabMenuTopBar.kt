package com.jhaiian.clint.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.TabMenuOverflowMenu
import com.jhaiian.clint.ui.TabSelectionOverflowMenu
import com.jhaiian.clint.ui.listscreen.ClintSearchField
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.profiles.WebProfiles

@Composable
internal fun TabMenuTopBar(
    tabCount: Int,
    selectionMode: Boolean,
    selectedCount: Int,
    groupsEnabled: Boolean,
    hasGroups: Boolean,
    allGroupsCollapsed: Boolean,
    showGroupBar: Boolean,
    searchActive: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    listView: Boolean,
    onToggleListView: () -> Unit,
    onCloseDuplicates: (() -> Unit)?,
    onSortTabs: (() -> Unit)?,
    onGroupBySite: (() -> Unit)?,
    onRecentlyClosed: () -> Unit,
    onToggleSelectionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onNewTabGroup: () -> Unit,
    onToggleGroupBar: () -> Unit,
    onCollapseAllGroups: () -> Unit,
    onExpandAllGroups: () -> Unit,
    onNewProfileTab: () -> Unit,
    onCloseAllTabs: () -> Unit,
    buttonsAtBottom: Boolean,
    onToggleButtonsAtBottom: () -> Unit,
    tabsAtBottom: Boolean,
    onToggleTabsAtBottom: () -> Unit
) {
    val colors = LocalClintColors.current
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(
            start = 20.dp,
            end = 8.dp,
            top = if (buttonsAtBottom) 4.dp else 8.dp,
            bottom = if (buttonsAtBottom) 8.dp else 4.dp
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (searchActive && !selectionMode) {
            ClintSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                hint = stringResource(R.string.tab_menu_search_hint),
                onClose = onCloseSearch
            )
        } else {
            AnimatedContent(
                targetState = selectionMode,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                        (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
                },
                label = "tabMenuTitle"
            ) { inSelectionMode ->
                Text(
                    if (inSelectionMode) {
                        pluralStringResource(R.plurals.tab_menu_selected_count, selectedCount, selectedCount)
                    } else if (tabCount == 0) {
                        stringResource(R.string.no_tabs)
                    } else {
                        pluralStringResource(R.plurals.tab_menu_tab_count, tabCount, tabCount)
                    },
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            if (!selectionMode) {
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.tab_menu_search_hint), tint = colors.primary)
                }
            }
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "tabMenuActions"
            ) { inSelectionMode ->
                Box {
                    IconButton(onClick = { overflowMenuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.tab_menu_overflow_desc), tint = colors.primary)
                    }
                    if (inSelectionMode) {
                        TabSelectionOverflowMenu(
                            expanded = overflowMenuExpanded,
                            onDismiss = { overflowMenuExpanded = false },
                            onSelectAll = onSelectAll,
                            onInvertSelection = onInvertSelection,
                            onDeleteSelected = onDeleteSelected
                        )
                    } else {
                        TabMenuOverflowMenu(
                            expanded = overflowMenuExpanded,
                            onDismiss = { overflowMenuExpanded = false },
                            onNewTab = onNewTab,
                            onNewIncognitoTab = onNewIncognitoTab,
                            onCloseAllTabs = onCloseAllTabs,
                            onSelectTabs = onToggleSelectionMode,
                            showProfileTab = WebProfiles.isSupported(),
                            onNewProfileTab = onNewProfileTab,
                            onNewTabGroup = if (groupsEnabled) onNewTabGroup else null,
                            showGroupBar = showGroupBar,
                            onToggleGroupBar = if (groupsEnabled) onToggleGroupBar else null,
                            onCollapseAllGroups = if (hasGroups && !allGroupsCollapsed) onCollapseAllGroups else null,
                            onExpandAllGroups = if (hasGroups && allGroupsCollapsed) onExpandAllGroups else null,
                            onCloseDuplicates = onCloseDuplicates,
                            onSortTabs = onSortTabs,
                            onGroupBySite = onGroupBySite,
                            onRecentlyClosed = onRecentlyClosed,
                            listView = listView,
                            onToggleListView = onToggleListView,
                            buttonsAtBottom = buttonsAtBottom,
                            onToggleButtonsAtBottom = onToggleButtonsAtBottom,
                            tabsAtBottom = tabsAtBottom,
                            onToggleTabsAtBottom = onToggleTabsAtBottom
                        )
                    }
                }
            }
        }
    }
}
