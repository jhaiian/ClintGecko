package com.jhaiian.clint.devtools

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray

enum class ConsoleLevel(val key: String) {
    LOG("log"),
    INFO("info"),
    WARN("warn"),
    ERROR("error"),
    DEBUG("debug"),
    INPUT("input"),
    RESULT("result");

    companion object {
        fun fromKey(key: String?): ConsoleLevel = entries.firstOrNull { it.key == key } ?: LOG
    }
}

class ConsoleEntry(
    val id: Long,
    val level: ConsoleLevel,
    val message: String,
    val source: String,
    val line: Int
)

class NetworkEntry(
    val id: Long,
    val method: String,
    val url: String,
    val type: String,
    val status: Int,
    val statusText: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val fromCache: Boolean,
    val error: String,
    val requestHeaders: List<Pair<String, String>>,
    val responseHeaders: List<Pair<String, String>>
) {
    val failed: Boolean get() = error.isNotEmpty()
}

class DevToolsSession {
    val console = mutableStateListOf<ConsoleEntry>()
    val network = mutableStateListOf<NetworkEntry>()
    var onPicked: ((List<Int>) -> Unit)? = null
    private val bodies = mutableStateMapOf<String, String>()
    private val bodyKeys = ArrayDeque<String>()
    private var nextEntryId = 0L
    private var nextEvalId = 0
    private val pendingEvals = HashSet<Int>()

    fun addConsole(level: ConsoleLevel, message: String, source: String = "", line: Int = 0) {
        if (console.size >= MAX_CONSOLE_ENTRIES) console.removeRange(0, console.size - MAX_CONSOLE_ENTRIES + 1)
        console.add(ConsoleEntry(nextEntryId++, level, message, source, line))
    }

    fun clearConsole() {
        console.clear()
    }

    fun addNetwork(entry: NetworkEntry) {
        if (network.size >= MAX_NETWORK_ENTRIES) network.removeRange(0, network.size - MAX_NETWORK_ENTRIES + 1)
        network.add(entry)
    }

    fun clearNetwork() {
        network.clear()
        bodies.clear()
        bodyKeys.clear()
    }

    fun addBody(url: String, method: String, text: String) {
        val key = "$method $url"
        if (bodies.put(key, text) == null) {
            bodyKeys.addLast(key)
            if (bodyKeys.size > MAX_BODIES) bodies.remove(bodyKeys.removeFirst())
        }
    }

    fun bodyFor(entry: NetworkEntry): String? = bodies["${entry.method} ${entry.url}"]

    fun nextNetworkId(): Long = nextEntryId++

    fun onNavigationStarted(preserveLog: Boolean) {
        if (!preserveLog) clearNetwork()
    }

    fun onPageStarted(preserveLog: Boolean) {
        pendingEvals.clear()
        if (!preserveLog) clearConsole()
    }

    fun handlePageMessage(raw: String, preserveLog: Boolean) {
        val parts = runCatching { JSONArray(raw) }.getOrNull() ?: return
        when (parts.optString(0)) {
            "log" -> addConsole(ConsoleLevel.fromKey(parts.optString(1)), parts.optString(2), parts.optString(3), parts.optInt(4))
            "page" -> onPageStarted(preserveLog)
            "body" -> addBody(parts.optString(1), parts.optString(2).ifEmpty { "GET" }, parts.optString(4))
            "evalDone" -> finishEval(parts.optInt(1))
            "pick" -> parts.optJSONArray(1)?.let { array -> onPicked?.invoke(List(array.length()) { array.optInt(it) }) }
        }
    }

    fun beginEval(expression: String): Int {
        val id = nextEvalId++
        pendingEvals.add(id)
        addConsole(ConsoleLevel.INPUT, expression)
        return id
    }

    fun finishEval(id: Int) {
        pendingEvals.remove(id)
    }

    fun expireEval(id: Int, blockedMessage: String) {
        if (pendingEvals.remove(id)) addConsole(ConsoleLevel.ERROR, blockedMessage)
    }

    private companion object {
        const val MAX_CONSOLE_ENTRIES = 100_000
        const val MAX_NETWORK_ENTRIES = 100_000
        const val MAX_BODIES = 5_000
    }
}
