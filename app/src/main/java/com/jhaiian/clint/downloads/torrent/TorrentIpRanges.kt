package com.jhaiian.clint.downloads.torrent

import java.io.DataInputStream
import java.io.DataOutputStream
import java.math.BigInteger

internal object TorrentIpText {

    const val INVALID = -1L
    private const val IPV6_GROUPS = 8
    private const val GROUP_BITS = 16
    private const val GROUP_MAX = 0xFFFF
    private const val GROUP_DIGITS = 4

    fun isAddress(text: String): Boolean = ipv4(text) != INVALID || ipv6(text) != null

    fun ipv4(text: String): Long {
        var value = 0L
        var part = -1
        var dots = 0
        for (char in text) {
            when {
                char in '0'..'9' -> {
                    part = maxOf(part, 0) * 10 + (char - '0')
                    if (part > 255) return INVALID
                }
                char == '.' && part >= 0 -> {
                    value = (value shl 8) or part.toLong()
                    part = -1
                    dots++
                }
                else -> return INVALID
            }
        }
        return if (dots == 3 && part >= 0) (value shl 8) or part.toLong() else INVALID
    }

    fun ipv4Text(value: Long): String =
        "${value shr 24 and 255}.${value shr 16 and 255}.${value shr 8 and 255}.${value and 255}"

    fun ipv6(text: String): BigInteger? {
        if (':' !in text) return null
        val halves = text.split("::")
        if (halves.size > 2) return null
        val isShortened = halves.size == 2
        val head = groups(halves[0]) ?: return null
        val tail = groups(halves.getOrElse(1) { "" }) ?: return null
        val missing = IPV6_GROUPS - head.size - tail.size
        val isComplete = if (isShortened) missing > 0 else missing == 0
        if (!isComplete) return null
        return (head + List(missing) { 0 } + tail).fold(BigInteger.ZERO) { value, group ->
            value.shiftLeft(GROUP_BITS).add(BigInteger.valueOf(group.toLong()))
        }
    }

    fun ipv6Text(value: BigInteger): String =
        (IPV6_GROUPS - 1 downTo 0).joinToString(":") { (value.shiftRight(it * GROUP_BITS).toInt() and GROUP_MAX).toString(16) }

    private fun groups(text: String): List<Int>? {
        if (text.isEmpty()) return emptyList()
        return text.split(':').map { group ->
            group.takeIf { it.length <= GROUP_DIGITS }?.toIntOrNull(16)?.takeIf { it in 0..GROUP_MAX } ?: return null
        }
    }
}

internal class TorrentIpRanges private constructor(private val ipv4: LongArray, private val ipv6: List<Pair<String, String>>) {

    val size: Int get() = ipv4.size + ipv6.size

    fun forEach(action: (first: String, last: String) -> Unit) {
        ipv4.forEach { action(TorrentIpText.ipv4Text(it ushr 32), TorrentIpText.ipv4Text(it and LAST_MASK)) }
        ipv6.forEach { (first, last) -> action(first, last) }
    }

    fun write(output: DataOutputStream) {
        output.writeInt(ipv4.size)
        ipv4.forEach(output::writeLong)
        output.writeInt(ipv6.size)
        ipv6.forEach { (first, last) ->
            output.writeUTF(first)
            output.writeUTF(last)
        }
    }

    class Builder {

        private var ipv4 = LongArray(INITIAL_CAPACITY)
        private var ipv4Count = 0
        private val ipv6 = ArrayList<Pair<String, String>>()

        val size: Int get() = ipv4Count + ipv6.size

        fun addListLine(line: String) {
            val text = line.trim()
            if (text.isEmpty() || text[0] == '#' || addRange(text) || addRange(text.substringAfterLast(':'))) return
            val fields = text.split(',', limit = 3)
            val accessLevel = fields.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
            if (accessLevel < DAT_ALLOWED_LEVEL) addRange(fields[0].substringBefore('#').substringBefore(';'))
        }

        fun addRange(text: String): Boolean {
            val slash = text.indexOf('/')
            if (slash >= 0) {
                val prefix = text.substring(slash + 1).trim().toIntOrNull() ?: return false
                return addBlock(text.substring(0, slash).trim(), prefix)
            }
            return addSpan(text.substringBefore('-').trim(), text.substringAfter('-').trim())
        }

        private fun addSpan(first: String, last: String): Boolean {
            val start = TorrentIpText.ipv4(first)
            if (start != TorrentIpText.INVALID) {
                val end = TorrentIpText.ipv4(last)
                if (end < start) return false
                addIpv4(start, end)
                return true
            }
            val longStart = TorrentIpText.ipv6(first) ?: return false
            val longEnd = TorrentIpText.ipv6(last) ?: return false
            if (longEnd < longStart) return false
            addIpv6(longStart, longEnd)
            return true
        }

        private fun addBlock(address: String, prefix: Int): Boolean {
            val value = TorrentIpText.ipv4(address)
            if (value != TorrentIpText.INVALID) {
                if (prefix !in 0..IPV4_BITS) return false
                val count = 1L shl (IPV4_BITS - prefix)
                val start = value and (count - 1).inv()
                addIpv4(start, start + count - 1)
                return true
            }
            val longValue = TorrentIpText.ipv6(address) ?: return false
            if (prefix !in 0..IPV6_BITS) return false
            val hostBits = IPV6_BITS - prefix
            val start = longValue.shiftRight(hostBits).shiftLeft(hostBits)
            addIpv6(start, start.add(BigInteger.ONE.shiftLeft(hostBits)).subtract(BigInteger.ONE))
            return true
        }

        private fun addIpv4(start: Long, end: Long) {
            if (ipv4Count == ipv4.size) ipv4 = ipv4.copyOf(ipv4Count * 2)
            ipv4[ipv4Count++] = (start shl 32) or end
        }

        private fun addIpv6(start: BigInteger, end: BigInteger) {
            ipv6 += TorrentIpText.ipv6Text(start) to TorrentIpText.ipv6Text(end)
        }

        fun build(): TorrentIpRanges = TorrentIpRanges(mergedIpv4(), ipv6.distinct())

        private fun mergedIpv4(): LongArray {
            val ranges = LongArray(ipv4Count) { ipv4[it] xor Long.MIN_VALUE }
            ranges.sort()
            var kept = 0
            for (index in ranges.indices) {
                val range = ranges[index] xor Long.MIN_VALUE
                val previous = if (kept > 0) ranges[kept - 1] else 0L
                if (kept > 0 && (range ushr 32) <= (previous and LAST_MASK) + 1) {
                    ranges[kept - 1] = (previous and LAST_MASK.inv()) or maxOf(previous and LAST_MASK, range and LAST_MASK)
                } else {
                    ranges[kept++] = range
                }
            }
            return ranges.copyOf(kept)
        }
    }

    companion object {
        private const val LAST_MASK = 0xFFFFFFFFL
        private const val IPV4_BITS = 32
        private const val IPV6_BITS = 128
        private const val INITIAL_CAPACITY = 256
        private const val DAT_ALLOWED_LEVEL = 128

        val NONE = TorrentIpRanges(LongArray(0), emptyList())

        fun read(input: DataInputStream): TorrentIpRanges =
            TorrentIpRanges(LongArray(input.readInt()) { input.readLong() }, List(input.readInt()) { input.readUTF() to input.readUTF() })
    }
}
