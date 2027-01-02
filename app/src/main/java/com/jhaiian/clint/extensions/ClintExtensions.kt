package com.jhaiian.clint.extensions

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jhaiian.clint.R
import com.jhaiian.clint.app.ClintApplication
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.parental.ParentalGateRequest
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import com.jhaiian.clint.util.set
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.Image
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtension.InstallException.ErrorCodes
import org.mozilla.geckoview.WebExtensionController
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicInteger
import androidx.preference.PreferenceManager
import com.jhaiian.clint.profiles.ActiveProfile
import java.io.File
import org.json.JSONObject

object ClintExtensions {

    const val BUILT_IN_ID = "clint@jhaiian.com"
    const val STORE_URL = "https://addons.mozilla.org/android/"
    private const val PINNED_PREF = "pinned_extensions"
    private const val BUTTON_PINNED_PREF = "extensions_button_pinned"
    private const val POPUP_APPROVAL_MS = 5000L
    private const val AUTO_UPDATE_INTERVAL_MS = 12L * 60 * 60 * 1000
    private const val AUTO_UPDATE_DELAY_MS = 15_000L

    internal lateinit var appContext: Context
        private set
    private var controller: WebExtensionController? = null
    private val main = Handler(Looper.getMainLooper())

    val extensions = mutableStateListOf<ExtensionInfo>()
    val icons = mutableStateMapOf<String, ImageBitmap>()
    val actionIcons = mutableStateMapOf<String, ImageBitmap>()

    var loaded by mutableStateOf(false)
        private set
    var pinnedIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var buttonPinned by mutableStateOf(false)
        private set
    var checkingAll by mutableStateOf(false)
        private set
    var autoUpdate by mutableStateOf(true)
        private set
    var autoUpdateWifiOnly by mutableStateOf(true)
        private set
    var busyIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var modal by mutableStateOf<ExtensionModal?>(null)
        private set
    private var actionVersion by mutableIntStateOf(0)
    var installsInFlight by mutableIntStateOf(0)
        private set
    private var unsignedPromptAt = 0L
    private var unsignedRestored = false
    private var autoUpdateScheduled = false
    private var silentUpdateId: String? = null

    private val popupApprovals = HashMap<String, Long>()
    private val approvedPages = WeakHashMap<Any, String>()

    @Volatile var tabHost: ExtensionTabHost? = null
    @Volatile var tabHostOwner: Any? = null

    private val modalQueue = ArrayDeque<ExtensionModal>()
    private val hosts = ArrayList<Any>()
    var activeHost by mutableStateOf<Any?>(null)
        private set

    private val defaultActions = HashMap<String, WebExtension.Action>()
    private val browserActionIds = HashSet<String>()
    private val downloadIds = AtomicInteger(1)
    private val sessionActions = WeakHashMap<GeckoSession, HashMap<String, WebExtension.Action>>()
    private val sessionIcons = WeakHashMap<GeckoSession, HashMap<String, ImageBitmap>>()
    private val sessions = WeakHashMap<GeckoSession, Boolean>()
    private var activeSession: GeckoSession? = null
    private var refreshPosted = false
    private val recentToasts = HashMap<String, Long>()

    fun init(context: Context, runtime: GeckoRuntime) {
        if (controller != null) return
        appContext = context.applicationContext
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        pinnedIds = prefs.getStringSet(PINNED_PREF, null)?.toSet().orEmpty()
        buttonPinned = prefs.getBoolean(BUTTON_PINNED_PREF, false)
        autoUpdate = prefs[ExtensionPrefs.AUTO_UPDATE]
        autoUpdateWifiOnly = prefs[ExtensionPrefs.AUTO_UPDATE_WIFI_ONLY]
        val c = runtime.webExtensionController
        controller = c
        c.setPromptDelegate(promptDelegate)
        c.setAddonManagerDelegate(addonDelegate)
        reconcileShortcutDisabled()
        refresh()
    }

    fun liveUuids(): Map<String, String> {
        val out = HashMap<String, String>()
        for (info in extensions.toList()) {
            val meta = runCatching { info.raw.metaData }.getOrNull() ?: continue
            val base = runCatching { meta.javaClass.getField("baseUrl").get(meta) as? String }.getOrNull() ?: continue
            val uuid = base.removePrefix("moz-extension://").substringBefore('/')
            if (uuid.isNotBlank() && !uuid.contains(':')) out[info.id] = uuid
        }
        return out
    }

    fun registerHost(token: Any) {
        hosts.remove(token)
        hosts.add(token)
        activeHost = token
    }

    fun unregisterHost(token: Any) {
        hosts.remove(token)
        activeHost = hosts.lastOrNull()
    }

    fun pinnedLimit(screenWidthDp: Int): Int = when {
        screenWidthDp >= 840 -> 6
        screenWidthDp >= 600 -> 4
        screenWidthDp >= 360 -> 3
        else -> 2
    }

