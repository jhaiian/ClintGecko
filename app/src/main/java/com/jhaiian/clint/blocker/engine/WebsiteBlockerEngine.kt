package com.jhaiian.clint.blocker.engine

import android.content.Context
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

object WebsiteBlockerEngine {
    private val lock = ReentrantReadWriteLock()

    private var handle: Long = 0L

    @Synchronized
    fun activate(context: Context) {
        val file = WebsiteBlockerPaths.engineFile(context)
        val newHandle = if (file.exists()) WebsiteBlockerNative.nativeLoadDatabase(file.absolutePath) else 0L
        val oldHandle = lock.write { handle.also { handle = newHandle } }
        if (oldHandle != 0L) WebsiteBlockerNative.nativeUnloadDatabase(oldHandle)
    }

    fun isBlocked(host: String): Boolean =
        lock.read { handle != 0L && WebsiteBlockerNative.nativeIsBlocked(handle, host) }
}
