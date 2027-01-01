package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.os.Build
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object TorrentEngine {

    private const val IDLE_STOP_MS = 30_000L

    val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    private val lock = Mutex()
    private var users = 0
    private var idleStop: Job? = null
    @Volatile private var session: TorrentSession? = null

    suspend fun <T> use(context: Context, block: suspend (TorrentSession) -> T): T {
        val running = acquire(context.applicationContext)
        try {
            return block(running)
        } finally {
            withContext(NonCancellable) { release() }
        }
    }

    suspend fun fetchMetadata(context: Context, magnet: TorrentMagnet, onSwarm: (TorrentSwarm) -> Unit = {}): TorrentMetadata =
        withContext(Dispatchers.IO) {
            TorrentStore.readMetadata(context, magnet.infoHash) ?: use(context) { it.fetchMetadata(magnet, onSwarm) }
        }

    fun details(infoHash: String): TorrentDetails? = runCatching { session?.details(infoHash) }.getOrNull()

    fun addTrackers(infoHash: String, urls: List<String>) = ignoreErrors { session?.addTrackers(infoHash, urls) }

    fun removeTracker(infoHash: String, url: String) = ignoreErrors { session?.removeTracker(infoHash, url) }

    fun reannounce(infoHash: String) = ignoreErrors { session?.reannounce(infoHash) }

    fun connectPeer(infoHash: String, peer: TorrentPeerAddress): Boolean =
        runCatching { session?.connectPeer(infoHash, peer) }.getOrNull() ?: true

    fun refreshPeerFilter() = ignoreErrors { session?.refreshPeerFilter() }

    private suspend fun acquire(context: Context): TorrentSession = lock.withLock {
        idleStop?.cancel()
        idleStop = null
        val running = session ?: withContext(NonCancellable + Dispatchers.IO) { TorrentSession.start(context) }.also { session = it }
        users++
        running
    }

    private suspend fun release() = lock.withLock {
        users--
        if (users == 0) idleStop = ClintDownloadManager.applicationScope.launch { stopWhenIdle() }
    }

    private suspend fun stopWhenIdle() {
        delay(IDLE_STOP_MS)
        lock.withLock {
            if (users == 0) {
                val idle = session
                session = null
                withContext(NonCancellable) { idle?.stop() }
            }
        }
    }
}
