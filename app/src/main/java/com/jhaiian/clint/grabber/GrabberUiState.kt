package com.jhaiian.clint.grabber

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.downloads.LibraryViewMode
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ListSortOrder

internal enum class GrabberSortKey { FOUND, NAME, SIZE }

internal enum class GrabberPreviewKind { IMAGE, VIDEO, AUDIO, SUBTITLE }

@Stable
internal class GrabberUiState {
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var depth by mutableIntStateOf(GrabberPrefs.MIN_DEPTH)
    var enabledTypes by mutableStateOf<Set<GrabberFileType>>(emptySet())
    var customExtensions by mutableStateOf("")
    var showFullNames by mutableStateOf(false)
    var links by mutableStateOf<List<GrabberLink>>(emptyList())
    var scanning by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var pagesScanned by mutableIntStateOf(0)
    var pagesTotal by mutableIntStateOf(0)
    var selected by mutableStateOf<Set<String>>(emptySet())
    val sizes = mutableStateMapOf<String, Long>()
    var isSearchMode by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var sortKey by mutableStateOf(GrabberSortKey.FOUND)
    var sortOrder by mutableStateOf(ListSortOrder.ASCENDING)
    var sortMenuOpen by mutableStateOf(false)
    var overflowMenuOpen by mutableStateOf(false)
    var urlDialogOpen by mutableStateOf(false)
    var customDialogOpen by mutableStateOf(false)
    var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)
    var collapsedGroups by mutableStateOf<Set<GrabberFileType>>(emptySet())
    var groupByType by mutableStateOf(true)
    var hideDownloaded by mutableStateOf(false)
    var minSizeBytes by mutableLongStateOf(0L)
    var viewMode by mutableStateOf(LibraryViewMode.LIST_SMALL)
    var pendingViewMode by mutableStateOf<LibraryViewMode?>(null)
    var viewModeDialogOpen by mutableStateOf(false)
    var sizeDialogOpen by mutableStateOf(false)
    var downloadedUrls by mutableStateOf<Set<String>>(emptySet())
    var itemSheetLink by mutableStateOf<GrabberLink?>(null)
    var viewerLink by mutableStateOf<GrabberLink?>(null)
    var textPreviewLink by mutableStateOf<GrabberLink?>(null)

    private val customSet: Set<String> by derivedStateOf {
        if (GrabberFileType.CUSTOM in enabledTypes) parseGrabberExtensions(customExtensions) else emptySet()
    }

    val counts: Map<GrabberFileType, Int> by derivedStateOf {
        val byGroup = links.groupingBy { it.groupFor(customSet) }.eachCount()
        GrabberFileType.entries.associateWith { type ->
            if (type == GrabberFileType.ALL) links.size else byGroup[type] ?: 0
        }
    }

    val groups: List<GrabberGroup> by derivedStateOf {
        val custom = customSet
        val query = searchQuery.trim()
        val showEverything = GrabberFileType.ALL in enabledTypes
        val filtered = links.filter { link ->
            val group = link.groupFor(custom)
            (showEverything || group in enabledTypes) &&
                (query.isEmpty() || link.name.contains(query, ignoreCase = true) || link.url.contains(query, ignoreCase = true)) &&
                passesFilters(link)
        }
        when {
            filtered.isEmpty() -> emptyList()
            groupByType -> filtered
                .groupBy { it.groupFor(custom) }
                .entries
                .sortedBy { GrabberFileType.GROUP_ORDER.indexOf(it.key) }
                .map { GrabberGroup(it.key, sortedWithinGroup(it.value)) }
            else -> listOf(GrabberGroup(GrabberFileType.ALL, sortedWithinGroup(filtered)))
        }
    }

    val visibleLinks: List<GrabberLink> by derivedStateOf { groups.flatMap { it.links } }

    val selectedLinks: List<GrabberLink> by derivedStateOf { visibleLinks.filter { it.url in selected } }

    val visibleBytes: Long by derivedStateOf {
        visibleLinks.sumOf { link -> sizes[link.url]?.coerceAtLeast(0L) ?: 0L }
    }

    val imageLinks: List<GrabberLink> by derivedStateOf {
        visibleLinks.filter { previewKindOf(it) == GrabberPreviewKind.IMAGE }
    }

    val hasActiveFilters: Boolean get() = hideDownloaded || minSizeBytes > 0L

    val selectedBytes: Long by derivedStateOf {
        selectedLinks.sumOf { link -> sizes[link.url]?.coerceAtLeast(0L) ?: 0L }
    }

    fun typeOf(link: GrabberLink): GrabberFileType = link.groupFor(customSet)

    fun previewKindOf(link: GrabberLink): GrabberPreviewKind? = when (typeOf(link)) {
        GrabberFileType.IMAGE -> GrabberPreviewKind.IMAGE.takeIf { GrabberThumbnails.supports(link) }
        GrabberFileType.VIDEO -> GrabberPreviewKind.VIDEO
        GrabberFileType.AUDIO -> GrabberPreviewKind.AUDIO
        GrabberFileType.SUBTITLE -> GrabberPreviewKind.SUBTITLE
        else -> null
    }

    fun beginScan() {
        links = emptyList()
        selected = emptySet()
        minSizeBytes = 0L
        sizes.clear()
        scanning = true
        failed = false
        pagesScanned = 0
        pagesTotal = 0
    }

    fun applyUpdate(update: GrabberScanUpdate) {
        links = update.links
        pagesScanned = update.pagesScanned
        pagesTotal = update.pagesTotal
        if (update.finished) {
            scanning = false
            failed = update.failed
        }
    }

    fun toggleType(type: GrabberFileType) {
        enabledTypes = if (type in enabledTypes) enabledTypes - type else enabledTypes + type
    }

    fun toggleCollapsed(type: GrabberFileType) {
        collapsedGroups = if (type in collapsedGroups) collapsedGroups - type else collapsedGroups + type
    }

    fun toggleSelected(url: String) {
        selected = if (url in selected) selected - url else selected + url
    }

    fun setSelected(urls: Collection<String>, on: Boolean) {
        selected = if (on) selected + urls else selected - urls.toSet()
    }

    fun selectAllVisible() {
        selected = selected + visibleLinks.map { it.url }
    }

    fun invertSelection() {
        val visible = visibleLinks.mapTo(HashSet()) { it.url }
        selected = (selected - visible) + (visible - selected)
    }

    fun clearSelection() {
        selected = emptySet()
    }

    fun closeSearch() {
        isSearchMode = false
        searchQuery = ""
    }

    private fun passesFilters(link: GrabberLink): Boolean {
        if (hideDownloaded && link.url in downloadedUrls) return false
        if (minSizeBytes <= 0L) return true
        val size = sizes[link.url] ?: return true
        return size >= minSizeBytes
    }

    private fun sortedWithinGroup(list: List<GrabberLink>): List<GrabberLink> {
        val sorted = when (sortKey) {
            GrabberSortKey.FOUND -> list
            GrabberSortKey.NAME -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            GrabberSortKey.SIZE -> list.sortedBy { sizes[it.url] ?: -1L }
        }
        return if (sortOrder == ListSortOrder.DESCENDING) sorted.reversed() else sorted
    }
}
