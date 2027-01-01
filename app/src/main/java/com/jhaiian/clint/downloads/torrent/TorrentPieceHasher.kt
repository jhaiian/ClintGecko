package com.jhaiian.clint.downloads.torrent

import java.io.ByteArrayOutputStream
import java.security.MessageDigest

internal class TorrentPieceHasher(private val pieceBytes: Int) {

    private val digest = MessageDigest.getInstance("SHA-1")
    private val hashes = ByteArrayOutputStream()
    private var filled = 0

    fun update(buffer: ByteArray, length: Int) {
        var offset = 0
        while (offset < length) {
            val count = minOf(pieceBytes - filled, length - offset)
            digest.update(buffer, offset, count)
            offset += count
            filled += count
            if (filled == pieceBytes) closePiece()
        }
    }

    fun finish(): ByteArray {
        if (filled > 0) closePiece()
        return hashes.toByteArray()
    }

    private fun closePiece() {
        hashes.write(digest.digest())
        filled = 0
    }

    companion object {
        private const val SMALLEST_PIECE_BYTES = 16 * 1024
        private const val LARGEST_PIECE_BYTES = 16 * 1024 * 1024
        private const val MAX_PIECES = 2000

        fun pieceBytesFor(totalBytes: Long): Int =
            generateSequence(SMALLEST_PIECE_BYTES) { it * 2 }.first { it >= LARGEST_PIECE_BYTES || totalBytes / it <= MAX_PIECES }
    }
}
