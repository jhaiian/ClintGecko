package com.jhaiian.clint.downloads.torrent.feeds

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.downloads.torrent.TorrentAutoAdd
import com.jhaiian.clint.downloads.torrent.TorrentMetadata
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentRequest
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException

internal object TorrentFeedChecker {

    private const val PARALLEL_CHECKS = 4
    private const val MAX_ADDED_PER_CHECK = 20
    private const val MAX_ATTEMPTS = 5

    private val permits = Semaphore(PARALLEL_CHECKS)
    private val addLock = Mutex()
    private val _running = MutableStateFlow(emptySet<Long>())
    val running: StateFlow<Set<Long>> = _running.asStateFlow()

    suspend fun checkAll(context: Context, feeds: List<TorrentFeed>) = coroutineScope {
        feeds.map { feed -> async { permits.withPermit { check(context, feed.id) } } }.awaitAll()
    }

    private suspend fun check(context: Context, feedId: Long) {
        if (feedId in _running.getAndUpdate { it + feedId }) return
        try {
            val feed = withContext(Dispatchers.IO) { TorrentFeeds.find(context, feedId) } ?: return
            try {
                val page = runInterruptible(Dispatchers.IO) { TorrentFeedClient.page(context, feed.url) }
                withContext(Dispatchers.IO) { TorrentFeeds.record(context, feedId, page) }
            } catch (e: TorrentFeedException) {
                withContext(Dispatchers.IO) { TorrentFeeds.markFailed(context, feedId, e.failure) }
            }
            addLock.withLock { withContext(Dispatchers.IO) { addWaiting(context, feed) } }
        } finally {
            _running.update { it - feedId }
        }
    }

    private suspend fun addWaiting(context: Context, feed: TorrentFeed) {
        val isAllowed = PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN]
        if (!isAllowed) return
        for (entry in TorrentFeeds.waiting(context, feed.id, MAX_ADDED_PER_CHECK)) {
            if (TorrentNetwork.lacksVpn(context)) return
            val file = try {
                runInterruptible { TorrentFeedClient.open(context, entry.link) }
            } catch (_: IOException) {
                if (entry.attempts + 1 >= MAX_ATTEMPTS) TorrentFeeds.markEntryFailed(context, entry.id)
                else TorrentFeeds.countAttempt(context, entry.id)
                continue
            }
            val request = requestFor(context, file)
            if (request == null) {
                TorrentFeeds.markEntryFailed(context, entry.id)
                continue
            }
            val infoHash = request.source.infoHash
            val isKnown = TorrentFeeds.wasAdded(context, infoHash, feed.profileId) || TorrentAutoAdd.isListed(infoHash)
            TorrentFeeds.markAdded(context, entry.id, infoHash)
            if (!isKnown) TorrentAutoAdd.enqueue(context, request, feed.profileId)
        }
    }

    private fun requestFor(context: Context, file: TorrentFeedFile): TorrentRequest? = when (file) {
        is TorrentFeedFile.Magnet -> TorrentAutoAdd.requestFor(context, file.magnet)
        is TorrentFeedFile.Content -> TorrentMetadata.parse(file.bytes)?.let { TorrentAutoAdd.requestFor(context, it) }
    }
}
