package com.jhaiian.clint.downloads.torrent

import com.jhaiian.clint.downloads.SegmentMap
import org.libtorrent4j.PartialPieceInfo
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentStatus
import java.util.Base64
import java.util.BitSet

internal class TorrentProgress(val status: TorrentStatus, val pieceCount: Int, val piecesDone: Int, val pieces: List<Float>)

internal object TorrentPieceMap {

    private const val UNVERIFIED_LIMIT = 0.99f
    private val PROGRESS_FLAGS = TorrentHandle.QUERY_ACCURATE_DOWNLOAD_COUNTERS.or_(TorrentHandle.QUERY_PIECES)

    fun read(handle: TorrentHandle, wanted: IntArray): TorrentProgress {
        val started = handle.downloadQueue.associate { it.pieceIndex() to receivedFraction(it) }
        val status = handle.status(PROGRESS_FLAGS)
        val verified = status.pieces()
        val known = verified.size()
        val fractions = FloatArray(wanted.size) { position ->
            val piece = wanted[position]
            if (piece < known && verified.getBit(piece)) 1f else started[piece] ?: 0f
        }
        return TorrentProgress(
            status = status,
            pieceCount = wanted.size,
            piecesDone = fractions.count { it >= 1f },
            pieces = SegmentMap.build(wanted.size) { fractions[it] }
        )
    }

    private fun receivedFraction(piece: PartialPieceInfo): Float =
        ((piece.finished() + piece.writing()).toFloat() / piece.blocksInPiece().coerceAtLeast(1)).coerceAtMost(UNVERIFIED_LIMIT)

    fun encode(pieces: List<Float>): String {
        val done = BitSet(pieces.size)
        pieces.forEachIndexed { index, fraction -> if (fraction >= 1f) done.set(index) }
        return Base64.getEncoder().encodeToString(done.toByteArray())
    }

    fun decode(encoded: String, pieceCount: Int): List<Float>? {
        if (pieceCount <= 1) return null
        val done = runCatching { BitSet.valueOf(Base64.getDecoder().decode(encoded)) }.getOrNull() ?: return null
        return List(SegmentMap.bucketCount(pieceCount)) { if (done[it]) 1f else 0f }
    }
}
