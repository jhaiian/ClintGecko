package com.jhaiian.clint.push

import android.content.Context
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebPushDelegate
import org.mozilla.geckoview.WebPushSubscription
import java.util.UUID
import java.util.concurrent.TimeUnit

object WebPush {

    private const val WORK_NAME = "web_push_check"
    private const val PRIVATE_SCOPE = "privateBrowsingId="
    private const val CHECK_INTERVAL_MINUTES = 15L
    private const val FIRST_RETRY_MS = 30_000L
    private const val LAST_RETRY_MS = 480_000L
    private const val ARRIVAL_WAIT_MS = 10_000L
    private const val DISPLAY_WAIT_MS = 20_000L
    private const val DELIVERED = 100
    private const val UNREADABLE = 101
    private const val NOT_DELIVERED = 102

    private val queue = Dispatchers.IO.limitedParallelism(1, "clint-web-push")
    private val scope = CoroutineScope(SupervisorJob() + queue)
    private lateinit var app: Context
    private val subscriptions by lazy { PushSubscriptions(app) }
    private val connection: PushConnection by lazy { PushConnection(scope, events) }
    private var retry: Job? = null
    private var deliveredAt = 0L

    private val events: PushConnection.Events = object : PushConnection.Events {
        override val clientId: String? get() = subscriptions.clientId

        override fun onConnected(clientId: String) {
            val lost = subscriptions.adoptClient(clientId)
            if (lost.isEmpty()) return
            ClintGecko.main.post {
                ignoreErrors {
                    ClintGecko.init(app)
                    lost.forEach { ClintGecko.runtime.webPushController.onSubscriptionChanged(it.scope) }
                }
            }
        }

        override fun onNotification(channelId: String, message: JSONObject): Int = deliver(channelId, message)

        override fun onLost() = retryLater()
    }

    private val delegate = object : WebPushDelegate {
        override fun onSubscribe(scope: String, appServerKey: ByteArray?): GeckoResult<WebPushSubscription> =
            answer { subscribe(scope, appServerKey) }

        override fun onGetSubscription(scope: String): GeckoResult<WebPushSubscription> =
            answer { subscriptions.find(scope) }

        override fun onUnsubscribe(scope: String): GeckoResult<Void> {
            forget { it == scope }
            return GeckoResult.fromValue(null)
        }
    }

    fun install(context: Context, runtime: GeckoRuntime) {
        app = context.applicationContext
        runtime.webPushController.setDelegate(delegate)
        connect()
    }

    fun connect() {
        if (!::app.isInitialized) return
        scope.launch {
            schedule()
            if (!subscriptions.isEmpty()) connection.open()
        }
    }

    fun forget(matches: (scope: String) -> Boolean) {
        if (!::app.isInitialized) return
        scope.launch {
            subscriptions.remove(matches).forEach { connection.unregister(it.channelId) }
            if (!subscriptions.isEmpty()) return@launch
            retry?.cancel()
            connection.close()
            schedule()
        }
    }

    internal suspend fun collect(context: Context) = withContext(queue) {
        if (!::app.isInitialized) app = context.applicationContext
        if (subscriptions.isEmpty()) return@withContext
        val startedAt = SystemClock.elapsedRealtime()
        if (!connection.reopen()) return@withContext
        delay(ARRIVAL_WAIT_MS)
        if (deliveredAt >= startedAt) delay(DISPLAY_WAIT_MS)
    }

    private fun answer(find: suspend () -> PushSubscription?): GeckoResult<WebPushSubscription> {
        val result = GeckoResult<WebPushSubscription>()
        scope.launch {
            val subscription = runCatching { find()?.toGecko() }.getOrNull()
            ClintGecko.main.post { result.complete(subscription) }
        }
        return result
    }

    private suspend fun subscribe(scope: String, serverKey: ByteArray?): PushSubscription? {
        if (PRIVATE_SCOPE in scope) return null
        val existing = subscriptions.find(scope)
        if (existing != null) {
            if (existing.serverKey.contentEquals(serverKey)) return existing
            subscriptions.remove { it == scope }
            connection.unregister(existing.channelId)
        }
        val channelId = UUID.randomUUID().toString()
        val endpoint = connection.register(channelId, serverKey) ?: return null
        val subscription = PushSubscription(scope, channelId, endpoint, serverKey, PushKeys.generate())
        subscriptions.add(subscription)
        schedule()
        return subscription
    }

    private fun deliver(channelId: String, message: JSONObject): Int {
        val subscription = subscriptions.byChannel(channelId)
        if (subscription == null) {
            connection.unregister(channelId)
            return NOT_DELIVERED
        }
        val body = message.optString("data")
        val content = if (body.isEmpty()) null else {
            runCatching { subscription.keys.decrypt(body.fromBase64Url(), message.getJSONObject("headers")) }.getOrNull()
                ?: return UNREADABLE
        }
        deliveredAt = SystemClock.elapsedRealtime()
        ClintGecko.main.post {
            ignoreErrors {
                ClintGecko.init(app)
                ClintGecko.runtime.webPushController.onPushEvent(subscription.scope, content)
            }
        }
        return DELIVERED
    }

    private fun retryLater() {
        if (subscriptions.isEmpty() || retry?.isActive == true) return
        retry = scope.launch {
            var wait = FIRST_RETRY_MS
            while (wait <= LAST_RETRY_MS && !subscriptions.isEmpty()) {
                delay(wait)
                if (connection.open()) return@launch
                wait *= 2
            }
        }
    }

    private fun schedule() {
        val workManager = WorkManager.getInstance(app)
        if (subscriptions.isEmpty()) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<WebPushWorker>(CHECK_INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

class WebPushWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WebPush.collect(applicationContext)
        return Result.success()
    }
}
