package com.jhaiian.clint.browser.webview

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.util.ignoreErrors
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.registeredDomain
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.SystemClock
import androidx.preference.PreferenceManager
import com.jhaiian.clint.backup.CookieBackup
import com.jhaiian.clint.backup.ExtensionBackup
import com.jhaiian.clint.browser.find.FIND_CURRENT_RGB
import com.jhaiian.clint.browser.find.FIND_MATCH_RGB
import com.jhaiian.clint.crash.GeckoCrashService
import com.jhaiian.clint.customtheme.resolveThemeChrome
import com.jhaiian.clint.devtools.DevToolsPrefs
import com.jhaiian.clint.devtools.GeckoNetworkCapture
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.privacy.PrivacyGuard
import com.jhaiian.clint.privacy.PrivacyPrefs
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.push.WebPush
import com.jhaiian.clint.settings.accessibility.AccessibilityPrefs
import com.jhaiian.clint.settings.datasaver.DataSaverSiteException
import com.jhaiian.clint.translation.ClintTranslations
import com.jhaiian.clint.ui.theme.ThemeMode
import java.util.concurrent.atomic.AtomicBoolean

object ClintGecko {

    private const val EXT_ID = "clint@jhaiian.com"
    private const val EXT_URI = "resource://android/assets/clint-ext/"
    private const val BG_APP = "clintBg"
    const val CONTENT_APP = "clint"
    private const val READY_TIMEOUT_MS = 8000L
    private const val MAX_PENDING_BINDINGS = 64
    private const val RUNNING_CRITICAL = 15
    private const val TRIM_MEMORY_BACKGROUND_LEVEL = 40
    private const val TRIM_MEMORY_MODERATE_LEVEL = 60
    private const val TRIM_DEBOUNCE_MS = 5000L
    private const val EXTENSION_RESPAWN_COOLDOWN_MS = 30000L
    private const val EXTENSION_STABLE_MS = 300000L
    private const val MAX_FOREGROUND_RESPAWNS = 4
    private const val BACKGROUND_IMAGE_TRIM_DELAY_MS = 60000L
    private const val COOKIES_TIMEOUT_MS = 3000L
    private const val COOKIE_OP_TIMEOUT_MS = 8000L
    private const val UNSIGNED_INSTALL_TIMEOUT_MS = 30000L
    private const val SYNC_TIMEOUT_MS = 1500L
    private const val MAX_QUEUED_OBSERVATION_TABS = 16
    private const val MAX_QUEUED_OBSERVATIONS = 48
    private const val OBSERVATION_BIND_GRACE_MS = 4000L
    const val PREF_WEBSITE_ISOLATION = "website_isolation_enabled"
    const val DEFAULT_WEBSITE_ISOLATION = false

    private lateinit var appContext: Context
    @Volatile private var runtimeRef: GeckoRuntime? = null
    val runtime: GeckoRuntime get() = runtimeRef!!

    val main = Handler(Looper.getMainLooper())
    val io: ExecutorService = idlePool(3)
    val bridgeExecutor: ExecutorService = idlePool(1)

    private fun idlePool(size: Int): ExecutorService =
        ThreadPoolExecutor(size, size, 30L, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>()).apply {
            allowCoreThreadTimeOut(true)
        }

    @Volatile var isReady = false
        private set
    private val waiters = ArrayList<() -> Unit>()
    @Volatile var extension: WebExtension? = null
        private set
    @Volatile private var bgPort: WebExtension.Port? = null

    private val views = Collections.synchronizedMap(WeakHashMap<GeckoSession, WeakReference<ClintWebView>>())
    private val pendingNonces = ConcurrentHashMap<String, WeakReference<ClintWebView>>()
    private val pendingTabs = ConcurrentHashMap<String, Pair<Int, String>>()
    private val tabByExt = ConcurrentHashMap<Int, WeakReference<ClintWebView>>()
    private val queuedObservations = LinkedHashMap<Int, MutableList<JSONObject>>()
    private val storeByProfile = ConcurrentHashMap<String, String>()
    private val rpc = PortRpc<JSONObject>()
    private val unsignedQueue = ArrayList<JSONObject>()

    @Volatile var foregroundView: WeakReference<ClintWebView>? = null

    @Volatile var configProvider: (() -> JSONObject)? = null
    @Volatile var fontSizeOverride: Int? = null
    @Volatile private var videoTakeoverSite: Boolean? = null

    private class ScriptEntry(val code: String, val topOnly: Boolean)

    private data class BridgeMethodKey(val type: Class<*>, val name: String, val arity: Int)

