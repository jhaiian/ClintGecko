package com.jhaiian.clint.push

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.WebPushSubscription
import java.io.File
import java.util.Base64

internal class PushSubscription(
    val scope: String,
    val channelId: String,
    val endpoint: String,
    val serverKey: ByteArray?,
    val keys: PushKeys
) {

    fun toGecko(): WebPushSubscription =
        WebPushSubscription(scope, endpoint, serverKey, keys.publicKey, keys.secret)
}

internal class PushSubscriptions(context: Context) {

    private val file = AtomicFile(File(context.noBackupFilesDir, "web_push.json"))
    private val items = LinkedHashMap<String, PushSubscription>()

    var clientId: String? = null
        private set

    init {
        runCatching { read(JSONObject(file.readFully().decodeToString())) }
    }

    fun isEmpty(): Boolean = items.isEmpty()

    fun find(scope: String): PushSubscription? = items[scope]

    fun byChannel(channelId: String): PushSubscription? = items.values.firstOrNull { it.channelId == channelId }

    fun add(subscription: PushSubscription) {
        items[subscription.scope] = subscription
        save()
    }

    fun remove(matches: (String) -> Boolean): List<PushSubscription> {
        val removed = items.values.filter { matches(it.scope) }
        if (removed.isEmpty()) return removed
        removed.forEach { items.remove(it.scope) }
        save()
        return removed
    }

    fun adoptClient(id: String): List<PushSubscription> {
        if (id == clientId) return emptyList()
        val lost = items.values.toList()
        items.clear()
        clientId = id
        save()
        return lost
    }

    private fun read(json: JSONObject) {
        clientId = json.optString("client").ifEmpty { null }
        val saved = json.optJSONArray("subscriptions") ?: return
        for (index in 0 until saved.length()) {
            val subscription = runCatching { subscriptionFrom(saved.getJSONObject(index)) }.getOrNull() ?: continue
            items[subscription.scope] = subscription
        }
    }

    private fun subscriptionFrom(json: JSONObject): PushSubscription = PushSubscription(
        scope = json.getString("scope"),
        channelId = json.getString("channel"),
        endpoint = json.getString("endpoint"),
        serverKey = json.optString("serverKey").ifEmpty { null }?.fromBase64Url(),
        keys = PushKeys(
            publicKey = json.getString("publicKey").fromBase64Url(),
            privateKey = json.getString("privateKey").fromBase64Url(),
            secret = json.getString("secret").fromBase64Url()
        )
    )

    private fun save() {
        val saved = JSONArray()
        items.values.forEach { item ->
            saved.put(
                JSONObject()
                    .put("scope", item.scope)
                    .put("channel", item.channelId)
                    .put("endpoint", item.endpoint)
                    .putOpt("serverKey", item.serverKey?.toBase64Url())
                    .put("publicKey", item.keys.publicKey.toBase64Url())
                    .put("privateKey", item.keys.privateKey.toBase64Url())
                    .put("secret", item.keys.secret.toBase64Url())
            )
        }
        val output = file.startWrite()
        try {
            output.write(JSONObject().putOpt("client", clientId).put("subscriptions", saved).toString().encodeToByteArray())
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
        }
    }
}

internal fun ByteArray.toBase64Url(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

internal fun String.fromBase64Url(): ByteArray = Base64.getUrlDecoder().decode(this)