    fun setPinned(id: String, pinned: Boolean, limit: Int = Int.MAX_VALUE) {
        if (pinned && id !in pinnedIds && pinnedIds.size >= limit) {
            toastOnce("pin_limit", R.string.ext_pin_limit_reached, limit)
            return
        }
        val next = if (pinned) pinnedIds + id else pinnedIds - id
        if (next == pinnedIds) return
        pinnedIds = next
        PreferenceManager.getDefaultSharedPreferences(appContext)
            .edit().putStringSet(PINNED_PREF, next).apply()
    }

    fun setExtensionsButtonPinned(pinned: Boolean) {
        if (buttonPinned == pinned) return
        buttonPinned = pinned
        PreferenceManager.getDefaultSharedPreferences(appContext)
            .edit().putBoolean(BUTTON_PINNED_PREF, pinned).apply()
    }

    private fun isBuiltIn(ext: WebExtension) = ext.isBuiltIn || ext.id == BUILT_IN_ID

    fun isXpiUrl(url: String?): Boolean {
        if (url == null) return false
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return false
        return url.substringBefore('#').substringBefore('?').endsWith(".xpi", true)
    }

    fun isXpiMime(mime: String?, disposition: String?, url: String?): Boolean {
        if (mime != null && mime.equals("application/x-xpinstall", true)) return true
        if (disposition != null && Regex("filename\\*?=[^;]*\\.xpi", RegexOption.IGNORE_CASE).containsMatchIn(disposition.replace("\"", ""))) return true
        return isXpiUrl(url)
    }

    fun installFromWeb(url: String): Boolean {
        if (controller == null) return false
        install(url, WebExtensionController.INSTALLATION_METHOD_MANAGER)
        return true
    }

    fun refresh() {
        if (controller == null || refreshPosted) return
        refreshPosted = true
        main.postDelayed({
            refreshPosted = false
            val c = controller ?: return@postDelayed
            c.list().accept(
                { list -> applyList(list.orEmpty()) },
                { loaded = true }
            )
        }, 60)
    }

    private fun applyList(list: List<WebExtension>) {
        val visible = list.filter { !isBuiltIn(it) }
        visible.forEach { register(it) }
        val infos = visible.mapNotNull { runCatching { ExtensionInfo.from(it) }.getOrNull() }
            .sortedBy { it.name.lowercase() }
        extensions.clear()
        extensions.addAll(infos)
        val ids = infos.map { it.id }.toSet()
        icons.keys.retainAll(ids)
        actionIcons.keys.retainAll(ids)
        for (info in infos) {
            if (icons[info.id] == null) {
                loadIcon(runCatching { info.raw.metaData.icon }.getOrNull(), 144) { icons[info.id] = it }
            }
        }
        loaded = true
        if (!profileApplied) {
            profileApplied = true
            ProfileExtensions.adoptNew(appContext, activeProfileId(), visible.filterNot(::isTurnedOff).map { it.id }.toSet())
            applyProfile()
        }
        scheduleAutoUpdate()
    }

    private fun loadIcon(image: Image?, size: Int, onDone: (ImageBitmap) -> Unit) {
        if (image == null) return
        ignoreErrors {
            image.getBitmap(size).accept(
                { bitmap -> if (bitmap != null) onDone(bitmap.asImageBitmap()) },
                { }
            )
        }
    }

    private fun register(ext: WebExtension) {
        if (isBuiltIn(ext)) return
        ext.setActionDelegate(actionDelegate)
        ext.setTabDelegate(tabDelegate)
        ignoreErrors { ext.setDownloadDelegate(downloadDelegate) }
        val known = synchronized(sessions) { sessions.keys.toList() }
        known.forEach { attach(it, ext) }
    }

    private fun attach(session: GeckoSession, ext: WebExtension) {
        val sessionController = session.webExtensionController
        ignoreErrors { sessionController.setActionDelegate(ext, sessionActionDelegate) }
        ignoreErrors { sessionController.setTabDelegate(ext, sessionTabDelegate) }
    }

    fun onSessionCreated(session: GeckoSession) {
        synchronized(sessions) { sessions[session] = true }
        val c = controller ?: return
        extensions.toList().forEach { info -> attach(session, info.raw) }
        if (session === activeSession && session.isOpen) ignoreErrors { c.setTabActive(session, true) }
    }

    fun hasRequestBlocker(isPrivate: Boolean): Boolean =
        extensions.toList().any { info ->
            info.status == ExtensionStatus.ON &&
                (!isPrivate || info.allowedInPrivate) &&
                "webRequestBlocking" in info.permissions
        }

    fun onSessionReopened(session: GeckoSession) {
        sessionActions.remove(session)
        sessionIcons.remove(session)
        onSessionCreated(session)
        if (activeSession === session) {
            val c = controller
            if (c != null) {
                ignoreErrors { c.setTabActive(session, false) }
                ignoreErrors { c.setTabActive(session, true) }
            }
        }
        actionVersion++
    }

    fun onSessionDestroyed(session: GeckoSession) {
        synchronized(sessions) { sessions.remove(session) }
        sessionActions.remove(session)
        sessionIcons.remove(session)
        if (activeSession !== session) return
        activeSession = null
        actionVersion++
    }

    fun reassertActiveSession() {
        val c = controller ?: return
        val session = activeSession ?: return
        if (!session.isOpen) return
        ignoreErrors { c.setTabActive(session, true) }
        actionVersion++
    }

