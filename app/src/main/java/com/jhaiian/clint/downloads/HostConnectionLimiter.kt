package com.jhaiian.clint.downloads

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal object HostConnectionLimiter {

    private const val MAX_CONNECTIONS_PER_HOST = 32

    private class Entry {
        val semaphore = Semaphore(MAX_CONNECTIONS_PER_HOST)
        var users = 0
    }

    private val entries = HashMap<String, Entry>()
    private val global = Semaphore(DownloadDispatchers.MAX_CONNECTIONS)

    suspend fun <T> withPermit(host: String, block: suspend () -> T): T {
        if (host.isBlank()) return global.withPermit { block() }
        val key = host.lowercase()
        val entry = synchronized(entries) { entries.getOrPut(key, ::Entry).also { it.users++ } }
        try {
            return entry.semaphore.withPermit { global.withPermit { block() } }
        } finally {
            synchronized(entries) { if (--entry.users == 0) entries.remove(key) }
        }
    }
}
