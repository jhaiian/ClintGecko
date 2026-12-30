package com.jhaiian.clint.downloads.torrent

import java.util.Locale

internal class TorrentTreeRow(
    val key: String,
    val name: String,
    val depth: Int,
    val isFolder: Boolean,
    val positions: List<Int>,
    val size: Long
)

internal object TorrentTree {

    private class Folder(val key: String) {
        val folders = HashMap<String, Folder>()
        val files = ArrayList<Pair<String, Int>>()
    }

    fun rows(metadata: TorrentMetadata): List<TorrentTreeRow> {
        val top = Folder("")
        metadata.files.forEachIndexed { position, file ->
            val parts = file.path.split('/')
            val parent = parts.dropLast(1).fold(top) { folder, name ->
                folder.folders.getOrPut(name) { Folder("${folder.key}$name/") }
            }
            parent.files += parts.last() to position
        }
        return rows(top, 0, metadata.files)
    }

    private fun rows(folder: Folder, depth: Int, files: List<TorrentFile>): List<TorrentTreeRow> {
        val folders = folder.folders.entries.sortedBy { sortKey(it.key) }.flatMap { (name, child) ->
            val inside = rows(child, depth + 1, files)
            val positions = inside.filterNot { it.isFolder }.flatMap { it.positions }
            listOf(TorrentTreeRow(child.key, name, depth, isFolder = true, positions, positions.sumOf { files[it].size })) + inside
        }
        val own = folder.files.sortedBy { sortKey(it.first) }.map { (name, position) ->
            TorrentTreeRow("#$position", name, depth, isFolder = false, listOf(position), files[position].size)
        }
        return folders + own
    }

    private fun sortKey(name: String): String = name.lowercase(Locale.ROOT)
}