    private val scripts = LinkedHashMap<String, ScriptEntry>()
    private val specs = ConcurrentHashMap<String, List<String>>()
    private val interfaceMethodNames = ConcurrentHashMap<Class<*>, List<String>>()
    private val bridgeMethods = ConcurrentHashMap<BridgeMethodKey, Method>()
    private var bundleSeq = 0
    private var bundleScheduled = false
    @Volatile private var runtimeJs: String? = null
    @Volatile private var lastTrimAt = 0L
    private var extensionSpawningDisabled = false
    private var spawningDisabledInForeground = false
    private var spawningDisabledAt = 0L
    private var lastExtensionRespawnAt = 0L
    private var foregroundRespawns = 0
    private var startedActivities = 0
    private val extensionRespawn = Runnable { respawnExtensionProcess() }
    private val backgroundImageTrim = Runnable { if (startedActivities == 0) clearImageCache() }
    @Volatile private var bundleInFlight = false
    private val syncWaiters = ArrayList<() -> Unit>()

    val geckoVersion: String by lazy {
        runCatching {
            Class.forName("org.mozilla.geckoview.BuildConfig").getField("MOZ_APP_VERSION").get(null) as String
        }.getOrDefault("159.0")
    }

    fun nativeUserAgent(): String {
        val major = geckoVersion.substringBefore('.')
        return "Mozilla/5.0 (Android ${Build.VERSION.RELEASE}; Mobile; rv:$major.0) Gecko/$major.0 Firefox/$major.0"
    }

    fun genericUserAgent(): String {
        val major = geckoVersion.substringBefore('.')
        return "Mozilla/5.0 (Android 10; Mobile; rv:$major.0) Gecko/$major.0 Firefox/$major.0"
    }

    fun isGenericUserAgentEnabled(): Boolean {
        if (!::appContext.isInitialized) return true
        val context = appContext
        return runCatching {
            PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("custom_user_agent", true)
        }.getOrDefault(true)
    }

    fun defaultUserAgent(): String =
        if (isGenericUserAgentEnabled()) genericUserAgent() else nativeUserAgent()

    fun desktopUserAgent(): String {
        val major = geckoVersion.substringBefore('.')
        return "Mozilla/5.0 (X11; Linux x86_64; rv:$major.0) Gecko/20100101 Firefox/$major.0"
    }

    fun userAgent(desktop: Boolean): String = if (desktop) desktopUserAgent() else defaultUserAgent()