    fun setActiveSession(session: GeckoSession?) {
        val c = controller ?: return
        val previous = activeSession
        if (previous === session) return
        activeSession = session
        previous?.let { ignoreErrors { c.setTabActive(it, false) } }
        session?.let { ignoreErrors { c.setTabActive(it, true) } }
        actionVersion++
    }

    fun actionFor(id: String): WebExtension.Action? {
        val version = actionVersion
        if (version < 0) return null
        val default = defaultActions[id]
        val perSession = activeSession?.let { sessionActions[it]?.get(id) }
        return when {
            default != null && perSession != null -> runCatching { perSession.withDefault(default) }.getOrDefault(perSession)
            else -> perSession ?: default
        }
    }

    fun actionIconFor(id: String): ImageBitmap? {
        val version = actionVersion
        if (version < 0) return null
        return activeSession?.let { sessionIcons[it]?.get(id) } ?: actionIcons[id]
    }

    fun hasAction(id: String): Boolean = actionFor(id) != null

    fun parentalControlsActive(): Boolean =
        ::appContext.isInitialized && ParentalControls.isProtected(appContext, ParentalControls.AREA_EXTENSIONS)

    private fun requireParentalApproval(title: String, message: String, positiveLabel: String, action: () -> Unit) {
        if (!parentalControlsActive()) {
            action()
            return
        }
        if (activeHost == null) return
        show(ExtensionModal.Gate(ParentalGateRequest(title, message, positiveLabel, action)))
    }

    private fun consumePopupApproval(id: String): Boolean {
        val until = popupApprovals.remove(id) ?: return false
        return SystemClock.uptimeMillis() <= until
    }

