package com.jhaiian.clint.downloads.torrent

import org.libtorrent4j.TorrentStatus

data class SwarmCount(val connected: Int = 0, val known: Int = 0)

data class TorrentSwarm(
    val peers: SwarmCount = SwarmCount(),
    val seeders: SwarmCount = SwarmCount(),
    val leechers: SwarmCount = SwarmCount()
) {
    internal companion object {

        fun of(status: TorrentStatus): TorrentSwarm {
            val seeders = count(status.numSeeds(), reported = status.numComplete(), found = status.listSeeds())
            val leechers = count(
                status.numPeers() - status.numSeeds(),
                reported = status.numIncomplete(),
                found = status.listPeers() - status.listSeeds()
            )
            val known = maxOf(status.numPeers(), status.listPeers(), seeders.known + leechers.known)
            return TorrentSwarm(SwarmCount(status.numPeers(), known), seeders, leechers)
        }

        private fun count(connected: Int, reported: Int, found: Int) =
            SwarmCount(connected, maxOf(connected, if (reported >= 0) reported else found))
    }
}
