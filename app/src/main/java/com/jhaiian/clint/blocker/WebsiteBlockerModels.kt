package com.jhaiian.clint.blocker

import com.jhaiian.clint.ui.listscreen.ListSortKey
import com.jhaiian.clint.ui.listscreen.ListSortOrder

enum class WebsiteBlockerFilter {
    ALL, ON, OFF;

    fun matches(category: WebsiteBlockerCategory): Boolean = when (this) {
        ALL -> true
        ON -> category.isEnabled
        OFF -> !category.isEnabled
    }
}

fun filterAndSortCategories(
    items: List<WebsiteBlockerCategory>,
    query: String,
    filter: WebsiteBlockerFilter,
    sortKey: ListSortKey,
    sortOrder: ListSortOrder,
    titleOf: (WebsiteBlockerCategory) -> String
): List<WebsiteBlockerCategory> {
    val lower = query.trim().lowercase()
    val filtered = items.filter { filter.matches(it) && (lower.isEmpty() || titleOf(it).lowercase().contains(lower)) }
    return when (sortKey) {
        ListSortKey.TITLE -> if (sortOrder == ListSortOrder.ASCENDING)
            filtered.sortedBy { titleOf(it).lowercase() }
        else
            filtered.sortedByDescending { titleOf(it).lowercase() }

        ListSortKey.DATE_ADDED -> if (sortOrder == ListSortOrder.ASCENDING)
            filtered.sortedBy { it.downloadedAt }
        else
            filtered.sortedByDescending { it.downloadedAt }
    }
}