    fun isExtensionPageUrl(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "moz-extension") return true
        if (scheme != "about") return false
        val target = uri.schemeSpecificPart.orEmpty().substringBefore('?').substringBefore('#').lowercase()
        return target == "addons" || target == "debugging" || target.startsWith("debugging/")
    }

    private fun pageKey(uri: Uri): String = (uri.host ?: uri.schemeSpecificPart.orEmpty()).lowercase()

    fun isPageApproved(owner: Any, uri: Uri): Boolean = approvedPages[owner] == pageKey(uri)

    fun clearPageApproval(owner: Any) {
        approvedPages.remove(owner)
    }

    fun requestPageAccess(view: ClintWebView, uri: Uri) {
        view.restoreUrlAfterDeniedLoad()
        val url = uri.toString()
        val key = pageKey(uri)
        requireParentalApproval(
            appContext.getString(R.string.parental_ext_page_title),
            appContext.getString(R.string.parental_ext_page_message),
            appContext.getString(R.string.parental_ext_open_action)
        ) {
            approvedPages[view] = key
            view.loadUrl(url)
        }
    }

    fun clickAction(id: String) {
        val action = actionFor(id) ?: return
        if (action.enabled == false) return
        val name = extensions.firstOrNull { it.id == id }?.name ?: id
        requireParentalApproval(
            appContext.getString(R.string.parental_ext_open_title),
            appContext.getString(R.string.parental_ext_open_message, name),
            appContext.getString(R.string.parental_ext_open_action)
        ) {
            popupApprovals[id] = SystemClock.uptimeMillis() + POPUP_APPROVAL_MS
            actionFor(id)?.let { ignoreErrors { it.click() } }
        }
    }

    internal fun toast(res: Int, vararg args: Any) {
        Toast.makeText(appContext, appContext.getString(res, *args), Toast.LENGTH_SHORT).show()
    }

    private fun toastOnce(key: String, res: Int, vararg args: Any) {
        val now = System.currentTimeMillis()
        val last = recentToasts[key]
        if (last != null && now - last < 2500) return
        recentToasts[key] = now
        toast(res, *args)
    }

    private fun setBusy(id: String, busy: Boolean) {
        busyIds = if (busy) busyIds + id else busyIds - id
    }

    fun install(uri: String, method: String? = WebExtensionController.INSTALLATION_METHOD_MANAGER) {
        val c = controller ?: return
        toastOnce("installing", R.string.ext_toast_installing)
        installsInFlight++
        c.install(uri, method).accept(
            { ext ->
                installsInFlight = (installsInFlight - 1).coerceAtLeast(0)
                if (ext != null) {
                    register(ext)
                    ProfileExtensions.set(appContext, activeProfileId(), ext.id, true, liveEnabledIds())
                    toastOnce("installed:${ext.id}", R.string.ext_toast_installed, ext.metaData.name ?: ext.id)
                }
                refresh()
            },
            { error ->
                installsInFlight = (installsInFlight - 1).coerceAtLeast(0)
                refresh()
                if ((error as? WebExtension.InstallException)?.code == ErrorCodes.ERROR_SIGNEDSTATE_REQUIRED) {
                    offerUnsigned(uri)
                } else {
                    reportFailure(error, null)
                }
            }
        )
    }

    private fun offerUnsigned(uri: String) {
        unsignedPromptAt = System.currentTimeMillis()
        if (!hasUnsignedRequest()) show(ExtensionModal.Unsigned(UnsignedInstallRequest(uri)))
    }

    fun answerUnsigned(request: UnsignedInstallRequest, allow: Boolean) {
        dismissModal(ExtensionModal.Unsigned(request))
        if (!allow) return
        toastOnce("installing", R.string.ext_toast_installing)
        val appCtx = appContext
        Thread {
            val staged = runCatching { UnsignedExtensionStore.stage(appCtx, request.uri) }.getOrNull()
            main.post {
                if (staged == null) {
                    toast(R.string.ext_unsigned_failed)
                } else {
                    ClintGecko.installUnsignedAsync(staged.absolutePath) { res -> onUnsignedInstalled(staged, res) }
                }
            }
        }.start()
    }

    private fun onUnsignedInstalled(staged: File, res: JSONObject?) {
        val id = UnsignedExtensionStore.installedId(res)
        if (id == null) {
            staged.delete()
            toast(R.string.ext_unsigned_failed)
            refresh()
            return
        }
        UnsignedExtensionStore.remember(appContext, id, staged)
        ProfileExtensions.set(appContext, activeProfileId(), id, true, liveEnabledIds())
        toastOnce("installed:$id", R.string.ext_toast_installed, res?.optString("name")?.ifBlank { id } ?: id)
        refresh()
    }

    fun onBridgeReady() {
        if (unsignedRestored || !::appContext.isInitialized) return
        unsignedRestored = true
        UnsignedExtensionStore.restorable(appContext).forEach { (id, file) ->
            ClintGecko.installUnsignedAsync(file.absolutePath) { res ->
                val newId = UnsignedExtensionStore.installedId(res)
                if (newId != null && newId != id) UnsignedExtensionStore.remember(appContext, newId, file)
                refresh()
            }
        }
    }

    private fun forgetRemoved(id: String) {
        defaultActions.remove(id)
        browserActionIds.remove(id)
        setPinned(id, false)
        forgetUnsigned(id)
        ProfileExtensions.forgetExtension(appContext, id)
    }

    private fun forgetUnsigned(id: String) {
        if (!::appContext.isInitialized) return
        UnsignedExtensionStore.forget(appContext, id)
    }

    fun installFromFile(context: Context, source: Uri) {
        val appCtx = context.applicationContext
        Thread {
            val target = runCatching {
                val dir = File(appCtx.cacheDir, "extensions").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val file = File(dir, "install-${System.currentTimeMillis()}.xpi")
                appCtx.contentResolver.openInputStream(source)!!.use { input ->
                    file.outputStream().use { out -> input.copyTo(out) }
                }
                file
            }.getOrNull()
            main.post {
                if (target == null) {
                    toast(R.string.ext_toast_file_failed)
                } else {
                    install(Uri.fromFile(target).toString(), WebExtensionController.INSTALLATION_METHOD_FROM_FILE)
                }
            }
        }.start()
    }

    fun uninstall(info: ExtensionInfo) {
        requireParentalApproval(
            appContext.getString(R.string.parental_ext_uninstall_title, info.name),
            appContext.getString(R.string.parental_ext_uninstall_message),
            appContext.getString(R.string.parental_password_remove_action)
        ) { performUninstall(info) }
    }

    private fun performUninstall(info: ExtensionInfo) {
        val c = controller ?: return
        setBusy(info.id, true)
        c.uninstall(info.raw).accept(
            {
                setBusy(info.id, false)
                forgetRemoved(info.id)
                toastOnce("removed:${info.id}", R.string.ext_toast_removed, info.name)
                refresh()
            },
            {
                setBusy(info.id, false)
                refresh()
            }
        )
    }

    fun setEnabled(info: ExtensionInfo, enabled: Boolean) {
        if (enabled) {
            performSetEnabled(info, true)
            return
        }
        requireParentalApproval(
            appContext.getString(R.string.parental_ext_disable_title, info.name),
            appContext.getString(R.string.parental_ext_disable_message),
            appContext.getString(R.string.website_blocker_guard_turn_off_action)
        ) { performSetEnabled(info, false) }
    }

    private fun activeProfileId(): String = ActiveProfile.id(appContext)

    private fun liveEnabledIds(): Set<String> = extensions.filter { it.enabled }.map { it.id }.toSet()

    private fun isTurnedOff(ext: WebExtension): Boolean =
        ext.metaData.disabledFlags and WebExtension.DisabledFlags.USER != 0

    private val enabledByClint = HashSet<String>()

    private fun enable(c: WebExtensionController, ext: WebExtension, source: Int): GeckoResult<WebExtension> {
        if (source == WebExtensionController.EnableSource.USER || !isTurnedOff(ext)) enabledByClint.add(ext.id)
        return c.enable(ext, source)
    }

    private fun keepNewlyInstalled(ext: WebExtension) {
        val profileId = activeProfileId()
        if (!isTurnedOff(ext)) ProfileExtensions.adoptNew(appContext, profileId, setOf(ext.id))
        if (ext.id !in ProfileExtensions.read(appContext, profileId).orEmpty()) applyProfile()
    }

    private var profileApplied = false

    private fun onProfileChangeDone(profileId: String) {
        refresh()
        if (profileId != activeProfileId()) applyProfile()
    }

    fun applyProfile() {
        val c = controller ?: return
        if (parentalControlsActive()) return
        c.list().accept(
            { list ->
                val profileId = activeProfileId()
                val users = list.orEmpty().filter { !isBuiltIn(it) }
                val live = users.filter { it.metaData.enabled || ExtensionInfo.isOnlyAppDisabled(it.metaData.disabledFlags) }.map { it.id }.toSet()
                ProfileExtensions.snapshotDefault(appContext, live)
                val target = ProfileExtensions.read(appContext, profileId) ?: emptySet()
                var changed = false
                users.forEach { ext ->
                    val info = runCatching { ExtensionInfo.from(ext) }.getOrNull() ?: return@forEach
                    if (info.status != ExtensionStatus.ON && info.status != ExtensionStatus.OFF) return@forEach
                    val want = ext.id in target
                    if (want != info.enabled) {
                        changed = true
                        val result = if (want) {
                            enable(c, ext, WebExtensionController.EnableSource.USER)
                        } else {
                            c.disable(ext, WebExtensionController.EnableSource.USER)
                        }
                        result.accept(
                            { updated -> updated?.let { register(it) }; onProfileChangeDone(profileId) },
                            { onProfileChangeDone(profileId) }
                        )
                    }
                }
                if (!changed) refresh()
            },
            { }
        )
    }

    private var shortcutDisabled: Set<String> = emptySet()

    fun setShortcutDisabled(ids: Set<String>) {
        val wanted = if (parentalControlsActive()) emptySet() else ids
        if (wanted == shortcutDisabled) return
        shortcutDisabled = wanted
        reconcileShortcutDisabled()
    }

    private fun reconcileShortcutDisabled() {
        val c = controller ?: return
        c.list().accept(
            { list ->
                list.orEmpty().filter { !isBuiltIn(it) }.forEach { ext ->
                    val appDisabled = ext.metaData.disabledFlags and WebExtension.DisabledFlags.APP != 0
                    val want = ext.id in shortcutDisabled
                    if (want == appDisabled) return@forEach
                    val result = if (want) {
                        c.disable(ext, WebExtensionController.EnableSource.APP)
                    } else {
                        enable(c, ext, WebExtensionController.EnableSource.APP)
                    }
                    result.accept(
                        { updated -> updated?.let { register(it) }; refresh() },
                        { refresh() }
                    )
                }
            },
            { }
        )
    }

    private fun performSetEnabled(info: ExtensionInfo, enabled: Boolean) {
        val c = controller ?: return
        ProfileExtensions.set(appContext, activeProfileId(), info.id, enabled, liveEnabledIds())
        setBusy(info.id, true)
        val result = if (enabled) {
            enable(c, info.raw, WebExtensionController.EnableSource.USER)
        } else {
            c.disable(info.raw, WebExtensionController.EnableSource.USER)
        }
        result.accept(
            { ext ->
                ext?.let { register(it) }
                setBusy(info.id, false)
                refresh()
            },
            {
                setBusy(info.id, false)
                refresh()
            }
        )
    }

    private fun requireAccessApproval(info: ExtensionInfo, action: () -> Unit) {
        requireParentalApproval(
            appContext.getString(R.string.parental_ext_access_title),
            appContext.getString(R.string.parental_ext_access_message, info.name),
            appContext.getString(R.string.restore_action_continue),
            action
        )
    }

    fun setAllowedInPrivate(info: ExtensionInfo, allowed: Boolean) {
        if (allowed) performSetAllowedInPrivate(info, true) else requireAccessApproval(info) { performSetAllowedInPrivate(info, false) }
    }

    private fun performSetAllowedInPrivate(info: ExtensionInfo, allowed: Boolean) {
        val c = controller ?: return
        setBusy(info.id, true)
        c.setAllowedInPrivateBrowsing(info.raw, allowed).accept(
            { ext ->
                ext?.let { register(it) }
                setBusy(info.id, false)
                refresh()
            },
            {
                setBusy(info.id, false)
                refresh()
            }
        )
    }

    fun setOptionalAccess(info: ExtensionInfo, permission: String?, origin: String?, granted: Boolean) {
        if (granted) {
            performSetOptionalAccess(info, permission, origin, true)
        } else {
            requireAccessApproval(info) { performSetOptionalAccess(info, permission, origin, false) }
        }
    }

    private fun performSetOptionalAccess(info: ExtensionInfo, permission: String?, origin: String?, granted: Boolean) {
        val c = controller ?: return
        val perms = if (permission != null) arrayOf(permission) else emptyArray<String>()
        val origins = if (origin != null) arrayOf(origin) else emptyArray<String>()
        setBusy(info.id, true)
        val result = if (granted) {
            c.addOptionalPermissions(info.id, perms, origins, emptyArray<String>())
        } else {
            c.removeOptionalPermissions(info.id, perms, origins, emptyArray<String>())
        }
        result.accept(
            { ext ->
                ext?.let { register(it) }
                setBusy(info.id, false)
                refresh()
            },
            {
                setBusy(info.id, false)
                refresh()
            }
        )
    }

    fun checkUpdate(info: ExtensionInfo, onDone: (() -> Unit)? = null, silent: Boolean = false) {
        val c = controller ?: return
        setBusy(info.id, true)
        c.update(info.raw).accept(
            { ext ->
                setBusy(info.id, false)
                if (ext != null) register(ext)
                val newVersion = ext?.metaData?.version
                if (!silent) {
                    if (newVersion != null && newVersion != info.version) {
                        toast(R.string.ext_toast_updated, info.name, newVersion)
                    } else {
                        toast(R.string.ext_toast_up_to_date, info.name)
                    }
                }
                refresh()
                onDone?.invoke()
            },
            { error ->
                setBusy(info.id, false)
                if (!silent) {
                    val code = (error as? WebExtension.InstallException)?.code
                    if (code == ErrorCodes.ERROR_USER_CANCELED ||
                        code == ErrorCodes.ERROR_POSTPONED
                    ) {
                        toast(R.string.ext_toast_up_to_date, info.name)
                    } else {
                        toast(R.string.ext_toast_update_failed)
                    }
                }
                refresh()
                onDone?.invoke()
            }
        )
    }

    fun checkAllUpdates() = sweepUpdates(silent = false)

    fun setAutoUpdateEnabled(enabled: Boolean) {
        if (autoUpdate == enabled) return
        autoUpdate = enabled
        PreferenceManager.getDefaultSharedPreferences(appContext)[ExtensionPrefs.AUTO_UPDATE] = enabled
        scheduleAutoUpdate()
    }

    fun setAutoUpdateOnWifiOnly(wifiOnly: Boolean) {
        if (autoUpdateWifiOnly == wifiOnly) return
        autoUpdateWifiOnly = wifiOnly
        PreferenceManager.getDefaultSharedPreferences(appContext)[ExtensionPrefs.AUTO_UPDATE_WIFI_ONLY] = wifiOnly
    }

    private fun scheduleAutoUpdate() {
        if (autoUpdateScheduled || !autoUpdate || controller == null) return
        autoUpdateScheduled = true
        main.postDelayed({ runAutoUpdate() }, AUTO_UPDATE_DELAY_MS)
    }

    private fun runAutoUpdate() {
        if (!autoUpdate || checkingAll || !autoUpdateDue() || !autoUpdateNetworkAllowed()) return
        PreferenceManager.getDefaultSharedPreferences(appContext).edit()
            .putLong(ExtensionPrefs.LAST_AUTO_UPDATE, System.currentTimeMillis())
            .apply()
        sweepUpdates(silent = true)
    }

    private fun autoUpdateDue(): Boolean {
        val last = PreferenceManager.getDefaultSharedPreferences(appContext).getLong(ExtensionPrefs.LAST_AUTO_UPDATE, 0L)
        val elapsed = System.currentTimeMillis() - last
        return elapsed < 0 || elapsed >= AUTO_UPDATE_INTERVAL_MS
    }

    private fun autoUpdateNetworkAllowed(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return !autoUpdateWifiOnly || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun sweepUpdates(silent: Boolean) {
        if (checkingAll) return
        val targets = extensions.filter { !it.temporary }
        if (targets.isEmpty()) {
            if (!silent) toast(R.string.ext_toast_no_extensions)
            return
        }
        checkingAll = true
        var updated = 0
        fun finish() {
            checkingAll = false
            silentUpdateId = null
        }
        fun next(index: Int) {
            if (index >= targets.size) {
                finish()
                if (!silent) toast(R.string.ext_toast_all_checked, targets.size, updated)
                return
            }
            val info = targets[index]
            val c = controller
            if (c == null) {
                finish()
                return
            }
            silentUpdateId = if (silent) info.id else null
            setBusy(info.id, true)
            c.update(info.raw).accept(
                { ext ->
                    setBusy(info.id, false)
                    if (ext != null) {
                        register(ext)
                        if (ext.metaData.version != info.version) updated++
                    }
                    next(index + 1)
                },
                {
                    setBusy(info.id, false)
                    next(index + 1)
                }
            )
        }
        next(0)
        refresh()
    }

    private fun reportFailure(error: Throwable?, name: String?) {
        val ex = error as? WebExtension.InstallException
        val code = ex?.code
        if (code == ErrorCodes.ERROR_USER_CANCELED || code == ErrorCodes.ERROR_POSTPONED) return
        if (code == ErrorCodes.ERROR_SIGNEDSTATE_REQUIRED &&
            (installsInFlight > 0 || hasUnsignedRequest() || System.currentTimeMillis() - unsignedPromptAt < 5000)
        ) return
        val res = when (code) {
            ErrorCodes.ERROR_NETWORK_FAILURE -> R.string.ext_err_network
            ErrorCodes.ERROR_CORRUPT_FILE, ErrorCodes.ERROR_INCORRECT_HASH -> R.string.ext_err_corrupt
            ErrorCodes.ERROR_FILE_ACCESS -> R.string.ext_err_file
            ErrorCodes.ERROR_SIGNEDSTATE_REQUIRED -> R.string.ext_err_unsigned
            ErrorCodes.ERROR_UNEXPECTED_ADDON_TYPE, ErrorCodes.ERROR_UNSUPPORTED_ADDON_TYPE -> R.string.ext_err_unsupported
            ErrorCodes.ERROR_BLOCKLISTED, ErrorCodes.ERROR_SOFT_BLOCKED -> R.string.ext_err_blocked
            ErrorCodes.ERROR_INCOMPATIBLE, ErrorCodes.ERROR_UNEXPECTED_ADDON_VERSION -> R.string.ext_err_incompatible
            ErrorCodes.ERROR_INVALID_DOMAIN -> R.string.ext_err_insecure
            else -> R.string.ext_err_generic
        }
        toastOnce("fail:$res", res)
    }

    private fun show(next: ExtensionModal) {
        if (modal == null) modal = next else modalQueue.addLast(next)
    }

    fun dismissModal(done: ExtensionModal) {
        if (modal == done) modal = modalQueue.removeFirstOrNull() else modalQueue.remove(done)
    }

    private fun hasUnsignedRequest(): Boolean =
        modal is ExtensionModal.Unsigned || modalQueue.any { it is ExtensionModal.Unsigned }

    private fun enqueue(p: ExtensionPrompt) = show(ExtensionModal.Permission(p))

    fun answerInstall(p: ExtensionPrompt.Install, allow: Boolean, allowPrivate: Boolean) {
        p.result.complete(WebExtension.PermissionPromptResponse(allow, allow && allowPrivate, allow))
        dismissModal(ExtensionModal.Permission(p))
    }

    fun answer(p: ExtensionPrompt, allow: Boolean) {
        val decision = if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY
        when (p) {
            is ExtensionPrompt.Update -> p.result.complete(decision)
            is ExtensionPrompt.Optional -> p.result.complete(decision)
            is ExtensionPrompt.Install -> p.result.complete(WebExtension.PermissionPromptResponse(allow, false, allow))
        }
        dismissModal(ExtensionModal.Permission(p))
    }

    private val promptDelegate = object : WebExtensionController.PromptDelegate {
        override fun onInstallPromptRequest(
            extension: WebExtension,
            permissions: Array<String>,
            origins: Array<String>,
            dataCollectionPermissions: Array<String>
        ): GeckoResult<WebExtension.PermissionPromptResponse>? {
            val result = GeckoResult<WebExtension.PermissionPromptResponse>()
            enqueue(ExtensionPrompt.Install(extension, permissions.toList(), origins.toList(), dataCollectionPermissions.toList(), result))
            return result
        }

        override fun onUpdatePrompt(
            extension: WebExtension,
            newPermissions: Array<String>,
            newOrigins: Array<String>,
            newDataCollectionPermissions: Array<String>
        ): GeckoResult<AllowOrDeny>? {
            if (extension.id == silentUpdateId) return GeckoResult.fromValue(AllowOrDeny.DENY)
            val result = GeckoResult<AllowOrDeny>()
            enqueue(ExtensionPrompt.Update(extension, newPermissions.toList(), newOrigins.toList(), newDataCollectionPermissions.toList(), result))
            return result
        }

        override fun onOptionalPrompt(
            extension: WebExtension,
            permissions: Array<String>,
            origins: Array<String>,
            dataCollectionPermissions: Array<String>
        ): GeckoResult<AllowOrDeny>? {
            val result = GeckoResult<AllowOrDeny>()
            enqueue(ExtensionPrompt.Optional(extension, permissions.toList(), origins.toList(), dataCollectionPermissions.toList(), result))
            return result
        }
    }

    private val addonDelegate = object : WebExtensionController.AddonManagerDelegate {
        override fun onInstalled(extension: WebExtension) {
            if (isBuiltIn(extension)) return
            val alreadyInstalled = extensions.any { it.id == extension.id }
            register(extension)
            if (!alreadyInstalled) {
                toastOnce("installed:${extension.id}", R.string.ext_toast_installed, extension.metaData.name ?: extension.id)
            }
            keepNewlyInstalled(extension)
            refresh()
        }

        override fun onUninstalled(extension: WebExtension) {
            if (isBuiltIn(extension)) return
            forgetRemoved(extension.id)
            refresh()
        }

        override fun onEnabled(extension: WebExtension) {
            if (isBuiltIn(extension)) return
            if (!enabledByClint.remove(extension.id)) {
                ProfileExtensions.set(appContext, activeProfileId(), extension.id, true, liveEnabledIds())
            }
            refresh()
        }

        override fun onDisabled(extension: WebExtension) {
            if (!isBuiltIn(extension)) refresh()
        }

        override fun onReady(extension: WebExtension) {
            if (!isBuiltIn(extension)) refresh()
        }

        override fun onOptionalPermissionsChanged(extension: WebExtension) {
            if (!isBuiltIn(extension)) refresh()
        }

        override fun onInstallationFailed(extension: WebExtension?, installException: WebExtension.InstallException) {
            reportFailure(installException, extension?.metaData?.name)
        }
    }

    private fun storeAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action, pageAction: Boolean) {
        if (pageAction) {
            if (extension.id in browserActionIds) return
        } else {
            browserActionIds.add(extension.id)
        }
        if (session == null) {
            defaultActions[extension.id] = action
            loadIcon(action.icon, 96) { actionIcons[extension.id] = it }
        } else {
            sessionActions.getOrPut(session) { HashMap() }[extension.id] = action
            storeSessionIcon(extension.id, session, action)
        }
        actionVersion++
    }

    private fun storeSessionIcon(id: String, session: GeckoSession, action: WebExtension.Action) {
        val image = action.icon
        if (image == null) {
            sessionIcons[session]?.remove(id)
            return
        }
        loadIcon(image, 96) { bitmap ->
            if (sessionActions[session]?.get(id) !== action) return@loadIcon
            sessionIcons.getOrPut(session) { HashMap() }[id] = bitmap
            actionVersion++
        }
    }

    private val actionDelegate = object : WebExtension.ActionDelegate {
        override fun onBrowserAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
            storeAction(extension, session, action, false)
        }

        override fun onPageAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
            storeAction(extension, session, action, true)
        }

        override fun onTogglePopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? =
            openApprovedPopup(extension)

        override fun onOpenPopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? =
            openApprovedPopup(extension)
    }

    private fun openApprovedPopup(extension: WebExtension): GeckoResult<GeckoSession>? {
        if (parentalControlsActive() && !consumePopupApproval(extension.id)) return null
        return ExtensionPopupHost.open(extension, isOptionsPage = false)
    }

    private val sessionActionDelegate = object : WebExtension.ActionDelegate {
        override fun onBrowserAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
            storeAction(extension, session, action, false)
        }

        override fun onPageAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
            storeAction(extension, session, action, true)
        }
    }

    private val tabDelegate = object : WebExtension.TabDelegate {
        override fun onNewTab(source: WebExtension, createDetails: WebExtension.CreateTabDetails): GeckoResult<GeckoSession>? {
            val result = tabHost?.createTab(createDetails) ?: return null
            if (createDetails.active != false && ExtensionPopupHost.popup?.isOptionsPage == false) ExtensionPopupHost.close()
            return result
        }

        override fun onOpenOptionsPage(source: WebExtension) {
            showOptions(source)
        }
    }

    private val sessionTabDelegate = object : WebExtension.SessionTabDelegate {
        override fun onUpdateTab(
            extension: WebExtension,
            session: GeckoSession,
            details: WebExtension.UpdateTabDetails
        ): GeckoResult<AllowOrDeny> {
            ignoreErrors { tabHost?.updateTab(session, details) }
            return GeckoResult.allow()
        }

        override fun onCloseTab(source: WebExtension?, session: GeckoSession): GeckoResult<AllowOrDeny> {
            val closed = runCatching { tabHost?.closeTab(session) == true }.getOrDefault(false)
            return if (closed) GeckoResult.allow() else GeckoResult.deny()
        }
    }

    private val downloadDelegate = object : WebExtension.DownloadDelegate {
        override fun onDownload(
            source: WebExtension,
            request: WebExtension.DownloadRequest
        ): GeckoResult<WebExtension.DownloadInitData>? {
            val result = GeckoResult<WebExtension.DownloadInitData>()
            main.post {
                val c = controller
                val accepted = c != null && runCatching { tabHost?.download(request) == true }.getOrDefault(false)
                val download = if (c != null && accepted) runCatching { c.createDownload(downloadIds.getAndIncrement()) }.getOrNull() else null
                if (download == null) {
                    result.completeExceptionally(IllegalStateException("downloads.download is not supported"))
                    return@post
                }
                val name = request.filename?.substringAfterLast('/').orEmpty()
                val referrer = request.request.referrer.orEmpty()
                val startedAt = System.currentTimeMillis()
                val info = object : WebExtension.Download.Info {
                    override fun filename(): String = name
                    override fun referrer(): String = referrer
                    override fun startTime(): Long = startedAt
                }
                result.complete(WebExtension.DownloadInitData(download, info))
            }
            return result
        }
    }

    fun showOptions(extension: WebExtension) {
        val url = extension.metaData.optionsPageUrl?.takeIf { it.isNotBlank() } ?: return
        requireParentalApproval(
            appContext.getString(R.string.parental_ext_open_title),
            appContext.getString(R.string.parental_ext_open_message, extension.metaData.name ?: extension.id),
            appContext.getString(R.string.parental_ext_open_action)
        ) {
            if (extension.metaData.openOptionsPageInTab && !parentalControlsActive() && tabHost != null &&
                currentActivityContext() is MainActivity
            ) {
                openInTab(url)
            } else {
                val result = ExtensionPopupHost.open(extension, isOptionsPage = true)
                result.accept({ session -> session?.loadUri(url) }, { })
            }
        }
    }

    fun showOptions(info: ExtensionInfo) = showOptions(info.raw)

    fun openInTab(url: String) {
        val host = tabHost
        if (host != null) {
            host.openUrl(url)
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .setClass(appContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ignoreErrors { appContext.startActivity(intent) }
    }

    fun currentActivityContext(): Context =
        (appContext as? ClintApplication)?.currentActivity ?: appContext
}
