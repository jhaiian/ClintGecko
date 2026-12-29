package com.jhaiian.clint.tabs

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items

internal sealed class TabMenuItem {
    abstract val key: String
    open val fullSpan: Boolean = false

    data class SectionHeader(val isIncognitoSection: Boolean) : TabMenuItem() {
        override val key: String get() = "section:$isIncognitoSection"
        override val fullSpan: Boolean get() = true
    }

    data class GroupHeader(val group: TabGroup, val tabs: List<TabPreview>) : TabMenuItem() {
        override val key: String get() = groupHeaderKey(group.id)
        override val fullSpan: Boolean get() = true
    }

    data class Tab(val preview: TabPreview, val group: TabGroup?) : TabMenuItem() {
        override val key: String get() = tabItemKey(preview.id)
    }

    data class GroupFiller(val group: TabGroup, val slot: Int) : TabMenuItem() {
        override val key: String get() = groupFillerKey(group.id, slot)
    }

    data class GroupFooter(val group: TabGroup) : TabMenuItem() {
        override val key: String get() = groupFooterKey(group.id)
        override val fullSpan: Boolean get() = true
    }

    data class RowGap(override val key: String) : TabMenuItem()
}

internal fun <T> padPartialRow(items: List<T>, columns: Int, partialRowFirst: Boolean, filler: (Int) -> T): List<T> {
    val remainder = items.size % columns
    if (remainder == 0) return items
    val fillers = List(columns - remainder, filler)
    return if (partialRowFirst) items.take(remainder) + fillers + items.drop(remainder) else items + fillers
}

internal fun buildRenderList(
    tabs: List<TabPreview>,
    groups: List<TabGroup>,
    columns: Int,
    forceCollapsed: Boolean = false,
    forceExpanded: Boolean = false,
    reversed: Boolean = false
): List<TabMenuItem> {
    val hasBothSections = tabs.any { !it.isIncognito } && tabs.any { it.isIncognito }
    val groupsById = groups.associateBy { it.id }
    val result = mutableListOf<TabMenuItem>()
    for (incognitoSection in if (reversed) listOf(true, false) else listOf(false, true)) {
        val sectionTabs = tabs.filter { it.isIncognito == incognitoSection }.let { if (reversed) it.asReversed() else it }
        if (sectionTabs.isEmpty()) continue
        if (hasBothSections) result.add(TabMenuItem.SectionHeader(incognitoSection))
        val emitted = mutableSetOf<String>()
        val membersByGroup = sectionTabs.groupBy { it.groupId }
        val looseRun = mutableListOf<TabMenuItem>()
        var runIndex = 0
        fun flushLooseRun() {
            if (looseRun.isEmpty()) return
            val run = runIndex++
            result.addAll(
                if (reversed) {
                    padPartialRow(looseRun.toList(), columns, partialRowFirst = true) { slot ->
                        TabMenuItem.RowGap("gap:$incognitoSection:$run:$slot")
                    }
                } else {
                    looseRun
                }
            )
            looseRun.clear()
        }
        sectionTabs.forEach { preview ->
            val group = preview.groupId?.let { groupsById[it] }?.takeIf { it.isIncognito == incognitoSection }
            if (group == null) {
                looseRun.add(TabMenuItem.Tab(preview, null))
            } else if (emitted.add(group.id)) {
                flushLooseRun()
                val members = membersByGroup[group.id].orEmpty()
                val collapsed = forceCollapsed || (group.collapsed && !forceExpanded)
                result.add(TabMenuItem.GroupHeader(if (collapsed != group.collapsed) group.copy(collapsed = collapsed) else group, members))
                if (!collapsed) {
                    result.addAll(
                        padPartialRow(members.map { TabMenuItem.Tab(it, group) }, columns, partialRowFirst = reversed) { slot ->
                            TabMenuItem.GroupFiller(group, slot)
                        }
                    )
                    result.add(TabMenuItem.GroupFooter(group))
                }
            }
        }
        flushLooseRun()
    }
    return result
}

internal fun shownTabIds(items: List<TabMenuItem>): List<String> = items.flatMap { item ->
    when {
        item is TabMenuItem.Tab -> listOf(item.preview.id)
        item is TabMenuItem.GroupHeader && item.group.collapsed -> item.tabs.map { it.id }
        else -> emptyList()
    }
}

