package com.jhaiian.clint.downloads.torrent

import com.jhaiian.clint.downloads.DownloadCategories
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.Vectors
import org.libtorrent4j.swig.add_torrent_params
import org.libtorrent4j.swig.bitfield
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.file_storage
import org.libtorrent4j.swig.libtorrent
import kotlin.math.ceil

internal class TorrentFile(val index: Int, val path: String, val size: Long, val offset: Long)

internal class TorrentAbout(
    val totalBytes: Long,
    val pieceBytes: Long,
    val createdAt: Long,
    val createdBy: String,
    val comment: String,
    val isPrivate: Boolean
)

internal fun add_torrent_params.tieredTrackers(): List<Pair<String, Int>> {
    val tiers = Vectors.int_vector2ints(tracker_tiers)
    return trackers
        .mapIndexed { index, url -> url to (tiers.getOrNull(index) ?: tiers.lastOrNull() ?: 0) }
        .filterNot { (url, _) -> url.startsWith("ws", ignoreCase = true) }
}

internal class TorrentMetadata private constructor(
    val bytes: ByteArray,
    val infoHash: String,
    val name: String,
    val magnet: String,
    val entryCount: Int,
    val files: List<TorrentFile>,
    val about: TorrentAbout,
    val trackers: List<Pair<String, Int>>,
    private val pieceLength: Long,
    private val pieceCount: Int
) {
    val multiFile: Boolean = '/' in files.first().path

    fun selected(selection: String): List<TorrentFile> {
        val chosen = TorrentSelection.decode(selection, files.size)
        return files.filterIndexed { position, _ -> chosen[position] }
    }

    fun source(priorities: List<TorrentFilePriority> = List(files.size) { TorrentFilePriority.NORMAL }): TorrentSource = TorrentSource(
        infoHash = infoHash,
        magnet = magnet,
        hasMetadata = true,
        multiFile = multiFile,
        fileCount = files.size,
        category = category(files.filterIndexed { position, _ -> priorities[position] != TorrentFilePriority.SKIP })
    ).withFilePriorities(priorities)

    fun pieces(selection: String): IntArray = selected(selection).flatMap { pieceRange(it) }.distinct().toIntArray()

    fun completePieces(selection: String): bitfield {
        val chosen = TorrentSelection.decode(selection, files.size)
        val incomplete = files.filterIndexed { position, _ -> !chosen[position] }.flatMapTo(HashSet()) { pieceRange(it) }
        val complete = bitfield(pieceCount, false)
        for (piece in 0 until pieceCount) if (piece !in incomplete) complete.set_bit(piece)
        return complete
    }

    private fun pieceRange(file: TorrentFile): IntRange {
        if (file.size == 0L) return IntRange.EMPTY
        return (file.offset / pieceLength).toInt()..((file.offset + file.size - 1) / pieceLength).toInt()
    }

    fun piecePriorities(source: TorrentSource): ByteArray {
        val levels = ByteArray(pieceCount)
        fun raise(pieces: Iterable<Int>, level: Byte) = pieces.forEach { if (levels[it] < level) levels[it] = level }
        val priorities = source.filePriorities(files.size)
        files.forEachIndexed { position, file ->
            val priority = priorities[position]
            raise(pieceRange(file), priority.level)
            if (source.order.edgesFirst && priority != TorrentFilePriority.SKIP) raise(edgePieces(file), TorrentFilePriority.MAXIMUM.level)
        }
        return levels
    }

    private fun edgePieces(file: TorrentFile): List<Int> {
        val pieces = pieceRange(file).toList()
        val count = ceil(file.size * EDGE_SHARE / pieceLength).toInt()
        return pieces.take(count) + pieces.takeLast(count)
    }

    private fun category(chosen: List<TorrentFile>): String =
        chosen.groupBy { DownloadCategories.categoryForFilename(it.path) }
            .maxByOrNull { (_, group) -> group.sumOf { it.size } }
            ?.key
            ?: DownloadCategories.CATEGORY_OTHERS

    fun toTorrentFile(): ByteArray? = readParams(bytes)?.let { Vectors.byte_vector2bytes(libtorrent.write_torrent_file_buf_ex(it)) }

    fun savedProgress(resume: ByteArray): Map<Int, Long> {
        val error = error_code()
        val params = libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(resume), error)
        val pieces = params.get_have_pieces()
        val progress = files.associate { it.index to savedBytes(it, pieces) }
        params.delete()
        return progress
    }

    private fun savedBytes(file: TorrentFile, pieces: bitfield): Long {
        val end = file.offset + file.size
        val known = pieces.size()
        return pieceRange(file)
            .filter { it < known && pieces.get_bit(it) }
            .sumOf { minOf(end, (it + 1) * pieceLength) - maxOf(file.offset, it * pieceLength) }
    }

    companion object {
        private const val EDGE_SHARE = 0.01

        fun parse(bytes: ByteArray): TorrentMetadata? = if (TorrentEngine.isSupported) runCatching { load(bytes) }.getOrNull() else null

        fun readParams(bytes: ByteArray): add_torrent_params? {
            val buffer = Vectors.bytes2byte_vector(bytes)
            val resumeError = error_code()
            val resumed = libtorrent.read_resume_data_ex(buffer, resumeError)
            if (!resumeError.failed() && resumed.ti_ptr() != null) return resumed
            val torrentError = error_code()
            val loaded = add_torrent_params.load_torrent_buffer(buffer, torrentError)
            return loaded.takeIf { !torrentError.failed() && it.ti_ptr() != null }
        }

        private fun load(bytes: ByteArray): TorrentMetadata? {
            val params = readParams(bytes) ?: return null
            val info = TorrentInfo(params.ti_ptr())
            if (!info.isValid) return null
            val storage = info.files()
            val entryCount = storage.numFiles()
            val pieceLength = storage.pieceLength().toLong()
            val files = (0 until entryCount)
                .filterNot { storage.padFileAt(it) || storage.fileFlags(it).and_(file_storage.flag_symlink).non_zero() }
                .map { TorrentFile(it, storage.filePath(it), storage.fileSize(it), storage.fileOffset(it)) }
            if (files.isEmpty()) return null
            return TorrentMetadata(
                bytes = bytes,
                infoHash = info.infoHashes().best.toHex(),
                name = info.name(),
                magnet = libtorrent.make_magnet_uri(params),
                entryCount = entryCount,
                files = files,
                about = TorrentAbout(
                    totalBytes = files.sumOf { it.size },
                    pieceBytes = pieceLength,
                    createdAt = params.creation_date * 1000,
                    createdBy = params.created_by,
                    comment = params.comment,
                    isPrivate = info.isPrivate
                ),
                trackers = params.tieredTrackers(),
                pieceLength = pieceLength,
                pieceCount = storage.numPieces()
            )
        }
    }
}