    fun init(context: Context) {
        if (runtimeRef != null) return
        appContext = context.applicationContext
        val startupPrefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        val aboutConfigEnabled = startupPrefs.getBoolean("about_config_enabled", false)
        val websiteIsolationEnabled = startupPrefs.getBoolean(PREF_WEBSITE_ISOLATION, DEFAULT_WEBSITE_ISOLATION)
        val settings = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(true)
            .aboutConfigEnabled(aboutConfigEnabled)
            .fissionEnabled(websiteIsolationEnabled)
            .remoteDebuggingEnabled(DevToolsPrefs.isRemoteDebuggingEnabled(appContext))
            .extensionsWebAPIEnabled(true)
            .consoleOutput((appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
            .crashHandler(GeckoCrashService::class.java)
            .build()
        ignoreErrors { ExtensionBackup.applyPending(appContext) }
        ignoreErrors { CookieBackup.applyPending(appContext) }
        runtimeRef = GeckoRuntime.create(appContext, settings)
        disableTelemetry()
        applyFindColors()
        applyFontSize(appContext)
        applyForceZoom(appContext)
        applyColorFilter(appContext)
        ClintTranslations.applyPrefs(appContext)
        SecureDns.apply(appContext)
        PrivacyPrefs.applyGeckoPrefs(appContext)
        PerformancePrefs.applyGeckoPrefs(appContext)
        applyTrackingProtection(appContext)
        WebPush.install(appContext, runtime)
        PrivacyGuard.onRuntimeReady(appContext)
        ClintWebNotifications.install(appContext, runtime)
        runtime.webExtensionController.setExtensionProcessDelegate(extensionProcessDelegate)
        ClintExtensions.init(appContext, runtime)
        installExtension()
        main.postDelayed({ markReady() }, READY_TIMEOUT_MS)
        io.execute {
            ignoreErrors { loadRuntime() }
            ignoreErrors { "https://www.example.com/".toHttpUrlOrNull()?.topPrivateDomain() }
        }
    }

    private val telemetryOffBooleans = listOf(
        "datareporting.healthreport.uploadEnabled",
        "datareporting.policy.dataSubmissionEnabled",
        "datareporting.usage.uploadEnabled",
        "toolkit.telemetry.enabled",
        "toolkit.telemetry.unified",
        "toolkit.telemetry.archive.enabled",
        "toolkit.telemetry.newProfilePing.enabled",
        "toolkit.telemetry.shutdownPingSender.enabled",
        "toolkit.telemetry.updatePing.enabled",
        "toolkit.telemetry.bhrPing.enabled",
        "toolkit.telemetry.firstShutdownPing.enabled",
        "toolkit.telemetry.coverage.opt-out",
        "toolkit.coverage.opt-out",
        "browser.ping-centre.telemetry",
        "browser.discovery.enabled",
        "browser.crashReports.unsubmittedCheck.enabled",
        "browser.crashReports.unsubmittedCheck.autoSubmit2",
        "app.shield.optoutstudies.enabled",
        "app.normandy.enabled",
        "messaging-system.rsexperimentloader.enabled",
        "network.captive-portal-service.enabled",
        "network.connectivity-service.enabled"
    )

    private val telemetryOffStrings = mapOf(
        "toolkit.telemetry.server" to "data:,",
        "toolkit.telemetry.server_owner" to "",
        "toolkit.coverage.endpoint.base" to "",
        "datareporting.healthreport.about.reportUrl" to ""
    )

    private val findColorPrefs = mapOf(
        "ui.textHighlightBackground" to "#%06x".format(FIND_MATCH_RGB),
        "ui.textHighlightForeground" to "#000000",
        "ui.textSelectAttentionBackground" to "#%06x".format(FIND_CURRENT_RGB)
    )

    private fun applyFindColors() {
        findColorPrefs.forEach { (pref, value) ->
            ignoreErrors { GeckoPreferenceController.setGeckoPref(pref, value, GeckoPreferenceController.PREF_BRANCH_USER) }
        }
    }

    private fun disableTelemetry() {
        telemetryOffBooleans.forEach { pref ->
            ignoreErrors { GeckoPreferenceController.setGeckoPref(pref, false, GeckoPreferenceController.PREF_BRANCH_USER) }
        }
        telemetryOffStrings.forEach { (pref, value) ->
            ignoreErrors { GeckoPreferenceController.setGeckoPref(pref, value, GeckoPreferenceController.PREF_BRANCH_USER) }
        }
    }

    fun whenReady(action: () -> Unit) {
        if (isReady) {
            action()
            return
        }
        synchronized(waiters) { waiters.add(action) }
    }

    private fun markReady() {
        if (isReady) return
        isReady = true
        val list = synchronized(waiters) { ArrayList(waiters).also { waiters.clear() } }
        list.forEach { it() }
    }

    private fun installExtension() {
        runtime.webExtensionController.ensureBuiltIn(EXT_URI, EXT_ID).accept(
            { ext ->
                if (ext != null) {
                    extension = ext
                    ext.setMessageDelegate(backgroundDelegate, BG_APP)
                    synchronized(views) { views.values.toList() }.forEach { it.get()?.attachExtension(ext) }
                }
                markReady()
            },
            { markReady() }
        )
    }

    private val backgroundDelegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            bgPort = port
            port.setDelegate(object : WebExtension.PortDelegate {
                override fun onPortMessage(message: Any, port: WebExtension.Port) {
                    (message as? JSONObject)?.let { onBackgroundPortMessage(it) }
                }

                override fun onDisconnect(port: WebExtension.Port) {
                    if (bgPort !== port) return
                    bgPort = null
                    bundleInFlight = false
                    flushSyncWaiters()
                }
            })
        }

        override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any>? {
            val msg = message as? JSONObject ?: return null
            return when (msg.optString("k")) {
                "obs", "net" -> {
                    handleObservation(msg)
                    null
                }
                "tab" -> {
                    onTabInfo(msg.optString("n"), msg.optInt("tabId", -1), msg.optString("storeId"))
                    null
                }
                else -> null
            }
        }
    }

    private fun onBackgroundPortMessage(msg: JSONObject) {
        when (msg.optString("k")) {
            "ready" -> {
                pushConfig()
                pushBundle()
                flushUnsignedQueue()
                ClintExtensions.onBridgeReady()
            }
            "unsignedRes", "syncOk", "cookiesRes", "ckRes" -> rpc.resolve(msg.optInt("id"), msg)
            "bundleOk" -> {
                if (msg.optInt("seq") >= synchronized(this) { bundleSeq }) {
                    bundleInFlight = false
                    flushSyncWaiters()
                }
                markReady()
            }
        }
    }

    private fun postToBackground(msg: JSONObject) {
        main.post { bgPort?.postMessage(msg) }
    }

    fun registerView(view: ClintWebView) {
        views[view.session] = WeakReference(view)
        ClintExtensions.onSessionCreated(view.session)
        extension?.let { view.attachExtension(it) }
    }

    fun unregisterView(view: ClintWebView) {
        views.remove(view.session)
        tabByExt.entries.removeAll { it.value.get() === view || it.value.get() == null }
        pendingNonces.entries.removeAll { it.value.get() === view || it.value.get() == null }
    }