internal fun visibleGroups(tabs: List<TabPreview>, groups: List<TabGroup>): List<TabGroup> {
    val used = tabs.mapNotNull { it.groupId }.toSet()
    return groups.filter { it.id in used }.sortedBy { if (it.isIncognito) 1 else 0 }
}

internal fun TabPreview.matchesQuery(query: String): Boolean =
    title.contains(query, ignoreCase = true) || url.contains(query, ignoreCase = true)

internal fun normalizedTabUrl(url: String): String = url.substringBefore('#').trimEnd('/')

internal fun duplicateTabIds(tabs: List<TabPreview>, activeTabId: String?): List<String> =
    tabs.filter { normalizedTabUrl(it.url).isNotEmpty() }
        .groupBy { Triple(it.isIncognito, it.profileId, normalizedTabUrl(it.url)) }
        .values
        .filter { it.size > 1 }
        .flatMap { copies ->
            val keeper = copies.firstOrNull { it.id == activeTabId } ?: copies.firstOrNull { it.isPinned } ?: copies.first()
            copies.filter { it.id != keeper.id && !it.isPinned }.map { it.id }
        }

internal fun canMergeTabs(dragged: TabPreview, target: TabPreview): Boolean =
    dragged.id != target.id && dragged.isIncognito == target.isIncognito &&
        (target.groupId == null || target.groupId != dragged.groupId)

internal fun endDropIndex(others: List<TabPreview>, incognito: Boolean, tabsAtBottom: Boolean): Int =
    if (tabsAtBottom) others.indexOfFirst { it.isIncognito == incognito }.coerceAtLeast(0)
    else others.indexOfLast { it.isIncognito == incognito } + 1

internal fun arrangeTabDrag(
    tabs: List<TabPreview>,
    groups: List<TabGroup>,
    draggedId: String,
    hover: DropTarget,
    tabsAtBottom: Boolean
): List<TabPreview>? {
    val dragged = tabs.find { it.id == draggedId } ?: return null
    val others = tabs.filter { it.id != draggedId }
    var targetGroupId: String? = null
    val insertAt = when (hover) {
        DropTarget.End -> endDropIndex(others, dragged.isIncognito, tabsAtBottom)
        is DropTarget.BesideGroup -> {
            if (groups.none { it.id == hover.groupId && it.isIncognito == dragged.isIncognito }) return null
            if (hover.after) (others.indexOfLast { it.groupId == hover.groupId }.takeIf { it >= 0 } ?: return null) + 1
            else others.indexOfFirst { it.groupId == hover.groupId }.takeIf { it >= 0 } ?: return null
        }
        is DropTarget.BesideTab -> {
            val target = others.find { it.id == hover.tabId } ?: return null
            if (target.isIncognito != dragged.isIncognito) return null
            targetGroupId = target.groupId
            others.indexOf(target) + if (hover.after) 1 else 0
        }
        else -> return null
    }
    return others.toMutableList().apply { add(insertAt.coerceIn(0, size), dragged.copy(groupId = targetGroupId)) }
}

internal fun arrangeGroupDrag(
    tabs: List<TabPreview>,
    groups: List<TabGroup>,
    groupId: String,
    hover: DropTarget,
    tabsAtBottom: Boolean
): List<TabPreview>? {
    val group = groups.find { it.id == groupId } ?: return null
    val members = tabs.filter { it.groupId == groupId }
    if (members.isEmpty()) return null
    val others = tabs.filter { it.groupId != groupId }
    val insertAt = when (hover) {
        DropTarget.End -> endDropIndex(others, group.isIncognito, tabsAtBottom)
        is DropTarget.BesideGroup -> {
            val inTarget: (TabPreview) -> Boolean = { it.groupId == hover.groupId && it.isIncognito == group.isIncognito }
            if (hover.after) (others.indexOfLast(inTarget).takeIf { it >= 0 } ?: return null) + 1
            else others.indexOfFirst(inTarget).takeIf { it >= 0 } ?: return null
        }
        is DropTarget.BesideTab -> {
            val target = others.find { it.id == hover.tabId } ?: return null
            if (target.isIncognito != group.isIncognito || target.groupId != null) return null
            others.indexOf(target) + if (hover.after) 1 else 0
        }
        else -> return null
    }
    return others.toMutableList().apply { addAll(insertAt.coerceIn(0, size), members) }
}
