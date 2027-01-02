package com.jhaiian.clint.browser.webview

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.BrowserHosts
import com.jhaiian.clint.browser.home.CLINT_HOME_URL
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.browser.longshot.LongShot
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.media.MediaPlaybackController
import com.jhaiian.clint.media.TabAudioState
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import org.json.JSONArray
import org.json.JSONObject
import com.jhaiian.clint.shortcuts.WebAppManifest
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.BasicSelectionActionDelegate
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.PanZoomController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContextWrapper
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Toast
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.dialogs.ColorPickerRequest
import com.jhaiian.clint.browser.dialogs.DateTimePickerRequest
import com.jhaiian.clint.browser.dialogs.SelectPickerOption
import com.jhaiian.clint.crash.GeckoCrashReports
import com.jhaiian.clint.devtools.DevToolsPrefs
import com.jhaiian.clint.devtools.DevToolsSession
import com.jhaiian.clint.downloads.ResponseDownloads
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.privacy.IncognitoKeyboard
import com.jhaiian.clint.translation.ClintTranslations
import com.jhaiian.clint.translation.PageTranslator

typealias PromptResponse = GeckoSession.PromptDelegate.PromptResponse

fun interface ClintDownloadListener {
    fun onDownloadStart(url: String, userAgent: String, contentDisposition: String?, mimeType: String?, contentLength: Long)
}