    fun setForeground(view: ClintWebView) {
        if (foregroundView?.get() !== view) foregroundView = WeakReference(view)
    }

    fun onAppForeground() {
        startedActivities++
        if (startedActivities != 1) return
        main.removeCallbacks(backgroundImageTrim)
        if (foregroundRespawns > MAX_FOREGROUND_RESPAWNS) foregroundRespawns = MAX_FOREGROUND_RESPAWNS
        scheduleExtensionRespawn()
        WebPush.connect()
    }

    fun onAppBackground() {
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
        if (startedActivities == 0) main.removeCallbacks(extensionRespawn)
    }

    private val extensionProcessDelegate = object : WebExtensionController.ExtensionProcessDelegate {
        override fun onDisabledProcessSpawning() {
            val now = SystemClock.elapsedRealtime()
            extensionSpawningDisabled = true
            spawningDisabledAt = now
            spawningDisabledInForeground = startedActivities > 0
            if (spawningDisabledInForeground) {
                if (now - lastExtensionRespawnAt > EXTENSION_STABLE_MS) foregroundRespawns = 0
                foregroundRespawns++
            }
            scheduleExtensionRespawn()
        }
    }

    private fun scheduleExtensionRespawn() {
        if (!extensionSpawningDisabled || startedActivities == 0) return
        main.removeCallbacks(extensionRespawn)
        if (!spawningDisabledInForeground) {
            main.post(extensionRespawn)
            return
        }
        if (foregroundRespawns > MAX_FOREGROUND_RESPAWNS) return
        val backoff = EXTENSION_RESPAWN_COOLDOWN_MS shl (foregroundRespawns - 1).coerceAtLeast(0)
        val wait = spawningDisabledAt + backoff - SystemClock.elapsedRealtime()
        main.postDelayed(extensionRespawn, wait.coerceAtLeast(0L))
    }

    private fun respawnExtensionProcess() {
        if (!extensionSpawningDisabled || startedActivities == 0 || runtimeRef == null) return
        extensionSpawningDisabled = false
        lastExtensionRespawnAt = SystemClock.elapsedRealtime()
        runtime.webExtensionController.enableExtensionProcessSpawning()
    }

    fun clearForeground(view: ClintWebView) {
        if (foregroundView?.get() === view) foregroundView = null
    }

    private fun <V : Any> ConcurrentHashMap<String, V>.capAt(limit: Int) {
        var excess = size - limit
        if (excess <= 0) return
        val iter = keys.iterator()
        while (excess > 0 && iter.hasNext()) {
            remove(iter.next())
            excess--
        }
    }

    fun trimMemory(level: Int) {
        if (runtimeRef == null) return
        if (level >= TRIM_MEMORY_BACKGROUND_LEVEL) runtimeJs = null
        when {
            level >= TRIM_MEMORY_MODERATE_LEVEL || level == RUNNING_CRITICAL -> clearImageCache()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && level >= TRIM_MEMORY_BACKGROUND_LEVEL -> {
                main.removeCallbacks(backgroundImageTrim)
                main.postDelayed(backgroundImageTrim, BACKGROUND_IMAGE_TRIM_DELAY_MS)
            }
        }
    }

