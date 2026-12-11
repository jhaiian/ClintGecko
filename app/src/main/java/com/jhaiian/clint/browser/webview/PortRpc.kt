package com.jhaiian.clint.browser.webview

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

internal class PortRpc<T : Any> {
    private val seq = AtomicInteger()
    private val pending = ConcurrentHashMap<Int, (T?) -> Unit>()

    fun open(timeoutMs: Long, onReply: (T?) -> Unit): Int {
        val id = seq.incrementAndGet()
        pending[id] = onReply
        ClintGecko.main.postDelayed({ resolve(id, null) }, timeoutMs)
        return id
    }

    fun resolve(id: Int, reply: T?) {
        pending.remove(id)?.invoke(reply)
    }

    fun clear() {
        pending.clear()
    }
}