class ClintWebView(
    context: Context,
    val isPrivate: Boolean = false,
    val profileId: String? = null,
    deferOpen: Boolean = false,
    adoptSession: GeckoSession? = null
) : FrameLayout(context) {

    val geckoView = object : GeckoView(context) {
        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
            val connection = super.onCreateInputConnection(outAttrs)
            if (isPrivate && IncognitoKeyboard.isEnabled(context)) {
                IncognitoKeyboard.apply(outAttrs)
            }
            return connection
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked != MotionEvent.ACTION_DOWN) return super.onTouchEvent(event)
            val downTime = event.downTime
            touchDownTime = downTime
            touchPullAllowed = null
            dragScrollAllowed = null
            if (this.session == null) {
                touchPullAllowed = false
                dragScrollAllowed = false
                return false
            }
            onTouchEventForDetailResult(event).accept(
                { detail ->
                    if (touchDownTime == downTime) {
                        touchPullAllowed = detail != null && allowsPullToRefresh(detail)
                        dragScrollAllowed = detail != null && allowsDragScroll(detail)
                    }
                },
                {
                    if (touchDownTime == downTime) {
                        touchPullAllowed = false
                        dragScrollAllowed = false
                    }
                }
            )
            return true
        }
    }
    private var touchDownTime = -1L
    private var touchPullAllowed: Boolean? = null
    private var dragScrollAllowed: Boolean? = false
    private var dragPointerId = MotionEvent.INVALID_POINTER_ID
    private var dragStartY = 0f
    private var dragLastY = 0f
    private var dragging = false
    private val dragTouchSlop = ViewConfiguration.get(context).scaledTouchSlop
    val session: GeckoSession
    val translator: PageTranslator
    private val cover = View(context).apply {
        visibility = View.GONE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val hideCoverRunnable = Runnable { hideCover() }
    private val detachDeactivateRunnable = Runnable {
        if (!destroyed && session.isOpen && !isAttachedToWindow && !isMediaPlaying) deactivateSession()
    }
    private var loadingBackground = 0
    private var coverEnabled = false
    private var initialCoverPending = true
    private var pagePainted = false
    private var surfaceComposited = false
    val settings = ClintWebSettings(this)

    var webViewClient: ClintWebViewClient? = null
    var webChromeClient: ClintWebChromeClient? = null
    var downloadListener: ClintDownloadListener? = null
    var contextMenuListener: ((ContextMenuInfo) -> Unit)? = null
    var scrollListener: ((Int, Int) -> Unit)? = null
    var dragScrollListener: ((Int) -> Unit)? = null
    var touchObserver: ((MotionEvent) -> Unit)? = null
    var motionListener: (() -> Unit)? = null
        set(value) {
            field = value
            session.compositorScrollDelegate = if (value == null) null else compositorScrollDelegate
        }
    var cookieStoreId: String? = null
    var selectPromptHandler: ((String, List<SelectPickerOption>, Boolean, (List<String>) -> Unit, () -> Unit) -> Unit)? = null
    var dateTimePromptHandler: ((DateTimePickerRequest) -> Unit)? = null
    var colorPromptHandler: ((ColorPickerRequest) -> Unit)? = null
    var autofillAllowed: Boolean = true
        set(value) {
            field = value
            geckoView.setAutofillEnabled(value)
            geckoView.importantForAutofill = if (value) {
                View.IMPORTANT_FOR_AUTOFILL_YES
            } else {
                View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            }
        }
    var clipboardPermissionHandler: ((String, (Boolean) -> Unit) -> Unit)? = null
    var clipboardDismissHandler: (() -> Unit)? = null
    var findRequestHandler: ((String) -> Unit)? = null

    @Volatile var rawUrl: String? = null
        private set
    private var currentUrl: String? = null
    private var currentTitle: String? = null
    private var lastFailedUrl: String? = null
    private var awaitingRealLoad = false
    private var loadStartedByUser = true
    private var homeShown = false
    val pageState = PageState()
    val progress: Int get() = pageState.progress
    var isSecure: Boolean = false
        private set
    var securityInfo: GeckoSession.ProgressDelegate.SecurityInformation? = null
        private set
    private var scrollYValue = 0
    private var destroyed = false
    private var extensionAttached = false
    private var lastSessionState: GeckoSession.SessionState? = null
    private var recoveryPending = false
    private var neverOpened = deferOpen
    private var paused = false
    private var backgrounded = false
    private var sessionDeactivated = false
    private var sessionActivated = false
    private val recentCrashes = ArrayDeque<Long>()
    private var crashLoop = false
    private var crashRestoreState: GeckoSession.SessionState? = null

    val url: String? get() = currentUrl
    val originalUrl: String? get() = currentUrl
    val title: String? get() = currentTitle
    val bridges = ConcurrentHashMap<String, Any>()
    val audioState = TabAudioState()
    val devTools = DevToolsSession()
    val isMediaPlaying: Boolean get() = MediaPlaybackController.isPlaying(this)

    private val evalRpc = PortRpc<String>()
    private val queuedEvals = ArrayList<JSONObject>()
    private var topPort: WebExtension.Port? = null
    private val ports = ArrayList<WebExtension.Port>()
    private val pendingPopups = ArrayList<ClintPopupWindow>()

    fun attachExtension(ext: WebExtension) {
        if (extensionAttached || destroyed) return
        extensionAttached = true
        session.webExtensionController.setMessageDelegate(ext, contentMessageDelegate, ClintGecko.CONTENT_APP)
    }

    private val contentMessageDelegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            val top = runCatching { port.sender.isTopLevel }.getOrDefault(false)
            ports.add(port)
            if (audioState.muted) port.postMessage(muteMessage(true))
            if (webViewClient?.isMediaCaptureEnabled() == true) port.postMessage(mediaScanMessage(false))
            port.setDelegate(object : WebExtension.PortDelegate {
                override fun onPortMessage(message: Any, port: WebExtension.Port) {}
                override fun onDisconnect(port: WebExtension.Port) {
                    ports.remove(port)
                    if (topPort === port) topPort = null
                }
            })
            if (top) {
                topPort = port
                val queued = ArrayList(queuedEvals)
                queuedEvals.clear()
                queued.forEach { port.postMessage(it) }
            }
        }

        override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any>? {
            val msg = message as? JSONObject ?: return null
            return when (msg.optString("k")) {
                "call" -> handleCall(msg)
                "evalRes" -> {
                    evalRpc.resolve(msg.optInt("id"), msg.optString("v"))
                    null
                }
                "media" -> {
                    webViewClient?.onPageMediaFound(msg)
                    null
                }
                "dt" -> {
                    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
                    if (prefs[DevToolsPrefs.ENABLED]) {
                        val raw = msg.optString("d")
                        val preserve = prefs[DevToolsPrefs.PRESERVE_LOG]
                        ClintGecko.main.post { devTools.handlePageMessage(raw, preserve) }
                    }
                    null
                }
                "nonce" -> {
                    ClintGecko.noteNonce(msg.optString("n"), this@ClintWebView)
                    null
                }
                else -> null
            }
        }
    }

    private fun handleCall(msg: JSONObject): GeckoResult<Any> {
        val result = GeckoResult<Any>()
        val iface = msg.optString("i")
        val method = msg.optString("m")
        val args = msg.optJSONArray("a") ?: JSONArray()
        ClintGecko.bridgeExecutor.execute {
            val out = JSONObject()
            ignoreErrors {
                val value = invokeBridge(iface, method, args)
                if (value != null) out.put("r", value)
            }
            result.complete(out)
        }
        return result
    }

    private fun invokeBridge(iface: String, method: String, args: JSONArray): Any? {
        val target = bridges[iface] ?: return null
        val m = ClintGecko.bridgeMethod(target.javaClass, method, args.length()) ?: return null
        val params = Array<Any?>(args.length()) { i ->
            val raw = args.opt(i)
            val isNull = raw == null || raw == JSONObject.NULL
            when (m.parameterTypes[i]) {
                String::class.java -> if (isNull) null else raw.toString()
                Boolean::class.javaPrimitiveType, Boolean::class.javaObjectType -> if (isNull) false else (raw as? Boolean ?: raw.toString().toBoolean())
                Int::class.javaPrimitiveType, Int::class.javaObjectType -> args.optInt(i)
                Long::class.javaPrimitiveType, Long::class.javaObjectType -> args.optLong(i)
                Double::class.javaPrimitiveType, Double::class.javaObjectType -> args.optDouble(i)
                Float::class.javaPrimitiveType, Float::class.javaObjectType -> args.optDouble(i).toFloat()
                else -> raw
            }
        }
        return m.invoke(target, *params)
    }

    fun addJavascriptInterface(obj: Any, name: String) {
        bridges[name] = obj
        ClintGecko.registerInterface(name, obj)
    }

    private fun muteMessage(muted: Boolean): JSONObject =
        JSONObject().put("k", "eval").put("code", TabMediaControl.muteScript(muted)).put("id", "")

    private fun mediaScanMessage(full: Boolean): JSONObject =
        JSONObject().put("k", "mediaScan").put("full", full)

    fun rescanMedia() {
        val message = mediaScanMessage(true)
        ArrayList(ports).forEach { ignoreErrors { it.postMessage(message) } }
    }

    fun setAudioMuted(muted: Boolean) {
        audioState.muted = muted
        MediaPlaybackController.applyNativeMute(this, muted)
        val message = muteMessage(muted)
        ArrayList(ports).forEach { ignoreErrors { it.postMessage(message) } }
    }

    fun reapplyAudioMute() {
        if (audioState.muted) MediaPlaybackController.applyNativeMute(this, true)
    }

    fun onMediaIdle() {
        if (!destroyed && session.isOpen && (paused || backgrounded || !isAttachedToWindow)) deactivateSession()
    }

    fun evaluateJavascript(script: String, callback: ((String?) -> Unit)?) {
        val id = callback?.let { evalRpc.open(5000, it).toString() }.orEmpty()
        dispatchToPage(JSONObject().put("k", "eval").put("code", script).put("id", id))
    }

    fun callPage(function: String, first: String, second: String) {
        dispatchToPage(JSONObject().put("k", "pageCall").put("f", function).put("a", first).put("x", second))
    }

    fun applyColorFilter(cfx: JSONObject) {
        dispatchToPage(JSONObject().put("k", "cfx").put("cfx", cfx))
    }

    fun broadcastScript(script: String) {
        val message = JSONObject().put("k", "eval").put("code", script).put("id", "")
        ArrayList(ports).forEach { ignoreErrors { it.postMessage(message) } }
    }

    fun broadcastVideo(call: String, name: String? = null, value: Any? = null) {
        val message = JSONObject().put("k", "video").put("f", call).put("a", name).put("x", value)
        ArrayList(ports).forEach { ignoreErrors { it.postMessage(message) } }
    }

    fun queryVideoSize(callback: (String?) -> Unit) {
        val id = evalRpc.open(1000, callback).toString()
        val message = JSONObject().put("k", "videoSize").put("id", id)
        ArrayList(ports).forEach { ignoreErrors { it.postMessage(message) } }
    }

    fun queryLinkText(callback: (String?) -> Unit) {
        val id = evalRpc.open(1500, callback).toString()
        dispatchToPage(JSONObject().put("k", "linkText").put("id", id))
    }

    fun queryGrabberLinks(callback: (String?) -> Unit) {
        val id = evalRpc.open(5000, callback).toString()
        dispatchToPage(JSONObject().put("k", "grab").put("id", id))
    }

    fun querySnapshot(callback: (String?) -> Unit) {
        val id = evalRpc.open(60000, callback).toString()
        dispatchToPage(JSONObject().put("k", "snapshot").put("id", id))
    }

    fun savePdf(callback: (InputStream?) -> Unit) {
        session.saveAsPdf().accept({ callback(it) }, { callback(null) })
    }

    fun querySource(callback: (String?) -> Unit) {
        val id = evalRpc.open(30000, callback).toString()
        dispatchToPage(JSONObject().put("k", "source").put("id", id))
    }

    fun queryDevTools(kind: String, request: String, callback: (String?) -> Unit) {
        val id = evalRpc.open(30000, callback).toString()
        dispatchToPage(JSONObject().put("k", kind).put("id", id).put("req", request))
    }

    fun extractReaderContent(callback: (String?) -> Unit) {
        val id = evalRpc.open(8000, callback).toString()
        dispatchToPage(JSONObject().put("k", "reader").put("id", id))
    }

    fun findInPage(query: String, flags: Int, callback: (GeckoSession.FinderResult?) -> Unit) {
        if (destroyed || !session.isOpen) {
            callback(null)
            return
        }
        session.finder.find(query, flags).accept(
            { result -> ClintGecko.main.post { callback(result) } },
            { ClintGecko.main.post { callback(null) } }
        )
    }

    fun clearFind() {
        if (destroyed || !session.isOpen) return
        session.finder.clear()
    }

    fun setFindDisplay(dimPage: Boolean) {
        if (destroyed || !session.isOpen) return
        var flags = GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL or GeckoSession.FINDER_DISPLAY_DRAW_LINK_OUTLINE
        if (dimPage) flags = flags or GeckoSession.FINDER_DISPLAY_DIM_PAGE
        session.finder.setDisplayFlags(flags)
    }

    fun scanPage(query: String, regex: Boolean, matchCase: Boolean, wholeWord: Boolean, callback: (String?) -> Unit) {
        val id = evalRpc.open(8000, callback).toString()
        dispatchToPage(
            JSONObject().put("k", "find").put("id", id).put("q", query)
                .put("regex", regex).put("mc", matchCase).put("ww", wholeWord)
        )
    }

    fun selectScanned(index: Int, callback: (Boolean) -> Unit) {
        val id = evalRpc.open(5000) { callback(it == "1") }.toString()
        dispatchToPage(JSONObject().put("k", "findGo").put("id", id).put("i", index))
    }

    fun clearScanned() {
        dispatchToPage(JSONObject().put("k", "findClear"))
    }

    private fun dispatchToPage(msg: JSONObject) {
        val port = topPort
        if (port != null) {
            port.postMessage(msg)
        } else {
            if (queuedEvals.size >= 20) queuedEvals.removeAt(0)
            queuedEvals.add(msg)
        }
    }

    fun loadUrl(url: String) {
        if (!destroyed) doLoad(url)
    }

    fun loadUrlReplacingHistory(url: String) {
        if (!destroyed) doLoad(url, replace = true)
    }

    fun loadUrlDeferred(url: String) {
        ClintGecko.main.post { loadUrl(url) }
    }

    fun loadHtml(html: String) {
        ClintGecko.whenReady {
            if (destroyed) return@whenReady
            ensureOpen()
            val encoded = Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            session.load(GeckoSession.Loader().uri(ERROR_PAGE_PREFIX + encoded))
        }
    }

    private fun doLoad(url: String, replace: Boolean = false) {
        if (isClintHomeUrl(url)) {
            showHome(replace)
            return
        }
        if (LongShot.isLongShotUrl(url)) {
            showLongShot(replace = replace)
            return
        }
        if (ClintExtensions.parentalControlsActive()) {
            val uri = Uri.parse(url)
            if (ClintExtensions.isExtensionPageUrl(uri) &&
                !ClintExtensions.isPageApproved(this, uri)
            ) {
                ClintExtensions.requestPageAccess(this, uri)
                return
            }
        }
        lastFailedUrl = null
        crashRestoreState = null
        awaitingRealLoad = true
        if (!pagePainted) showCover()
        ensureOpen()
        if (replace) session.load(GeckoSession.Loader().uri(url).flags(GeckoSession.LOAD_FLAGS_REPLACE_HISTORY)) else session.loadUri(url)
    }

    private fun showHome(replace: Boolean = false) {
        homeShown = true
        pagePainted = false
        awaitingRealLoad = false
        currentUrl = CLINT_HOME_URL
        rawUrl = "about:blank"
        currentTitle = context.getString(R.string.new_tab)
        lastFailedUrl = null
        ensureOpen()
        if (replace) session.load(GeckoSession.Loader().uri("about:blank").flags(GeckoSession.LOAD_FLAGS_REPLACE_HISTORY)) else session.loadUri("about:blank")
        ClintGecko.main.post {
            if (destroyed) return@post
            webViewClient?.onPageStarted(this, CLINT_HOME_URL)
            webChromeClient?.onReceivedTitle(this, currentTitle.orEmpty())
            pageState.onFinished()
            webViewClient?.onPageFinished(this, CLINT_HOME_URL)
        }
    }

    private fun showLongShot(replace: Boolean) {
        lastFailedUrl = null
        awaitingRealLoad = true
        ensureOpen()
        val loader = GeckoSession.Loader().uri(LongShot.page(context))
        if (replace) loader.flags(GeckoSession.LOAD_FLAGS_REPLACE_HISTORY)
        session.load(loader)
    }

    fun reload(bypassCache: Boolean = false) {
        if (isClintHomeUrl(currentUrl)) return
        if (recoverIfNeeded()) return
        if (destroyed || !session.isOpen) return
        if (restoreAfterCrash()) return
        if (LongShot.isLongShotUrl(currentUrl)) {
            showLongShot(replace = true)
            return
        }
        if (bypassCache) session.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE) else session.reload()
    }

    fun stopLoading() {
        if (!destroyed && session.isOpen) session.stop()
        pageState.onStopped()
    }

    fun onBlockedLoadDismissed() {
        awaitingRealLoad = false
    }

    fun restoreUrlAfterDeniedLoad() {
        awaitingRealLoad = false
        val current = currentUrl
        if (!current.isNullOrEmpty()) webViewClient?.onTabUrlRestored(this, current)
    }

    fun canGoBack(): Boolean = pageState.canGoBack
    fun canGoForward(): Boolean = pageState.canGoForward
    fun goBack() {
        if (!destroyed && session.isOpen) session.goBack()
    }

    fun goForward() {
        if (!destroyed && session.isOpen) session.goForward()
    }

    fun onResume() {
        if (destroyed) return
        paused = false
        backgrounded = false
        ClintGecko.setForeground(this)
        if (recoverIfNeeded()) return
        if (!session.isOpen) return
        activateSession()
    }

    fun onPause() {
        paused = true
        ClintGecko.clearForeground(this)
        if (destroyed || !session.isOpen) return
        if (!sessionDeactivated) session.setFocused(false)
        if (!isMediaPlaying) deactivateSession()
    }

    fun onBackground() {
        backgrounded = true
        ClintGecko.clearForeground(this)
        if (destroyed || !session.isOpen) return
        if (!sessionDeactivated) session.setFocused(false)
        if (!isMediaPlaying) deactivateSession()
    }

    private fun activateSession() {
        if (sessionDeactivated || !sessionActivated) {
            sessionDeactivated = false
            sessionActivated = true
            session.setActive(true)
            session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
        }
        session.setFocused(true)
    }

    private fun deactivateSession() {
        if (sessionDeactivated) return
        sessionDeactivated = true
        sessionActivated = false
        session.setActive(false)
        session.setPriorityHint(GeckoSession.PRIORITY_DEFAULT)
    }

    fun setLoadingBackground(color: Int, enabled: Boolean) {
        loadingBackground = color
        coverEnabled = enabled
        if (!enabled) hideCover()
        cover.setBackgroundColor(color)
        setBackgroundColor(color)
        geckoView.setBackgroundColor(color)
        if (!surfaceComposited) coverSurface()
        if (enabled && color != 0 && initialCoverPending) {
            initialCoverPending = false
            showCover()
            removeCallbacks(hideCoverRunnable)
            postDelayed(hideCoverRunnable, 10000)
        }
    }

    private fun coverSurface() {
        if (destroyed || loadingBackground == 0) return
        surfaceComposited = false
        ignoreErrors { geckoView.coverUntilFirstPaint(loadingBackground) }
    }

    private fun showCover() {
        if (destroyed || !coverEnabled || loadingBackground == 0) return
        removeCallbacks(hideCoverRunnable)
        cover.animate().cancel()
        cover.alpha = 1f
        cover.visibility = View.VISIBLE
        postDelayed(hideCoverRunnable, 4000)
    }

    private fun hideCover() {
        removeCallbacks(hideCoverRunnable)
        if (cover.visibility != View.VISIBLE) return
        cover.animate().cancel()
        cover.animate().alpha(0f).setDuration(120).withEndAction {
            cover.visibility = View.GONE
            cover.alpha = 1f
        }.start()
    }

    fun canHibernate(force: Boolean = false): Boolean =
        !destroyed && !isPrivate && session.isOpen && !recoveryPending &&
            lastSessionState != null && progress >= 100 && (force || !isAttachedToWindow) && !isMediaPlaying

    fun hibernate(force: Boolean = false): Boolean {
        if (!canHibernate(force)) return false
        recoveryPending = true
        pagePainted = false
        topPort = null
        ports.clear()
        queuedEvals.clear()
        ClintGecko.clearForeground(this)
        MediaPlaybackController.onViewReleased(this)
        ignoreErrors { geckoView.releaseSession() }
        ignoreErrors { session.close() }
        return true
    }

    fun clearHistory() {
        if (destroyed || !session.isOpen) return
        session.purgeHistory()
    }

    fun clearCache(includeDiskFiles: Boolean = true) {
        if (!isPrivate) ClintGecko.clearCache()
    }

    fun applyUserAgentOverride(userAgent: String?) {
        if (destroyed) return
        session.settings.userAgentOverride = userAgent
    }

    fun applyDesktopMode(enabled: Boolean) {
        session.settings.userAgentMode =
            if (enabled) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        session.settings.viewportMode =
            if (enabled) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
    }

    private var pendingThumbnails = 0

    fun captureBitmap(callback: (Bitmap?) -> Unit) {
        val result = runCatching { geckoView.capturePixels() }.getOrNull()
        if (result == null) {
            callback(null)
            return
        }
        pendingThumbnails++
        fun finish(bitmap: Bitmap?) {
            pendingThumbnails--
            callback(bitmap)
        }
        result.accept({ bmp -> finish(bmp) }, { finish(null) })
    }

    fun copyPage(target: Bitmap, onResult: (Boolean) -> Unit) {
        val display = (session as? ClintSession)?.pageDisplay
        if (display == null || pendingThumbnails > 0 || cover.visibility == View.VISIBLE) {
            onResult(false)
            return
        }
        display.screenshot().bitmap(target).capture().accept({ onResult(true) }, { onResult(false) })
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        removeCallbacks(hideCoverRunnable)
        ClintGecko.main.removeCallbacks(detachDeactivateRunnable)
        evalRpc.clear()
        queuedEvals.clear()
        pendingPopups.toList().forEach { it.decline() }
        pendingPopups.clear()
        ports.clear()
        topPort = null
        bridges.clear()
        lastSessionState = null
        crashRestoreState = null
        MediaPlaybackController.onViewReleased(this)
        ClintGecko.clearForeground(this)
        ClintGecko.unregisterView(this)
        ClintExtensions.onSessionDestroyed(session)
        ClintGecko.extension?.takeIf { extensionAttached }?.let { ext ->
            ignoreErrors { session.webExtensionController.setMessageDelegate(ext, null, ClintGecko.CONTENT_APP) }
        }
        ignoreErrors { geckoView.releaseSession() }
        ignoreErrors { session.close() }
        ignoreErrors {
            session.contentDelegate = null
            session.contentBlockingDelegate = null
            session.navigationDelegate = null
            session.progressDelegate = null
            session.permissionDelegate = null
            session.promptDelegate = null
            session.scrollDelegate = null
            session.mediaSessionDelegate = null
            session.selectionActionDelegate = null
            session.translationsSessionDelegate = null
        }
        webViewClient = null
        webChromeClient = null
        downloadListener = null
        contextMenuListener = null
        scrollListener = null
        dragScrollListener = null
        touchObserver = null
        motionListener = null
        selectPromptHandler = null
        dateTimePromptHandler = null
        colorPromptHandler = null
        clipboardPermissionHandler = null
        clipboardDismissHandler = null
        findRequestHandler = null
        removeAllViews()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ClintGecko.main.removeCallbacks(detachDeactivateRunnable)
        coverSurface()
        paused = false
        if (!destroyed && !(isWindowActive() && recoverIfNeeded()) && session.isOpen) {
            activateSession()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE && isAttachedToWindow) recoverIfNeeded()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        ClintGecko.main.removeCallbacks(detachDeactivateRunnable)
        if (!destroyed && session.isOpen) ClintGecko.main.postDelayed(detachDeactivateRunnable, DETACH_DEACTIVATE_DELAY_MS)
    }

    private var dynamicToolbarMaxHeight = 0
    private var dynamicToolbarClipping = 0

    fun setDynamicToolbar(maxHeight: Int, clipping: Int) {
        val max = maxHeight.coerceAtLeast(0)
        val clip = clipping.coerceIn(-max, 0)
        if (max != dynamicToolbarMaxHeight) {
            dynamicToolbarMaxHeight = max
            dynamicToolbarClipping = 0
            ignoreErrors { geckoView.setDynamicToolbarMaxHeight(max) }
        }
        if (clip != dynamicToolbarClipping) {
            dynamicToolbarClipping = clip
            ignoreErrors { geckoView.setVerticalClipping(clip) }
        }
    }

    override fun canScrollVertically(direction: Int): Boolean =
        if (direction < 0) scrollYValue > 0 else true

    fun pullToRefreshVerdict(downTime: Long): Boolean? =
        if (downTime == touchDownTime) touchPullAllowed else null

    private fun allowsPullToRefresh(detail: PanZoomController.InputResultDetail): Boolean {
        if ((detail.scrollableDirections() and PanZoomController.SCROLLABLE_FLAG_TOP) != 0) return false
        return when (detail.handledResult()) {
            PanZoomController.INPUT_RESULT_HANDLED ->
                (detail.overscrollDirections() and PanZoomController.OVERSCROLL_FLAG_VERTICAL) != 0
            PanZoomController.INPUT_RESULT_UNHANDLED -> true
            else -> false
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        motionListener?.invoke()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        motionListener?.invoke()
        touchObserver?.invoke(ev)
        trackDragScroll(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun allowsDragScroll(detail: PanZoomController.InputResultDetail): Boolean {
        if (detail.handledResult() != PanZoomController.INPUT_RESULT_HANDLED) return false
        val vertical = PanZoomController.SCROLLABLE_FLAG_TOP or PanZoomController.SCROLLABLE_FLAG_BOTTOM
        return (detail.scrollableDirections() and vertical) != 0
    }

    private fun trackDragScroll(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragPointerId = ev.getPointerId(0)
                dragStartY = ev.rawY
                dragLastY = ev.rawY
                dragging = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> dragPointerId = MotionEvent.INVALID_POINTER_ID
            MotionEvent.ACTION_MOVE -> {
                if (dragPointerId == MotionEvent.INVALID_POINTER_ID || ev.pointerCount != 1 || ev.getPointerId(0) != dragPointerId) return
                val y = ev.rawY
                if (!dragging) {
                    if (kotlin.math.abs(y - dragStartY) < dragTouchSlop) return
                    dragging = true
                    dragLastY = y
                    return
                }
                val delta = (dragLastY - y).toInt()
                if (delta == 0) return
                dragLastY -= delta
                if (dragScrollAllowed != false) dragScrollListener?.invoke(delta)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragPointerId = MotionEvent.INVALID_POINTER_ID
                dragging = false
            }
        }
    }

    private fun mapUrl(raw: String?): String? {
        if (raw == null) return null
        rawUrl = raw
        if (raw == "about:blank") return if (homeShown) CLINT_HOME_URL else null
        if (LongShot.isPageUri(raw)) return LongShot.URL
        if (raw.startsWith(ERROR_PAGE_PREFIX) && lastFailedUrl != null) return lastFailedUrl
        return raw
    }

    var trackingPermission: GeckoSession.PermissionDelegate.ContentPermission? = null
        private set

    private var contentFullScreen = false

    internal var fullscreenVideo: MediaSession.ElementMetadata? = null
        private set

    internal fun onFullscreenVideo(metadata: MediaSession.ElementMetadata?) {
        fullscreenVideo = metadata
        webChromeClient?.onFullscreenVideo(this)
    }

    val hasTrackingProtectionException: Boolean
        get() = trackingPermission?.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW

    fun applyTrackingProtection() {
        ignoreErrors { session.settings.useTrackingProtection = ClintGecko.blocksTrackingContent(isPrivate) }
    }

    fun loadContentBlockingLog(onResult: (List<ContentBlockingController.LogEntry>) -> Unit) {
        val result = runCatching { ClintGecko.runtime.contentBlockingController.getLog(session) }.getOrNull()
        if (result == null) {
            onResult(emptyList())
            return
        }
        result.accept({ onResult(it.orEmpty()) }, { onResult(emptyList()) })
    }

    fun setTrackingProtectionException(exception: Boolean): Boolean {
        val permission = trackingPermission ?: return false
        val value = if (exception) {
            GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
        } else {
            GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
        }
        return runCatching { ClintGecko.runtime.storageController.setPermission(permission, value) }.isSuccess
    }

    private val navigationDelegate = object : GeckoSession.NavigationDelegate {
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean
        ) {
            if (url == "about:blank" && (awaitingRealLoad || recoveryPending || !session.isOpen)) return
            if (url != null && url != "about:blank") awaitingRealLoad = false
            val mapped = mapUrl(url) ?: return
            trackingPermission = perms.firstOrNull { it.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING }
            if (!isPrivate) ClintWebNotifications.reconcile(context, perms)
            currentUrl = mapped
            webViewClient?.doUpdateVisitedHistory(this@ClintWebView, mapped)
        }

        override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
            pageState.onCanGoBack(canGoBack)
        }

        override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
            pageState.onCanGoForward(canGoForward)
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny>? {
            if (LongShot.isLongShotAddress(request.uri)) return GeckoResult.fromValue(AllowOrDeny.DENY)
            if (crashRestoreState != null && request.uri == lastFailedUrl &&
                request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT
            ) {
                ClintGecko.main.post { restoreAfterCrash() }
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            if (ClintExtensions.isXpiUrl(request.uri) &&
                ClintExtensions.installFromWeb(request.uri)
            ) {
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            if (!request.isRedirect) loadStartedByUser = request.hasUserGesture || request.isDirectNavigation
            if (TorrentLinks.isMagnet(request.uri) && TorrentLinks.opensInClint(context)) {
                if (loadStartedByUser) webViewClient?.openMagnet(request.uri)
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            if (!request.isRedirect && request.hasUserGesture && webViewClient?.leavesLinkScope(request.uri) == true) {
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW) {
                return GeckoResult.fromValue(if (contentFullScreen) AllowOrDeny.DENY else AllowOrDeny.ALLOW)
            }
            val client = webViewClient ?: return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            val deny = runCatching {
                client.shouldOverrideUrlLoading(this@ClintWebView, Uri.parse(request.uri), request.isRedirect)
            }.getOrDefault(false)
            return GeckoResult.fromValue(if (deny) AllowOrDeny.DENY else AllowOrDeny.ALLOW)
        }

        override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
            val chrome = webChromeClient ?: return GeckoResult.fromValue(null)
            if (destroyed || contentFullScreen || !chrome.acceptsNewWindow(uri)) return GeckoResult.fromValue(null)
            val extensionsFirst = PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("popup_extensions_first", true)
            val trusted = extensionsFirst && ClintExtensions.hasRequestBlocker(isPrivate)
            val (popup, result) = createPopupWindow(uri, skipPrompt = trusted)
            chrome.onPopupWindow(popup)
            return result
        }

        override fun onLoadError(session: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? {
            val target = uri ?: return null
            val parsed = Uri.parse(target)
            val lookup = error.code == WebRequestError.ERROR_UNKNOWN_HOST
            if (webViewClient?.onReceivedError(this@ClintWebView, parsed, lookup) == true) return null
            lastFailedUrl = target
            return GeckoResult.fromValue(ClintErrorPage.build(context, target, error))
        }
    }

    private val progressDelegate = object : GeckoSession.ProgressDelegate {
        override fun onSessionStateChange(session: GeckoSession, sessionState: GeckoSession.SessionState) {
            lastSessionState = sessionState
        }

        override fun onPageStart(session: GeckoSession, url: String) {
            if (url == "about:blank" && (awaitingRealLoad || recoveryPending || !session.isOpen)) return
            pageState.onStarted()
            translator.reset()
            if (url.startsWith(ERROR_PAGE_PREFIX)) hideCover() else if (url != "about:blank" && !isClintHomeUrl(url) && !pagePainted) showCover()
            if (!url.startsWith(ERROR_PAGE_PREFIX)) lastFailedUrl = null
            val mapped = mapUrl(url) ?: return
            webViewClient?.onPageStarted(this@ClintWebView, mapped)
        }

        override fun onPageStop(session: GeckoSession, success: Boolean) {
            if ((awaitingRealLoad && (currentUrl.isNullOrEmpty() || isClintHomeUrl(currentUrl))) || recoveryPending || !session.isOpen) return
            pageState.onFinished()
            motionListener?.invoke()
            if (!isClintHomeUrl(currentUrl)) hideCover()
            webViewClient?.onPageFinished(this@ClintWebView, currentUrl.orEmpty())
        }

        override fun onProgressChange(session: GeckoSession, progress: Int) {
            pageState.onProgress(progress)
            motionListener?.invoke()
        }

        override fun onSecurityChange(session: GeckoSession, securityInfo: GeckoSession.ProgressDelegate.SecurityInformation) {
            isSecure = securityInfo.isSecure
            this@ClintWebView.securityInfo = securityInfo
        }
    }

    private val mediaDelegate = ClintMediaSessionDelegate(this)

    private val scrollDelegate = object : GeckoSession.ScrollDelegate {
        override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
            val old = scrollYValue
            scrollYValue = scrollY
            scrollListener?.invoke(scrollY, old)
        }
    }

    private val compositorScrollDelegate = object : GeckoSession.CompositorScrollDelegate {
        override fun onScrollChanged(session: GeckoSession, update: GeckoSession.ScrollPositionUpdate) {
            motionListener?.invoke()
        }
    }

    private val contentDelegate = object : GeckoSession.ContentDelegate {
        override fun onFocusRequest(session: GeckoSession) {
            if (ClintWebNotifications.wasJustOpened()) BrowserHosts.focus(this@ClintWebView)
        }

        override fun onFirstComposite(session: GeckoSession) {
            surfaceComposited = true
        }

        override fun onFirstContentfulPaint(session: GeckoSession) {
            if (!isClintHomeUrl(currentUrl)) {
                pagePainted = true
                hideCover()
            }
        }

        override fun onTitleChange(session: GeckoSession, title: String?) {
            if (LongShot.isSaveRequest(title)) {
                if (rawUrl?.startsWith(ERROR_PAGE_PREFIX) == true) LongShot.save(context, title.orEmpty())
                return
            }
            if (isClintHomeUrl(currentUrl)) return
            currentTitle = title.orEmpty()
            webChromeClient?.onReceivedTitle(this@ClintWebView, currentTitle.orEmpty())
        }

        override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
            contentFullScreen = fullScreen
            if (fullScreen) {
                webChromeClient?.onShowCustomView(this@ClintWebView, CustomViewCallback { session.exitFullScreen() })
            } else {
                fullscreenVideo = null
                webChromeClient?.onHideCustomView()
            }
        }

        override fun onContextMenu(
            session: GeckoSession,
            screenX: Int,
            screenY: Int,
            element: GeckoSession.ContentDelegate.ContextElement
        ) {
            contextMenuListener?.invoke(
                ContextMenuInfo(element.type, element.linkUri, element.srcUri, element.title, element.altText)
            )
        }

        override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
            val headers = response.headers
            fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, true) }?.value
            if (ResponseDownloads.isInline(response.uri) &&
                (response.body != null || !response.uri.startsWith("blob:", true))
            ) {
                if (!ResponseDownloads.save(context, response)) {
                    Toast.makeText(context, R.string.download_response_failed, Toast.LENGTH_SHORT).show()
                }
                return
            }
            ignoreErrors { response.body?.close() }
            if (ClintExtensions.isXpiMime(
                    header("Content-Type")?.substringBefore(';')?.trim(),
                    header("Content-Disposition"),
                    response.uri
                ) && ClintExtensions.installFromWeb(response.uri)
            ) return
            downloadListener?.onDownloadStart(
                response.uri,
                settings.userAgentString,
                header("Content-Disposition"),
                header("Content-Type")?.substringBefore(';')?.trim(),
                header("Content-Length")?.toLongOrNull() ?: -1L
            )
        }

        override fun onCloseRequest(session: GeckoSession) {
            webChromeClient?.onCloseWindow()
        }

        override fun onWebAppManifest(session: GeckoSession, manifest: JSONObject) {
            val base = currentUrl ?: return
            pageState.onManifest(WebAppManifest.parse(manifest, base))
        }

        override fun onCrash(session: GeckoSession) {
            GeckoCrashReports.onContentProcessGone(context, killed = false)
            markForRecovery()
        }

        override fun onKill(session: GeckoSession) {
            GeckoCrashReports.onContentProcessGone(context, killed = true)
            markForRecovery()
        }
    }

    private fun isWindowActive(): Boolean =
        isAttachedToWindow && windowVisibility == View.VISIBLE

    private fun markForRecovery() {
        if (destroyed) return
        val now = SystemClock.elapsedRealtime()
        while (recentCrashes.isNotEmpty() && now - recentCrashes.first() > CRASH_LOOP_WINDOW_MS) recentCrashes.removeFirst()
        recentCrashes.addLast(now)
        crashLoop = recentCrashes.size > MAX_AUTO_RECOVERIES
        recoveryPending = true
        ClintGecko.main.post {
            if (!destroyed && recoveryPending && isWindowActive()) recoverNow()
        }
    }

    private fun reopenSession() {
        neverOpened = false
        pagePainted = false
        contentFullScreen = false
        sessionDeactivated = false
        sessionActivated = false
        ignoreErrors { geckoView.releaseSession() }
        if (!session.isOpen) session.open(ClintGecko.runtime)
        geckoView.setSession(session)
        coverSurface()
        extensionAttached = false
        ClintGecko.registerView(this)
        ClintExtensions.onSessionReopened(session)
    }

    private fun recoverNow() {
        if (destroyed) return
        recoveryPending = false
        reopenSession()
        val target = currentUrl
        if (!target.isNullOrEmpty() && !isClintHomeUrl(target)) showCover()
        val state = lastSessionState
        if (crashLoop && !target.isNullOrEmpty() && !isClintHomeUrl(target)) {
            crashLoop = false
            showCrashedPage(target, state)
            activateSession()
            return
        }
        crashLoop = false
        awaitingRealLoad = !(target.isNullOrEmpty() || isClintHomeUrl(target))
        when {
            target.isNullOrEmpty() || isClintHomeUrl(target) -> session.loadUri("about:blank")
            LongShot.isLongShotUrl(target) -> showLongShot(replace = true)
            state != null -> session.restoreState(state)
            else -> session.loadUri(target)
        }
        activateSession()
    }

    private fun showCrashedPage(target: String, state: GeckoSession.SessionState?) {
        crashRestoreState = state
        lastFailedUrl = target
        awaitingRealLoad = false
        hideCover()
        session.load(GeckoSession.Loader().uri(ClintErrorPage.buildCrashed(context, target)))
    }

    private fun restoreAfterCrash(): Boolean {
        val state = crashRestoreState ?: return false
        if (destroyed || !session.isOpen) return false
        crashRestoreState = null
        awaitingRealLoad = true
        showCover()
        session.restoreState(state)
        return true
    }

    private fun ensureOpen() {
        if (destroyed || session.isOpen) return
        recoveryPending = false
        reopenSession()
    }

    private fun recoverIfNeeded(): Boolean {
        if (destroyed || neverOpened) return false
        if (recoveryPending || !session.isOpen) {
            recoverNow()
            return true
        }
        return false
    }

    private val permissionDelegate = ClintPermissionDelegate(this)

    private val promptDelegate = ClintPromptDelegate(this)

    private inner class ClipboardSelectionDelegate(activity: Activity) : BasicSelectionActionDelegate(activity) {
        private var pending: GeckoResult<AllowOrDeny>? = null

        private fun finish(result: GeckoResult<AllowOrDeny>, allow: Boolean) {
            if (pending !== result) return
            pending = null
            result.complete(if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
        }

        override fun onShowClipboardPermissionRequest(
            session: GeckoSession,
            permission: GeckoSession.SelectionActionDelegate.ClipboardPermission
        ): GeckoResult<AllowOrDeny>? {
            val handler = clipboardPermissionHandler ?: return super.onShowClipboardPermissionRequest(session, permission)
            pending?.let { finish(it, false) }
            val result = GeckoResult<AllowOrDeny>()
            pending = result
            handler(this@ClintWebView.url.orEmpty()) { allow -> finish(result, allow) }
            return result
        }

        override fun onDismissClipboardPermissionRequest(session: GeckoSession) {
            val result = pending
            if (result == null) {
                super.onDismissClipboardPermissionRequest(session)
                return
            }
            finish(result, false)
            clipboardDismissHandler?.invoke()
        }

        override fun onPrepareActionMode(actionMode: ActionMode, menu: Menu): Boolean {
            val changed = super.onPrepareActionMode(actionMode, menu)
            val selection = getSelection()
            val show = findRequestHandler != null && selection != null && selection.text.isNotBlank() &&
                (selection.flags and GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD) == 0
            val existing = menu.findItem(FIND_MENU_ID)
            if (show && existing == null) {
                menu.add(Menu.NONE, FIND_MENU_ID, FIND_MENU_ORDER, this@ClintWebView.context.getString(R.string.menu_find_in_page))
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
                return true
            }
            if (!show && existing != null) {
                menu.removeItem(FIND_MENU_ID)
                return true
            }
            return changed
        }

        override fun onActionItemClicked(actionMode: ActionMode, menuItem: MenuItem): Boolean {
            if (menuItem.itemId != FIND_MENU_ID) return super.onActionItemClicked(actionMode, menuItem)
            val text = getSelection()?.text?.replace(Regex("\\s+"), " ")?.trim()?.take(FIND_SELECTION_MAX_CHARS).orEmpty()
            clearSelection()
            if (text.isNotEmpty()) findRequestHandler?.invoke(text)
            return true
        }
    }

    private fun findActivity(): Activity? {
        var ctx: Context? = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    init {
        ClintGecko.init(context)
        session = adoptSession ?: ClintSession(sessionSettings(isPrivate, profileId))
        if (adoptSession != null) neverOpened = true
        session.contentDelegate = contentDelegate
        session.navigationDelegate = navigationDelegate
        session.progressDelegate = progressDelegate
        session.permissionDelegate = permissionDelegate
        session.promptDelegate = promptDelegate
        session.scrollDelegate = scrollDelegate
        session.mediaSessionDelegate = mediaDelegate
        session.contentBlockingDelegate = object : ContentBlocking.Delegate {}
        translator = PageTranslator(session) {
            ClintTranslations.offerHandler?.invoke(this@ClintWebView)
        }
        session.translationsSessionDelegate = translator.delegate
        findActivity()?.let { session.selectionActionDelegate = ClipboardSelectionDelegate(it) }
        autofillAllowed = !isPrivate
        if (!deferOpen && adoptSession == null) {
            session.open(ClintGecko.runtime)
            geckoView.setSession(session)
        }
        addView(geckoView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        addView(cover, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        if (!deferOpen && adoptSession == null) ClintGecko.registerView(this)
    }

    fun bindAdoptedSession(url: String, title: String?, loaded: Boolean, attempt: Int = 0) {
        if (destroyed || !neverOpened) return
        if (!session.isOpen) {
            if (attempt < ADOPT_MAX_ATTEMPTS) {
                ClintGecko.main.postDelayed({ bindAdoptedSession(url, title, loaded, attempt + 1) }, ADOPT_RETRY_MS)
            } else {
                neverOpened = false
                loadUrl(url)
            }
            return
        }
        neverOpened = false
        geckoView.setSession(session)
        ClintGecko.registerView(this)
        if (loaded) {
            rawUrl = url
            currentUrl = url
            pagePainted = true
            pageState.onFinished()
            hideCover()
            webViewClient?.doUpdateVisitedHistory(this, url)
            if (!title.isNullOrEmpty()) {
                currentTitle = title
                webChromeClient?.onReceivedTitle(this, title)
            }
        }
        if (isWindowActive() && !paused) activateSession() else if (paused && !isMediaPlaying) deactivateSession()
    }

    private fun trackPopup(popup: ClintPopupWindow) {
        pendingPopups.add(popup)
    }

    private fun createPopupWindow(uri: String, skipPrompt: Boolean): Pair<ClintPopupWindow, GeckoResult<GeckoSession>> {
        val result = GeckoResult<GeckoSession>()
        val popupSession = ClintSession(sessionSettings(isPrivate, profileId))
        lateinit var popup: ClintPopupWindow
        popup = ClintPopupWindow(
            url = uri,
            session = popupSession,
            isLoaded = false,
            skipPrompt = skipPrompt,
            titleProvider = { null },
            onAccept = {
                pendingPopups.remove(popup)
                result.complete(popupSession)
            },
            onDecline = {
                pendingPopups.remove(popup)
                result.complete(null)
            }
        )
        trackPopup(popup)
        return popup to result
    }

    companion object {
        fun sessionSettings(isPrivate: Boolean, profileId: String?): GeckoSessionSettings {
            val builder = GeckoSessionSettings.Builder()
                .usePrivateMode(isPrivate)
                .allowJavascript(true)
                .useTrackingProtection(ClintGecko.blocksTrackingContent(isPrivate))
            if (!profileId.isNullOrEmpty()) builder.contextId(profileId)
            return builder.build()
        }

        private const val ADOPT_RETRY_MS = 50L
        private const val ADOPT_MAX_ATTEMPTS = 40
        const val ERROR_PAGE_PREFIX = "data:text/html;charset=utf-8;base64,"
        private const val DETACH_DEACTIVATE_DELAY_MS = 500L
        private const val CRASH_LOOP_WINDOW_MS = 60000L
        private const val MAX_AUTO_RECOVERIES = 2
        private const val FIND_MENU_ID = 0x4C46
        private const val FIND_MENU_ORDER = 100
        private const val FIND_SELECTION_MAX_CHARS = 200
    }
}