    private fun clearImageCache() {
        val rt = runtimeRef ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTrimAt < TRIM_DEBOUNCE_MS) return
        lastTrimAt = now
        ignoreErrors { rt.storageController.clearData(StorageController.ClearFlags.IMAGE_CACHE) }
    }

    fun viewFor(session: GeckoSession?): ClintWebView? = session?.let { views[it]?.get() }

    fun noteNonce(nonce: String, view: ClintWebView) {
        val tab = pendingTabs.remove(nonce)
        if (tab != null) {
            bindTab(tab.first, tab.second, view)
        } else {
            pendingNonces[nonce] = WeakReference(view)
            pendingNonces.capAt(MAX_PENDING_BINDINGS)
        }
    }

    private fun onTabInfo(nonce: String, tabId: Int, storeId: String) {
        val view = pendingNonces.remove(nonce)?.get()
        if (view != null) {
            bindTab(tabId, storeId, view)
        } else {
            pendingTabs[nonce] = tabId to storeId
            pendingTabs.capAt(MAX_PENDING_BINDINGS)
        }
    }

    private fun bindTab(tabId: Int, storeId: String, view: ClintWebView) {
        if (tabId >= 0) {
            val queued = synchronized(queuedObservations) {
                tabByExt[tabId] = WeakReference(view)
                queuedObservations.remove(tabId)
            }
            queued?.forEach { handleObservation(it) }
        }
        if (storeId.isNotEmpty()) {
            view.cookieStoreId = storeId
            storeByProfile[view.profileId ?: ""] = storeId
        }
    }

    private fun viewForPage(pageUrl: String): ClintWebView? {
        if (pageUrl.isEmpty()) return null
        val matches = synchronized(views) {
            views.values.mapNotNull { ref -> ref.get()?.takeIf { it.url == pageUrl || it.rawUrl == pageUrl } }
        }
        val foreground = foregroundView?.get()
        return matches.firstOrNull { it === foreground } ?: matches.singleOrNull()
    }

    private fun siteOf(url: String?): String? =
        url?.toHttpUrlOrNull()?.let { it.topPrivateDomain() ?: it.host }

    private fun viewForSite(pageUrl: String): ClintWebView? {
        viewForPage(pageUrl)?.let { return it }
        val site = siteOf(pageUrl) ?: return null
        return foregroundView?.get()?.takeIf { siteOf(it.url) == site }
    }

    private fun resolveObservation(msg: JSONObject): ClintWebView? {
        val tabId = msg.optInt("tab", -1)
        if (tabId < 0) return viewForSite(msg.optString("page"))
        synchronized(queuedObservations) {
            tabByExt[tabId]?.get()?.let { return it }
            val queue = queuedObservations[tabId]
            if (queue != null) {
                if (queue.size < MAX_QUEUED_OBSERVATIONS) queue.add(msg)
                return null
            }
            if (queuedObservations.size >= MAX_QUEUED_OBSERVATION_TABS) {
                queuedObservations.remove(queuedObservations.keys.first())
            }
            queuedObservations[tabId] = mutableListOf(msg)
        }
        main.postDelayed({ releaseQueuedObservations(tabId) }, OBSERVATION_BIND_GRACE_MS)
        return null
    }

    private fun releaseQueuedObservations(tabId: Int) {
        val queued = synchronized(queuedObservations) { queuedObservations.remove(tabId) } ?: return
        io.execute {
            queued.forEach { msg ->
                ignoreErrors {
                    val view = tabByExt[tabId]?.get() ?: viewForPage(msg.optString("page"))
                    if (view != null) deliverObservation(view, msg)
                }
            }
        }
    }

    private fun deliverNetwork(view: ClintWebView, msg: JSONObject) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        if (!prefs[DevToolsPrefs.ENABLED]) return
        if (msg.optString("ph") == "nav") {
            val preserve = prefs[DevToolsPrefs.PRESERVE_LOG]
            main.post { view.devTools.onNavigationStarted(preserve) }
            return
        }
        main.post {
            GeckoNetworkCapture.parse(msg, view.devTools.nextNetworkId())?.let { view.devTools.addNetwork(it) }
        }
    }

    private fun deliverObservation(view: ClintWebView, msg: JSONObject) {
        if (msg.optString("k") == "net") {
            deliverNetwork(view, msg)
            return
        }
        val client = view.webViewClient ?: return
        val headers = LinkedHashMap<String, String>()
        msg.optJSONObject("h")?.let { h -> h.keys().forEach { k -> headers[k] = h.optString(k) } }
        val request = ClintRequest.fromExtension(
            msg.optString("u"),
            msg.optString("mt", "GET"),
            msg.optString("t", "other"),
            headers,
            msg.optString("ct").takeIf { it.isNotBlank() }
        )
        val page = msg.optString("page").takeIf { it.isNotEmpty() && msg.optInt("tab", -1) >= 0 }
        client.onMediaObserved(request, page)
    }

    private fun handleObservation(msg: JSONObject) {
        io.execute {
            ignoreErrors { resolveObservation(msg)?.let { deliverObservation(it, msg) } }
        }
    }

    fun pushConfig() {
        val cfg = runCatching { configProvider?.invoke() }.getOrNull() ?: return
        postToBackground(JSONObject().put("k", "cfg").put("cfg", cfg))
    }

    fun setScript(id: String, code: String?, topOnly: Boolean = false) {
        val changed = synchronized(scripts) {
            if (code == null) scripts.remove(id) != null
            else {
                val prev = scripts[id]
                scripts[id] = ScriptEntry(code, topOnly)
                prev == null || prev.code != code || prev.topOnly != topOnly
            }
        }
        if (changed) scheduleBundle()
    }

    fun setVideoTakeover(takeSite: Boolean?) {
        if (videoTakeoverSite == takeSite) return
        videoTakeoverSite = takeSite
        scheduleBundle()
    }

    fun registerInterface(name: String, obj: Any) {
        val names = interfaceMethodNames.getOrPut(obj.javaClass) {
            obj.javaClass.methods.filter { it.isAnnotationPresent(JavascriptInterface::class.java) }.map { it.name }.distinct()
        }
        if (specs.put(name, names) != names) scheduleBundle()
    }

    fun bridgeMethod(type: Class<*>, name: String, arity: Int): Method? {
        val key = BridgeMethodKey(type, name, arity)
        bridgeMethods[key]?.let { return it }
        val method = type.methods.firstOrNull {
            it.name == name && it.parameterTypes.size == arity && it.isAnnotationPresent(JavascriptInterface::class.java)
        } ?: return null
        method.isAccessible = true
        bridgeMethods[key] = method
        return method
    }

    fun syncThen(action: () -> Unit) {
        val fired = AtomicBoolean(false)
        val run: () -> Unit = { if (fired.compareAndSet(false, true)) action() }
        if (synchronized(this) { bundleScheduled } || bundleInFlight) {
            synchronized(syncWaiters) { syncWaiters.add(run) }
            main.postDelayed({ run() }, SYNC_TIMEOUT_MS)
            return
        }
        val id = rpc.open(SYNC_TIMEOUT_MS) { main.post { run() } }
        main.post {
            val port = bgPort
            if (port == null) rpc.resolve(id, null)
            else port.postMessage(JSONObject().put("k", "sync").put("id", id))
        }
    }

    private fun flushSyncWaiters() {
        val list = synchronized(syncWaiters) { ArrayList(syncWaiters).also { syncWaiters.clear() } }
        list.forEach { task -> main.post { task() } }
    }

    fun scheduleBundle() {
        synchronized(this) {
            if (bundleScheduled) return
            bundleScheduled = true
        }
        main.postDelayed({
            synchronized(this) { bundleScheduled = false }
            pushBundle()
        }, 150)
    }

    private fun pushBundle() {
        if (bgPort == null) return
        io.execute {
            val (code, page) = runCatching { buildBundle() to buildPageBundle() }.getOrNull() ?: return@execute
            val seq = synchronized(this) { ++bundleSeq }
            bundleInFlight = true
            postToBackground(JSONObject().put("k", "bundle").put("seq", seq).put("code", code).put("page", page))
        }
    }

    private fun loadAsset(name: String): String =
        appContext.assets.open("JavaScript/$name").bufferedReader().use { it.readText() }

    private fun loadRuntime(): String =
        runtimeJs ?: listOf(
            "frame_guard.js", "clint_runtime.js", "readability.js", "media_scanner.js",
            "devtools_storage.js", "devtools_dom.js", "page_snapshot.js", "video_takeover.js"
        ).joinToString("\n") { loadAsset(it) }.also { runtimeJs = it }

    private fun buildBundle(): String {
        val cfg = JSONObject()
        val ifaces = JSONArray()
        for ((name, methods) in specs) {
            ifaces.put(JSONObject().put("n", name).put("m", JSONArray(methods)))
        }
        cfg.put("ifaces", ifaces)

        colorFilter?.let { cfg.put("cfx", JSONObject(it.toString())) }
        videoTakeoverSite?.let { cfg.put("vt", JSONObject().put("site", it)) }


        val json = cfg.toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
        return "(function(){var CFG=$json;\n${loadRuntime()}\n})();"
    }

    private fun buildPageBundle(): String {
        val entries = synchronized(scripts) { scripts.values.toList() }
        if (entries.isEmpty()) return ""
        val dsx = JSONArray()
        ignoreErrors {
            SitePermissionManager.getAllByType(appContext, SitePermissionDatabase.TYPE_DATA_SAVER_EXCEPTION).forEach { dsx.put(it.first) }
        }
        DataSaverSiteException.overrideSite?.let { dsx.put(it) }
        val body = entries.joinToString("\n") { entry ->
            val guardedCode = "try{\n${entry.code}\n}catch(e){}"
            if (entry.topOnly) "if(isTop){$guardedCode}" else guardedCode
        }
        return "(function(){var DSX=$dsx;\n${loadAsset("frame_guard.js")}\n${loadAsset("page_scripts_prelude.js")}\n" +
            "if(isGuardedFrame())return;\n$body\n})();"
    }

    fun cookiesAsync(url: String, storeId: String?, callback: (String) -> Unit) {
        if (bgPort == null) {
            main.post { callback("") }
            return
        }
        val id = rpc.open(COOKIES_TIMEOUT_MS) { reply -> callback(reply?.optString("cookie") ?: "") }
        val msg = JSONObject().put("k", "cookies").put("id", id).put("url", url)
        if (!storeId.isNullOrEmpty()) msg.put("storeId", storeId)
        postToBackground(msg)
    }

    fun cookieOpAsync(op: String, url: String, storeId: String?, payload: JSONObject?, callback: (Any?) -> Unit) {
        if (bgPort == null) {
            main.post { callback(null) }
            return
        }
        val id = rpc.open(COOKIE_OP_TIMEOUT_MS) { reply -> callback(reply?.opt("res")?.takeIf { it !== JSONObject.NULL }) }
        val msg = JSONObject().put("k", "ck").put("id", id).put("op", op).put("url", url)
        if (!storeId.isNullOrEmpty()) msg.put("storeId", storeId)
        payload?.keys()?.forEach { key -> msg.put(key, payload.get(key)) }
        postToBackground(msg)
    }

    fun allowScriptedFullscreen(action: () -> Unit) {
        val pref = "full-screen-api.allow-trusted-requests-only"
        val done = AtomicBoolean(false)
        val run = { if (done.compareAndSet(false, true)) action() }
        main.removeCallbacks(restoreFullscreenGate)
        runCatching {
            GeckoPreferenceController.setGeckoPref(pref, false, GeckoPreferenceController.PREF_BRANCH_USER)
                .accept({ main.post(run) }, { main.post(run) })
        }.onFailure { main.post(run) }
        main.postDelayed(run, 600)
        main.postDelayed(restoreFullscreenGate, 2000)
    }

    private val restoreFullscreenGate = Runnable {
        ignoreErrors { GeckoPreferenceController.clearGeckoUserPref("full-screen-api.allow-trusted-requests-only") }
    }

    fun installUnsignedAsync(path: String, callback: (JSONObject?) -> Unit) {
        main.post {
            val msg = JSONObject().put("k", "unsigned").put("path", path)
            val id = rpc.open(UNSIGNED_INSTALL_TIMEOUT_MS) { reply ->
                if (reply == null) unsignedQueue.remove(msg)
                callback(reply?.optJSONObject("res"))
            }
            msg.put("id", id)
            val port = bgPort
            if (port != null) port.postMessage(msg) else unsignedQueue.add(msg)
        }
    }

    private fun flushUnsignedQueue() {
        val port = bgPort ?: return
        val pending = ArrayList(unsignedQueue)
        unsignedQueue.clear()
        pending.forEach { port.postMessage(it) }
    }

    fun cookieStoreFor(profileId: String?): String? = storeByProfile[profileId ?: ""]

    fun cookiesBlocking(url: String, profileId: String? = null): String {
        if (Looper.myLooper() == Looper.getMainLooper()) return ""
        val latch = CountDownLatch(1)
        var out = ""
        cookiesAsync(url, cookieStoreFor(profileId)) {
            out = it
            latch.countDown()
        }
        latch.await(3500, TimeUnit.MILLISECONDS)
        return out
    }

    fun clearAllData() {
        runtime.storageController.clearData(StorageController.ClearFlags.ALL)
    }

    fun isRuntimeReady(): Boolean = runtimeRef != null

    fun setRemoteDebugging(enabled: Boolean) {
        runtimeRef?.settings?.remoteDebuggingEnabled = enabled
    }

    fun clearData(flags: Long, onDone: () -> Unit) {
        if (flags and StorageController.ClearFlags.DOM_STORAGES != 0L) WebPush.forget { true }
        val started = runCatching {
            runtime.storageController.clearData(flags).accept({ onDone() }, { onDone() })
        }
        if (started.isFailure) onDone()
    }

    fun clearDataFromBaseDomain(baseDomain: String, flags: Long, onDone: () -> Unit) {
        if (flags and StorageController.ClearFlags.DOM_STORAGES != 0L) {
            WebPush.forget { registeredDomain(it) == baseDomain }
        }
        val started = runCatching {
            runtime.storageController.clearDataFromBaseDomain(baseDomain, flags).accept({ onDone() }, { onDone() })
        }
        if (started.isFailure) onDone()
    }

    fun clearCache() {
        runtime.storageController.clearData(StorageController.ClearFlags.ALL_CACHES)
    }

    fun clearContextData(contextId: String) {
        WebPush.forget { WebProfiles.ownsOrigin(contextId, it) }
        runtime.storageController.clearDataForSessionContext(contextId)
    }

    fun setCookiePolicy(policy: String) {
        val behavior = when (policy) {
            PrivacyPrefs.COOKIE_POLICY_ALLOW_ALL -> ContentBlocking.CookieBehavior.ACCEPT_ALL
            PrivacyPrefs.COOKIE_POLICY_BLOCK_THIRD_PARTY -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
            else -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        }
        val privateBehavior = if (behavior == ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY) {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
        } else {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        }
        ignoreErrors {
            runtime.settings.contentBlocking
                .setCookieBehavior(behavior)
                .setCookieBehaviorPrivateMode(privateBehavior)
        }
    }

    @Volatile
    var trackingProtectionLevel: String = PrivacyPrefs.DEFAULT_ETP_LEVEL
        private set

    val isTrackingProtectionEnabled: Boolean
        get() = trackingProtectionLevel != PrivacyPrefs.ETP_LEVEL_OFF

    fun blocksTrackingContent(isPrivate: Boolean): Boolean = when (trackingProtectionLevel) {
        PrivacyPrefs.ETP_LEVEL_STRICT -> true
        PrivacyPrefs.ETP_LEVEL_STANDARD -> isPrivate
        else -> false
    }

    fun applyTrackingProtection(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val level = PrivacyPrefs.etpLevel(prefs)
        val fingerprinting = prefs.getBoolean(
            PrivacyPrefs.FINGERPRINTING_PROTECTION,
            PrivacyPrefs.DEFAULT_FINGERPRINTING_PROTECTION
        )
        trackingProtectionLevel = level
        val categories = when (level) {
            PrivacyPrefs.ETP_LEVEL_STRICT -> ContentBlocking.AntiTracking.STRICT
            PrivacyPrefs.ETP_LEVEL_STANDARD -> ContentBlocking.AntiTracking.DEFAULT or ContentBlocking.AntiTracking.CRYPTOMINING
            else -> ContentBlocking.AntiTracking.NONE
        }
        val antiTracking = if (fingerprinting) {
            categories or ContentBlocking.AntiTracking.FINGERPRINTING
        } else {
            categories and ContentBlocking.AntiTracking.FINGERPRINTING.inv()
        }
        val etpLevel = when (level) {
            PrivacyPrefs.ETP_LEVEL_STRICT -> ContentBlocking.EtpLevel.STRICT
            PrivacyPrefs.ETP_LEVEL_STANDARD -> ContentBlocking.EtpLevel.DEFAULT
            else -> ContentBlocking.EtpLevel.NONE
        }
        val category = when (level) {
            PrivacyPrefs.ETP_LEVEL_STRICT -> ContentBlocking.EtpCategory.STRICT
            PrivacyPrefs.ETP_LEVEL_STANDARD -> ContentBlocking.EtpCategory.STANDARD
            else -> ContentBlocking.EtpCategory.CUSTOM
        }
        ignoreErrors {
            runtime.settings.contentBlocking
                .setEnhancedTrackingProtectionLevel(etpLevel)
                .setEnhancedTrackingProtectionCategory(category)
                .setAntiTracking(antiTracking)
                .setStrictSocialTrackingProtection(level == PrivacyPrefs.ETP_LEVEL_STRICT)
                .setEmailTrackerBlockingPrivateBrowsing(level != PrivacyPrefs.ETP_LEVEL_OFF)
        }
    }

    fun applyFontSize(context: Context) {
        val rt = runtimeRef ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val override = fontSizeOverride
        val auto = override == null && AccessibilityPrefs.autoFontSize(prefs)
        val percent = override ?: AccessibilityPrefs.fontSizePercent(prefs)
        ignoreErrors {
            rt.settings.setAutomaticFontSizeAdjustment(auto)
            if (!auto) rt.settings.setFontSizeFactor(percent / 100f)
        }
    }

    fun applyForceZoom(context: Context) {
        val rt = runtimeRef ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val enabled = AccessibilityPrefs.forceZoom(prefs)
        ignoreErrors { rt.settings.setForceUserScalableEnabled(enabled) }
    }

    @Volatile
    private var colorFilter: JSONObject? = null

    fun applyColorFilter(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = AccessibilityPrefs.colorFilter(prefs)
        val next = if (mode == AccessibilityPrefs.COLOR_FILTER_OFF) null else {
            JSONObject().put("m", mode).also {
                if (mode == AccessibilityPrefs.COLOR_FILTER_MONOCHROME) {
                    it.put("t", colorFilterTint(context, prefs))
                }
                if (AccessibilityPrefs.colorFilterKeepImages(prefs)) it.put("i", true)
            }
        }
        if (next?.toString() == colorFilter?.toString()) return
        colorFilter = next
        scheduleBundle()
        val message = next ?: JSONObject()
        synchronized(views) { views.values.toList() }.forEach { it.get()?.applyColorFilter(message) }
    }

    private fun colorFilterTint(context: Context, prefs: SharedPreferences): JSONArray {
        val theme = prefs[AppearancePrefs.THEME]
        val primary = runCatching {
            resolveThemeChrome(
                context,
                if (ThemeMode.isLight(theme)) "light" else "dark",
                prefs[AppearancePrefs.ACCENT],
                prefs[AppearancePrefs.INTENSITY]
            ).primary
        }.getOrDefault(0xFF3F6FD8.toInt())
        return JSONArray()
            .put(Color.red(primary) / 255.0)
            .put(Color.green(primary) / 255.0)
            .put(Color.blue(primary) / 255.0)
    }

    fun setDarkMode(mode: Int) {
        runtime.settings.preferredColorScheme = when (mode) {
            1 -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            2 -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
            else -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
        }
    }
}
