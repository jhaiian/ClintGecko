package com.jhaiian.clint.downloads.torrent

import org.json.JSONObject
import java.io.File

data class TorrentPieceOrder(val sequential: Boolean = false, val edgesFirst: Boolean = false)

data class TorrentSource(
    val infoHash: String,
    val magnet: String,
    val hasMetadata: Boolean = false,
    val multiFile: Boolean = false,
    val fileCount: Int = 0,
    val selectedCount: Int = 0,
    val selection: String = "",
    val highFiles: String = "",
    val maximumFiles: String = "",
    val category: String = "",
    val rootName: String = "",
    val savePath: String = "",
    val reuseExisting: Boolean = false,
    val uploadedBytes: Long = 0L,
    val downloaded: Boolean = false,
    val moveTarget: String = "",
    val seeding: Boolean = false,
    val startedByUser: Boolean = false,
    val uploadedBefore: Long = 0L,
    val seededMs: Long = 0L,
    val addedTrackers: List<String> = emptyList(),
    val removedTrackers: List<String> = emptyList(),
    val pieceCount: Int = 0,
    val piecesDone: Int = 0,
    val order: TorrentPieceOrder = TorrentPieceOrder(),
    val uploadLimitBytesPerSec: Long = 0L
) {
    val isPlaced: Boolean get() = savePath.isNotEmpty()

    val root: File? get() = if (isPlaced) File(savePath, rootName) else null

    val fileChoices: Triple<String, String, String> get() = Triple(selection, highFiles, maximumFiles)

    fun withChoicesOf(live: TorrentSource?): TorrentSource {
        if (live == null) return this
        val updated = copy(
            addedTrackers = live.addedTrackers, removedTrackers = live.removedTrackers, uploadLimitBytesPerSec = live.uploadLimitBytesPerSec
        )
        return when {
            downloaded -> updated
            !live.hasMetadata -> updated.copy(order = live.order)
            else -> updated.copy(
                order = live.order, selection = live.selection, selectedCount = live.selectedCount,
                highFiles = live.highFiles, maximumFiles = live.maximumFiles
            )
        }
    }

    fun withTrackers(urls: List<String>): TorrentSource =
        copy(addedTrackers = (addedTrackers + urls).distinct(), removedTrackers = removedTrackers - urls.toSet())

    fun withoutTracker(url: String): TorrentSource =
        copy(addedTrackers = addedTrackers - url, removedTrackers = (removedTrackers + url).distinct())

    fun unplaced(): TorrentSource = copy(
        rootName = "", savePath = "", reuseExisting = false, uploadedBytes = 0L, downloaded = false, moveTarget = "", seeding = false,
        startedByUser = false, uploadedBefore = 0L, seededMs = 0L, pieceCount = 0, piecesDone = 0
    )

    fun toJson(): String = JSONObject()
        .put("infoHash", infoHash)
        .put("magnet", magnet)
        .put("hasMetadata", hasMetadata)
        .put("multiFile", multiFile)
        .put("fileCount", fileCount)
        .put("selectedCount", selectedCount)
        .put("selection", selection)
        .put("highFiles", highFiles)
        .put("maximumFiles", maximumFiles)
        .put("category", category)
        .put("rootName", rootName)
        .put("savePath", savePath)
        .put("reuseExisting", reuseExisting)
        .put("uploadedBytes", uploadedBytes)
        .put("downloaded", downloaded)
        .put("moveTarget", moveTarget)
        .put("seeding", seeding)
        .put("startedByUser", startedByUser)
        .put("uploadedBefore", uploadedBefore)
        .put("seededMs", seededMs)
        .put("addedTrackers", addedTrackers.joinToString("\n"))
        .put("removedTrackers", removedTrackers.joinToString("\n"))
        .put("pieceCount", pieceCount)
        .put("piecesDone", piecesDone)
        .put("sequential", order.sequential)
        .put("edgesFirst", order.edgesFirst)
        .put("uploadLimit", uploadLimitBytesPerSec)
        .toString()

    companion object {
        fun fromJson(json: String?): TorrentSource? {
            if (json.isNullOrBlank()) return null
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
            val infoHash = o.optString("infoHash")
            if (infoHash.isBlank()) return null
            return TorrentSource(
                infoHash = infoHash,
                magnet = o.optString("magnet"),
                hasMetadata = o.optBoolean("hasMetadata"),
                multiFile = o.optBoolean("multiFile"),
                fileCount = o.optInt("fileCount"),
                selectedCount = o.optInt("selectedCount"),
                selection = o.optString("selection"),
                highFiles = o.optString("highFiles"),
                maximumFiles = o.optString("maximumFiles"),
                category = o.optString("category"),
                rootName = o.optString("rootName"),
                savePath = o.optString("savePath"),
                reuseExisting = o.optBoolean("reuseExisting"),
                uploadedBytes = o.optLong("uploadedBytes"),
                downloaded = o.optBoolean("downloaded"),
                moveTarget = o.optString("moveTarget"),
                seeding = o.optBoolean("seeding"),
                startedByUser = o.optBoolean("startedByUser"),
                uploadedBefore = o.optLong("uploadedBefore"),
                seededMs = o.optLong("seededMs"),
                addedTrackers = o.optString("addedTrackers").lines().filter { it.isNotEmpty() },
                removedTrackers = o.optString("removedTrackers").lines().filter { it.isNotEmpty() },
                pieceCount = o.optInt("pieceCount"),
                piecesDone = o.optInt("piecesDone"),
                order = TorrentPieceOrder(sequential = o.optBoolean("sequential"), edgesFirst = o.optBoolean("edgesFirst")),
                uploadLimitBytesPerSec = o.optLong("uploadLimit")
            )
        }
    }
}

enum class TorrentStage { METADATA, CHECKING, DOWNLOADING, SEEDING }

data class TorrentLive(
    val stage: TorrentStage,
    val swarm: TorrentSwarm = TorrentSwarm(),
    val uploadBytesPerSec: Long = 0L,
    val checkedPercent: Int = 0
)

internal object TorrentSelection {

    fun encode(selected: BooleanArray): String = if (selected.all { it }) "" else ranges(selected).ifEmpty { NOTHING }

    fun ranges(selected: BooleanArray): String {
        val ranges = mutableListOf<String>()
        var index = 0
        while (index < selected.size) {
            if (!selected[index]) {
                index++
                continue
            }
            val start = index
            while (index + 1 < selected.size && selected[index + 1]) index++
            ranges += if (start == index) "$start" else "$start-$index"
            index++
        }
        return ranges.joinToString(",")
    }

    fun decode(encoded: String, size: Int): BooleanArray = if (encoded.isEmpty()) BooleanArray(size) { true } else parse(encoded, size)

    fun parse(encoded: String, size: Int): BooleanArray {
        val selected = BooleanArray(size)
        for (range in encoded.split(',')) {
            val start = range.substringBefore('-').toIntOrNull() ?: continue
            val end = range.substringAfter('-').toIntOrNull() ?: continue
            for (index in start.coerceAtLeast(0)..end.coerceAtMost(size - 1)) selected[index] = true
        }
        return selected
    }

    private const val NOTHING = "none"
}
