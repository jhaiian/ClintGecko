package com.jhaiian.clint.browser.webview

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.dialogs.HttpAuthRequest
import com.jhaiian.clint.browser.dialogs.HttpsOnlyRequest
import com.jhaiian.clint.downloads.torrent.TorrentEngine
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.blocker.WebsiteBlocker
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.mediacapture.MediaCaptureDetector
import com.jhaiian.clint.mediacapture.MediaCaptureStore
import com.jhaiian.clint.settings.sitepermissions.SitePermissionActivity
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.mediacapture.PageMediaCandidate
import com.jhaiian.clint.privacy.PrivacyPrefs
import com.jhaiian.clint.privacy.TrackingParams
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject
import com.jhaiian.clint.mediacapture.MediaCapturePrefs
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors

class ClintWebViewClient(
    private val prefs: SharedPreferences,
    private val isActive: () -> Boolean = { true },
    private val onPageStartedCallback: (String) -> Unit = {},
    private val onPageFinishedCallback: (String) -> Unit = {},
    private val onTabUrlUpdatedCallback: (ClintWebView, String) -> Unit = { _, _ -> },
    private val onWebsiteBlockedCallback: (String) -> Unit = {},
    private val getTabId: () -> String = { "" },
    private val onHttpAuthRequest: (HttpAuthRequest) -> Unit = {},
    private val isIncognito: () -> Boolean = { false },
    private val onHttpsOnlyBlocked: (HttpsOnlyRequest) -> Unit = {},
    private val onLeaveLinkScope: (String) -> Boolean = { false },
    private val bypassWebsiteBlocker: () -> Boolean = { false },
    private val onMagnetLink: (String) -> Unit = {}
) {

    fun leavesLinkScope(url: String): Boolean = onLeaveLinkScope(url)

    fun openMagnet(link: String) = onMagnetLink(link)

    @Volatile private var cachedPageUrl: String? = null

    private val cooldownDomains = mutableMapOf<String, Long>()
    private val allowedHttpHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val upgradedHostOrigins = ConcurrentHashMap<String, String>()
    private val ipv4Regex = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")

    @Volatile private var exceptionCacheHost: String? = null
    @Volatile private var exceptionCacheValid: Boolean = false
    @Volatile private var exceptionCacheState: Boolean = false
    private val exceptionCacheLock = Any()

    companion object {
        private const val COOLDOWN_MS = 4000L
        private const val BROWSER_PACKAGES_TTL_MS = 60_000L
        private val internalSchemes = setOf("about", "data", "blob", "javascript", "file", "view-source", "moz-extension", "resource")
        @Volatile private var browserPackagesCache: Set<String>? = null
        @Volatile private var browserPackagesCachedAt = 0L
    }

    fun upgradeForHttpsOnly(url: String): String {
        val uri = Uri.parse(url)
        if (!uri.scheme.equals("http", ignoreCase = true)) return url
        if (!prefs.getBoolean("https_only", true)) return url
        val hostKey = uri.host?.lowercase() ?: return url
        if (hostKey in allowedHttpHosts || hostKey == "localhost" || hostKey.contains(':') || ipv4Regex.matches(hostKey)) return url
        val builder = uri.buildUpon().scheme("https")
        if (uri.port == 80) builder.encodedAuthority(uri.encodedAuthority?.removeSuffix(":80"))
        upgradedHostOrigins[hostKey] = url
        return builder.build().toString()
    }

    private fun registeredDomain(host: String): String =
        "https://$host".toHttpUrlOrNull()?.topPrivateDomain() ?: host

    private fun isInCooldown(host: String): Boolean {
        val domain = registeredDomain(host)
        val timestamp = cooldownDomains[domain] ?: return false
        if (System.currentTimeMillis() - timestamp >= COOLDOWN_MS) {
            cooldownDomains.remove(domain)
            return false
        }
        return true
    }

    private fun startCooldown(host: String) {
        cooldownDomains[registeredDomain(host)] = System.currentTimeMillis()
    }

    fun onPageStarted(view: ClintWebView, url: String) {
        cachedPageUrl = url
        MediaCaptureStore.updatePageUrl(getTabId(), url)
        exceptionCacheValid = false
        MediaCaptureStore.clearForTab(getTabId())
        if (isActive()) onPageStartedCallback(url)
    }

    fun onPageFinished(view: ClintWebView, url: String) {
        if (url.startsWith("https://", ignoreCase = true)) Uri.parse(url).host?.lowercase()?.let { upgradedHostOrigins.remove(it) }
        cachedPageUrl = url
        MediaCaptureStore.updatePageUrl(getTabId(), url)
        if (url.isNotEmpty()) onTabUrlUpdatedCallback(view, url)
        if (isActive()) onPageFinishedCallback(url) else if (!view.isMediaPlaying) view.evaluateJavascript(TabMediaControl.PAUSE_SCRIPT, null)
    }

    fun onTabUrlRestored(view: ClintWebView, url: String) {
        onTabUrlUpdatedCallback(view, url)
    }

    fun doUpdateVisitedHistory(view: ClintWebView, url: String) {
        val changed = cachedPageUrl?.substringBefore('#') != url.substringBefore('#')
        cachedPageUrl = url
        MediaCaptureStore.updatePageUrl(getTabId(), url)
        if (changed) MediaCaptureStore.clearForTab(getTabId())
        onTabUrlUpdatedCallback(view, url)
    }

    fun shouldOverrideUrlLoading(view: ClintWebView, uri: Uri, isRedirect: Boolean): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return true

        if (ClintExtensions.parentalControlsActive()) {
            if (ClintExtensions.isExtensionPageUrl(uri)) {
                if (ClintExtensions.isPageApproved(view, uri)) return false
                ClintExtensions.requestPageAccess(view, uri)
                return true
            }
            ClintExtensions.clearPageApproval(view)
        }

        if (scheme in internalSchemes) return false

        if (scheme == "intent") {
            return handleIntentScheme(view, uri.toString())
        }

        if (scheme != "http" && scheme != "https") {
            return handleCustomScheme(view, uri)
        }

        if (scheme == "http") {
            val original = uri.toString()
            val upgraded = upgradeForHttpsOnly(original)
            if (upgraded != original) {
                view.loadUrlDeferred(upgraded)
                return true
            }
        }

        if (prefs.getBoolean(PrivacyPrefs.STRIP_TRACKING_PARAMS, PrivacyPrefs.DEFAULT_STRIP_TRACKING_PARAMS)) {
            val original = uri.toString()
            val cleaned = TrackingParams.strip(original)
            if (cleaned != original) {
                view.loadUrlDeferred(cleaned)
                return true
            }
        }

        if (tryOpenInApp(view, uri)) return true

        if (!bypassWebsiteBlocker() && WebsiteBlocker.shouldBlock(prefs, uri.host)) {
            onWebsiteBlockedCallback(uri.toString())
            return true
        }

        if (isActive()) LocalNetworkAccess.askForPage(view.context, uri) { view.loadUrl(uri.toString()) }
        return false
    }

    private fun resolveOpenInAppMode(context: Context, host: String?): String {
        if (isIncognito()) return SitePermissionActivity.PREF_VALUE_ASK
        if (!host.isNullOrEmpty()) {
            val stored = SitePermissionManager.getState(context, host, SitePermissionDatabase.TYPE_OPEN_IN_APP)
            if (stored == SitePermissionDatabase.STATE_STAY || stored == SitePermissionDatabase.STATE_OPEN || stored == SitePermissionDatabase.STATE_ASK) return stored
        }
        return SitePermissionManager.defaultBehavior(context, SitePermissionDatabase.TYPE_OPEN_IN_APP)
    }

    private fun rememberOpenInApp(context: Context, host: String?, state: String) {
        if (isIncognito() || host.isNullOrEmpty()) return
        SitePermissionManager.setState(context, host, SitePermissionDatabase.TYPE_OPEN_IN_APP, state)
    }

    private fun launchOrPromptExternalApp(
        activity: Activity,
        intent: Intent,
        resolveInfo: ResolveInfo,
        sourceHost: String,
        pageHost: String?
    ) {
        val open: () -> Unit = { ignoreErrors { activity.startActivity(intent) } }
        when (resolveOpenInAppMode(activity, pageHost)) {
            SitePermissionDatabase.STATE_OPEN -> activity.runOnUiThread { open() }
            SitePermissionDatabase.STATE_STAY -> Unit
            else -> {
                val pm = activity.packageManager
                val appName = resolveInfo.loadLabel(pm).toString()
                val appIcon = runCatching { resolveInfo.loadIcon(pm) }.getOrNull()
                activity.runOnUiThread {
                    val mainActivity = activity as? MainActivity
                    if (mainActivity == null) {
                        open()
                    } else {
                        mainActivity.uiState.openInAppRequest = OpenInAppRequest(
                            host = sourceHost,
                            matches = listOf(OpenInAppMatch(appName, appIcon, resolveInfo.activityInfo.packageName)),
                            showRemember = !isIncognito() && !pageHost.isNullOrEmpty(),
                            onStayHere = { remember ->
                                if (remember) rememberOpenInApp(activity, pageHost, SitePermissionDatabase.STATE_STAY)
                            },
                            onOpenApp = { _, remember ->
                                if (remember) rememberOpenInApp(activity, pageHost, SitePermissionDatabase.STATE_OPEN)
                                open()
                            }
                        )
                    }
                }
            }
        }
    }

    fun openPopupInApp(view: ClintWebView, uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        return when {
            scheme == "http" || scheme == "https" -> tryOpenInApp(view, uri)
            scheme == "intent" -> handleIntentScheme(view, uri.toString())
            scheme in internalSchemes || TorrentLinks.isMagnet(uri.toString()) -> false
            else -> handleCustomScheme(view, uri)
        }
    }

    private fun handleIntentScheme(view: ClintWebView, uriString: String): Boolean {
        return try {
            val intent = Intent.parseUri(uriString, Intent.URI_INTENT_SCHEME).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                component = null
                selector = null
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pm = view.context.packageManager
            val resolveInfo = resolveActivityCompat(pm, intent)
            val activity = view.context as? Activity

            if (resolveInfo != null && activity != null) {
                val pageHost = pageHost(view)
                val sourceHost = pageHost ?: activity.getString(R.string.open_in_app_dialog_source_fallback)
                launchOrPromptExternalApp(activity, intent, resolveInfo, sourceHost, pageHost)
            } else {
                val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                if (!fallbackUrl.isNullOrEmpty()) view.loadUrlDeferred(fallbackUrl)
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    fun handleCustomScheme(view: ClintWebView, uri: Uri): Boolean {
        val context = view.context
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolveInfo = resolveActivityCompat(pm, intent)
        val activity = context as? Activity

        if (resolveInfo != null && activity != null) {
            val pageHost = pageHost(view)
            val sourceHost = pageHost
                ?: uri.scheme
                ?: activity.getString(R.string.open_in_app_dialog_source_fallback)
            launchOrPromptExternalApp(activity, intent, resolveInfo, sourceHost, pageHost)
            return true
        }

        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            if (!TorrentEngine.isSupported && TorrentLinks.isMagnet(uri.toString())) {
                Toast.makeText(context, R.string.torrent_error_android_version, Toast.LENGTH_LONG).show()
            }
            true
        }
    }

    private fun pageHost(view: ClintWebView): String? = view.url?.let { runCatching { Uri.parse(it).host }.getOrNull() }

    @Suppress("DEPRECATION")
    private fun resolveActivityCompat(pm: PackageManager, intent: Intent): ResolveInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.resolveActivity(intent, 0)
        }
    }

    @Suppress("DEPRECATION")
    private fun queryActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
    }

    private fun cachedBrowserPackages(pm: PackageManager): Set<String> {
        val now = SystemClock.elapsedRealtime()
        val cached = browserPackagesCache
        if (cached != null && now - browserPackagesCachedAt < BROWSER_PACKAGES_TTL_MS) return cached
        val packages = (
            queryActivities(pm, Intent(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                data = Uri.parse("http://example.com/")
            }) +
            queryActivities(pm, Intent(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                data = Uri.parse("https://example.com/")
            })
        ).map { it.activityInfo.packageName }.toSet()
        browserPackagesCache = packages
        browserPackagesCachedAt = now
        return packages
    }

    fun resolveAppMatches(uri: Uri, context: Context): List<ResolveInfo> {
        val pm = context.packageManager
        val browserPackages = cachedBrowserPackages(pm)

        return queryActivities(pm, Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addCategory(Intent.CATEGORY_DEFAULT)
        }).filter { ri ->
            val pkg = ri.activityInfo.packageName
            pkg != context.packageName && pkg !in browserPackages
        }
    }

    fun tryOpenInApp(view: ClintWebView, uri: Uri, force: Boolean = false): Boolean {
        val uriStr = uri.toString()
        val host = uri.host ?: uriStr

        if (!force && isInCooldown(host)) return false

        val context = view.context
        val mode = if (force) SitePermissionActivity.PREF_VALUE_ASK else resolveOpenInAppMode(context, uri.host)
        if (mode == SitePermissionDatabase.STATE_STAY) return false

        val appMatches = resolveAppMatches(uri, context)
        if (appMatches.isEmpty()) return false

        val activity = context as? MainActivity ?: return false

        if (mode == SitePermissionDatabase.STATE_OPEN && appMatches.size == 1) {
            activity.runOnUiThread { openInPackage(context, uri, appMatches[0].activityInfo.packageName) }
            return true
        }

        val canRemember = !force && !isIncognito() && mode == SitePermissionDatabase.STATE_ASK && !uri.host.isNullOrEmpty()

        activity.runOnUiThread {
            val pm = context.packageManager
            val matches = appMatches.map { ri ->
                OpenInAppMatch(
                    label = ri.loadLabel(pm).toString(),
                    icon = runCatching { ri.loadIcon(pm) }.getOrNull(),
                    packageName = ri.activityInfo.packageName
                )
            }
            activity.uiState.openInAppRequest = OpenInAppRequest(
                host = host,
                matches = matches,
                showRemember = canRemember,
                onStayHere = { remember ->
                    if (remember) rememberOpenInApp(context, uri.host, SitePermissionDatabase.STATE_STAY)
                    startCooldown(host)
                    view.loadUrlDeferred(uriStr)
                },
                onOpenApp = { packageName, remember ->
                    if (remember) rememberOpenInApp(context, uri.host, SitePermissionDatabase.STATE_OPEN)
                    openInPackage(context, uri, packageName)
                }
            )
        }
        return true
    }

    private fun openInPackage(context: Context, uri: Uri, packageName: String) {
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {}
    }

    fun isMediaCaptureEnabled(): Boolean =
        prefs[MediaCapturePrefs.ENABLED]

    fun onMediaObserved(request: ClintRequest, pageUrl: String?) {
        if (isMediaCaptureEnabled()) {
            MediaCaptureDetector.onRequestObserved(getTabId(), pageUrl ?: cachedPageUrl, request)
        }
    }

    fun onPageMediaFound(message: JSONObject) {
        if (!isMediaCaptureEnabled()) return
        val items = message.optJSONArray("items") ?: return
        val candidates = (0 until minOf(items.length(), 200)).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val url = item.optString("u").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            PageMediaCandidate(
                url = url,
                label = item.optString("l").takeIf { it.isNotBlank() },
                language = item.optString("g").takeIf { it.isNotBlank() }
            )
        }
        if (candidates.isEmpty()) return
        MediaCaptureDetector.onPageMediaFound(
            getTabId(),
            MediaCaptureStore.pageUrlFor(getTabId()) ?: cachedPageUrl,
            message.optString("f").takeIf { it.isNotBlank() },
            message.optString("ua").takeIf { it.isNotBlank() },
            candidates
        )
    }

    fun onAuthRequest(
        view: ClintWebView,
        host: String,
        realm: String?,
        onSignIn: (String, String) -> Unit,
        onCancel: () -> Unit
    ) {
        if (!isActive()) {
            onCancel()
            return
        }
        val isSecure = view.url?.startsWith("http://", ignoreCase = true) != true
        onHttpAuthRequest(
            HttpAuthRequest(
                host = host,
                realm = realm.orEmpty(),
                isSecure = isSecure,
                onSignIn = onSignIn,
                onCancel = onCancel
            )
        )
    }

    fun onReceivedError(view: ClintWebView, uri: Uri, isHostLookup: Boolean): Boolean {
        val hostKey = uri.host?.lowercase() ?: return false
        val origin = upgradedHostOrigins.remove(hostKey) ?: return false
        if (isHostLookup) return false
        onHttpsOnlyBlocked(
            HttpsOnlyRequest(
                host = hostKey,
                onProceed = {
                    allowedHttpHosts.add(hostKey)
                    view.loadUrlDeferred(origin)
                },
                onCancel = {}
            )
        )
        return true
    }
}
