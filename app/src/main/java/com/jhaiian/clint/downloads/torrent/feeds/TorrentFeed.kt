package com.jhaiian.clint.downloads.torrent.feeds

import androidx.annotation.StringRes
import com.jhaiian.clint.R
import java.io.IOException

internal enum class TorrentFeedFailure(@StringRes val message: Int) {
    NETWORK(R.string.torrent_feed_error_network),
    NOT_A_FEED(R.string.torrent_feed_error_invalid),
    VPN(R.string.torrent_status_waiting_vpn)
}

internal class TorrentFeedException(val failure: TorrentFeedFailure) : IOException(failure.name)

internal data class TorrentFeed(
    val id: Long,
    val url: String,
    val name: String,
    val profileId: String,
    val rule: TorrentFeedRule,
    val autoSince: Long,
    val checkedAt: Long,
    val failure: TorrentFeedFailure?,
    val newCount: Int
)

internal enum class TorrentFeedEntryState { LISTED, WAITING, ADDED, FAILED }

internal data class TorrentFeedEntry(
    val id: Long,
    val title: String,
    val link: String,
    val sizeBytes: Long,
    val publishedAt: Long,
    val state: TorrentFeedEntryState,
    val attempts: Int
)

internal class TorrentFeedItem(
    val key: String,
    val title: String,
    val link: String,
    val infoHash: String,
    val sizeBytes: Long,
    val publishedAt: Long
)

internal class TorrentFeedPage(val title: String, val items: List<TorrentFeedItem>)
