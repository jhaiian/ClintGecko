package com.jhaiian.clint.downloads.torrent

import android.content.Context
import org.libtorrent4j.swig.address
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.ip_filter

internal class TorrentPeerFilter(private val context: Context) {

    private data class Rules(val listVersion: Long, val bans: Set<String>)

    private var applied: Rules? = null
    private var filter = ip_filter()

    @Synchronized
    fun refresh(apply: (ip_filter) -> Unit) {
        val next = Rules(TorrentBlocklist.version(context), TorrentBans.list(context).toSet())
        val previous = applied
        if (next == previous) return
        if (previous != null && next.listVersion == previous.listVersion && next.bans.containsAll(previous.bans)) {
            block(TorrentBans.ranges(next.bans - previous.bans))
        } else {
            filter = ip_filter()
            if (next.listVersion != TorrentBlocklist.NO_LIST) block(TorrentBlocklist.read(context))
            block(TorrentBans.ranges(next.bans))
        }
        apply(filter)
        applied = next
    }

    @Synchronized
    fun blocks(host: String): Boolean = filter.access(address.from_string(host, error_code())) != 0L

    private fun block(ranges: TorrentIpRanges) {
        val error = error_code()
        ranges.forEach { first, last ->
            val start = address.from_string(first, error)
            val end = address.from_string(last, error)
            filter.add_rule(start, end, BLOCKED)
            start.delete()
            end.delete()
        }
    }

    private companion object {
        val BLOCKED = ip_filter.access_flags.blocked.swigValue().toLong()
    }
}
