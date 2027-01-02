package com.jhaiian.clint.push

import com.jhaiian.clint.downloads.ClintDownloadManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal class PushConnection(private val scope: CoroutineScope, private val events: Events) {

    interface Events {
        val clientId: String?
        fun onConnected(clientId: String)
        fun onNotification(channelId: String, message: JSONObject): Int
        fun onLost()
    }

    private val client by lazy {
        ClintDownloadManager.httpClient.newBuilder().pingInterval(PING_MINUTES, TimeUnit.MINUTES).build()
    }
    private var session: Session? = null

    suspend fun open(): Boolean {
        val current = session ?: Session().also {
            session = it
            it.socket = client.newWebSocket(Request.Builder().url(SERVER_URL).build(), it)
        }
        val connected = withTimeoutOrNull(ANSWER_TIMEOUT_MS) { current.connected.await() } == true
        if (!connected) lose(current)
        return connected
    }

    suspend fun reopen(): Boolean {
        close()
        return open()
    }

    suspend fun register(channelId: String, serverKey: ByteArray?): String? {
        if (!open()) return null
        val current = session ?: return null
        val endpoint = CompletableDeferred<String?>()
        current.registrations[channelId] = endpoint
        current.send(message("register", channelId).putOpt("key", serverKey?.toBase64Url()))
        return withTimeoutOrNull(ANSWER_TIMEOUT_MS) { endpoint.await() }.also { current.registrations.remove(channelId) }
    }

    fun unregister(channelId: String) {
        session?.takeIf { it.connected.isCompleted }?.send(message("unregister", channelId).put("code", UNSUBSCRIBED))
    }

    fun close() {
        val current = session ?: return
        session = null
        current.end()
    }

    private fun lose(current: Session) {
        if (session !== current) return
        close()
        events.onLost()
    }

    private fun receive(current: Session, message: JSONObject) {
        if (session !== current) return
        val channelId = message.optString("channelID")
        val succeeded = message.optInt("status") == STATUS_OK
        when (message.optString("messageType")) {
            "hello" -> {
                val clientId = message.optString("uaid")
                if (!succeeded || clientId.isEmpty()) {
                    lose(current)
                    return
                }
                events.onConnected(clientId)
                current.connected.complete(true)
            }
            "register" ->
                current.registrations.remove(channelId)
                    ?.complete(message.optString("pushEndpoint").takeIf { succeeded && it.isNotEmpty() })
            "notification" -> {
                val code = events.onNotification(channelId, message)
                val update = JSONObject().put("channelID", channelId).put("version", message.opt("version")).put("code", code)
                current.send(JSONObject().put("messageType", "ack").put("updates", JSONArray().put(update)))
            }
        }
    }

    private fun message(type: String, channelId: String): JSONObject =
        JSONObject().put("messageType", type).put("channelID", channelId)

    private inner class Session : WebSocketListener() {

        val connected = CompletableDeferred<Boolean>()
        val registrations = HashMap<String, CompletableDeferred<String?>>()
        var socket: WebSocket? = null

        fun send(message: JSONObject) {
            socket?.send(message.toString())
        }

        fun end() {
            connected.complete(false)
            registrations.values.forEach { it.complete(null) }
            registrations.clear()
            if (socket?.close(NORMAL_CLOSURE, null) != true) socket?.cancel()
        }

        override fun onOpen(webSocket: WebSocket, response: Response) {
            scope.launch {
                webSocket.send(
                    JSONObject()
                        .put("messageType", "hello")
                        .put("use_webpush", true)
                        .putOpt("uaid", events.clientId)
                        .toString()
                )
            }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val message = runCatching { JSONObject(text) }.getOrNull() ?: return
            scope.launch { receive(this@Session, message) }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            scope.launch { lose(this@Session) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            scope.launch { lose(this@Session) }
        }
    }

    private companion object {
        const val SERVER_URL = "wss://push.services.mozilla.com/"
        const val PING_MINUTES = 4L
        const val ANSWER_TIMEOUT_MS = 15_000L
        const val STATUS_OK = 200
        const val UNSUBSCRIBED = 200
        const val NORMAL_CLOSURE = 1000
    }
}
