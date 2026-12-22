package com.jhaiian.clint.bookmarks

data class FolderTreeEntry(val folder: BookmarkFolder, val depth: Int)

// The save picker creates top-level folders. Keep the destination visible at
// the top of a long list, moving its whole subtree if it already exists.
internal fun prepareBookmarkDestination(
    tree: List<FolderTreeEntry>,
    name: String,
    create: (String) -> Long
): List<FolderTreeEntry>? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    val index = tree.indexOfFirst { it.depth == 0 && it.folder.name == trimmed }
    if (index < 0) {
        val id = create(trimmed)
        if (id == -1L) return null
        return listOf(FolderTreeEntry(BookmarkFolder(id, trimmed, null), 0)) + tree
    }
    val end = (index + 1 until tree.size).firstOrNull { tree[it].depth == 0 } ?: tree.size
    return tree.subList(index, end) + tree.take(index) + tree.drop(end)
}

fun collectDescendantIds(folders: List<BookmarkFolder>, rootIds: Set<Long>): Set<Long> {
    val byParent = folders.groupBy { it.parentId }
    val result = mutableSetOf<Long>()
    fun collect(id: Long) {
        byParent[id]?.forEach { child ->
            if (result.add(child.id)) collect(child.id)
        }
    }
    rootIds.forEach { collect(it) }
    return result
}

fun buildFolderTree(folders: List<BookmarkFolder>, excludeIds: Set<Long> = emptySet()): List<FolderTreeEntry> {
    val byParent = folders.groupBy { it.parentId }
    val result = mutableListOf<FolderTreeEntry>()
    fun visit(parentId: Long?, depth: Int) {
        val children = byParent[parentId].orEmpty().sortedBy { it.name.lowercase() }
        for (child in children) {
            if (child.id in excludeIds) continue
            result.add(FolderTreeEntry(child, depth))
            visit(child.id, depth + 1)
        }
    }
    visit(null, 0)
    return result
}

fun folderPathFor(folders: List<BookmarkFolder>, folderId: Long?): List<BookmarkFolder> {
    if (folderId == null) return emptyList()
    val byId = folders.associateBy { it.id }
    val path = mutableListOf<BookmarkFolder>()
    var current: Long? = folderId
    val guard = mutableSetOf<Long>()
    while (current != null) {
        val folder = byId[current] ?: break
        if (!guard.add(folder.id)) break
        path.add(0, folder)
        current = folder.parentId
    }
    return path
}
