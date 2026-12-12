package com.jhaiian.clint.grabber

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.material3.SnackbarHostState
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.DownloadDestinationGate
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.downloads.LibraryViewMode
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.mediacapture.VideoPreviewActivity
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.ClintSnackbarHost
import com.jhaiian.clint.ui.ConfirmDialogHostActivity
import com.jhaiian.clint.ui.SnackbarHostActivity
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.util.copyToClipboard
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

class GrabberActivity : ClintActivity(), SnackbarHostActivity, ConfirmDialogHostActivity {

    override val snackbarHostState = SnackbarHostState()

    override var confirmDialogConfig: ConfirmDialogConfig?
        get() = uiState.confirmDialogConfig
        set(value) {
            uiState.confirmDialogConfig = value
        }

    private val uiState = GrabberUiState()
    private val probed = HashSet<String>()
    private val probePermits = Semaphore(PROBE_CONCURRENCY)
    private lateinit var prefs: SharedPreferences
    private lateinit var session: GrabberSession
    private lateinit var scanner: GrabberScanner
    private lateinit var prober: GrabberSizeProbe
    private var snapshot: GrabberPageSnapshot? = null
    private var snapshotToken = 0L
    private var scanJob: Job? = null
    private var probeJob: Job = Job()
    private val itemActions = GrabberItemActions(
        onPreviewMedia = ::previewMedia,
        onCopyLinks = ::copyLinks,
        onShareLinks = ::shareLinks,
        onOpenInBrowser = ::openInBrowser,
        onDownloadLinks = { links -> startDownloads(paused = false, links = links) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ClintGecko.init(this)

        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        snapshotToken = intent.getLongExtra(EXTRA_TOKEN, 0L)
        snapshot = GrabberHandoff.peek(snapshotToken)
        session = GrabberSession(
            userAgent = intent.getStringExtra(EXTRA_USER_AGENT) ?: ClintGecko.defaultUserAgent(),
            cookieStoreId = intent.getStringExtra(EXTRA_COOKIE_STORE),
            isIncognito = intent.getBooleanExtra(EXTRA_INCOGNITO, false)
        )
        scanner = GrabberScanner(this, session)
        prober = GrabberSizeProbe(session)

        uiState.url = intent.getStringExtra(EXTRA_URL).orEmpty()
        uiState.title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        uiState.depth = prefs[GrabberPrefs.DEPTH].coerceIn(GrabberPrefs.MIN_DEPTH, GrabberPrefs.MAX_DEPTH)
        uiState.enabledTypes = GrabberPrefs.readTypes(prefs)
        uiState.customExtensions = prefs[GrabberPrefs.CUSTOM_EXTENSIONS]
        uiState.showFullNames = prefs[GrabberPrefs.FULL_NAMES]
        uiState.groupByType = prefs[GrabberPrefs.GROUP_BY_TYPE]
        uiState.hideDownloaded = prefs[GrabberPrefs.HIDE_DOWNLOADED]
        uiState.viewMode = LibraryViewMode.fromKey(prefs[GrabberPrefs.VIEW_MODE])

        trackDownloadedUrls()
        startScan()

        setContent {
            ClintComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                GrabberScreen(
                    state = uiState,
                    session = session,
                    maxContentWidth = maxContentWidth,
                    onExit = { finish() },
                    onRescan = ::startScan,
                    onCancelScan = ::cancelScan,
                    onDepthChange = ::changeDepth,
                    onTypeToggle = ::toggleType,
                    onFullNamesChange = ::changeFullNames,
                    onGroupByTypeChange = ::changeGroupByType,
                    onHideDownloadedChange = ::changeHideDownloaded,
                    onViewModeChange = ::changeViewMode,
                    onSubmitUrl = ::submitUrl,
                    onSaveCustom = ::saveCustom,
                    onDownload = { startDownloads(paused = false) },
                    onAddPaused = { startDownloads(paused = true) },
                    actions = itemActions
                )
                ConfirmDialogHost(uiState.confirmDialogConfig) { uiState.confirmDialogConfig = null }
                ClintSnackbarHost(hostState = snackbarHostState)
            }
        }
    }

    override fun onDestroy() {
        scanJob?.cancel()
        probeJob.cancel()
        if (isFinishing) GrabberHandoff.release(snapshotToken)
        super.onDestroy()
    }

    private fun startScan() {
        val url = uiState.url
        if (url.isBlank()) return
        scanJob?.cancel()
        resetProbe()
        uiState.beginScan()
        val request = GrabberScanRequest(url, uiState.depth, snapshot)
        scanJob = lifecycleScope.launch {
            scanner.scan(request).collect { update ->
                uiState.applyUpdate(update)
                probe(update.links)
            }
        }
    }

    private fun cancelScan() {
        scanJob?.cancel()
        uiState.scanning = false
    }

    private fun resetProbe() {
        probeJob.cancel()
        probeJob = Job(lifecycleScope.coroutineContext[Job])
        probed.clear()
    }

    private fun probe(links: List<GrabberLink>) {
        val referer = uiState.url
        for (link in links) {
            if (probed.size >= MAX_PROBED) return
            if (!probed.add(link.url)) continue
            lifecycleScope.launch(probeJob + Dispatchers.IO) {
                val size = probePermits.withPermit { prober.sizeOf(link, referer) }
                if (size > 0L) uiState.sizes[link.url] = size
            }
        }
    }

    private fun changeDepth(level: Int) {
        if (level == uiState.depth) return
        uiState.depth = level
        prefs[GrabberPrefs.DEPTH] = level
        startScan()
    }

    private fun toggleType(type: GrabberFileType) {
        uiState.toggleType(type)
        GrabberPrefs.writeTypes(prefs, uiState.enabledTypes)
    }

    private fun changeFullNames(enabled: Boolean) {
        uiState.showFullNames = enabled
        prefs[GrabberPrefs.FULL_NAMES] = enabled
    }

    private fun changeGroupByType(enabled: Boolean) {
        uiState.groupByType = enabled
        prefs[GrabberPrefs.GROUP_BY_TYPE] = enabled
    }

    private fun changeHideDownloaded(enabled: Boolean) {
        uiState.hideDownloaded = enabled
        prefs[GrabberPrefs.HIDE_DOWNLOADED] = enabled
    }

    private fun changeViewMode(mode: LibraryViewMode) {
        uiState.viewMode = mode
        prefs[GrabberPrefs.VIEW_MODE] = mode.key
    }

    private fun trackDownloadedUrls() {
        lifecycleScope.launch {
            ClintDownloadManager.downloadsFlow
                .map { items -> items.mapTo(HashSet(items.size)) { it.url } }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collect { uiState.downloadedUrls = it }
        }
    }

    private fun copyLinks(links: List<GrabberLink>) {
        if (links.isEmpty()) return
        copyToClipboard(
            getString(R.string.download_dialog_link_clip_label),
            links.joinToString("\n") { it.url },
            getString(if (links.size == 1) R.string.download_menu_link_copied else R.string.grabber_links_copied)
        )
    }

    private fun shareLinks(links: List<GrabberLink>) {
        if (links.isEmpty()) return
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, links.joinToString("\n") { it.url })
        startActivity(Intent.createChooser(send, getString(R.string.share_url)))
    }

    private fun openInBrowser(link: GrabberLink) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(link.url))
        )
        finish()
    }

    private fun previewMedia(link: GrabberLink) {
        val referer = uiState.url
        lifecycleScope.launch {
            val cookies = withContext(Dispatchers.IO) {
                link.url.toHttpUrlOrNull()?.let { session.cookiesFor(it) }.orEmpty()
            }
            VideoPreviewActivity.startDirect(this@GrabberActivity, link.url, link.name, session.userAgent, referer, cookies)
        }
    }

    private fun submitUrl(url: String) {
        if (url != uiState.url) {
            uiState.url = url
            uiState.title = ""
        }
        startScan()
    }

    private fun saveCustom(raw: String) {
        val extensions = parseGrabberExtensions(raw)
        val joined = extensions.joinToString(", ")
        uiState.customExtensions = joined
        prefs[GrabberPrefs.CUSTOM_EXTENSIONS] = joined
        uiState.enabledTypes =
            if (extensions.isEmpty()) uiState.enabledTypes - GrabberFileType.CUSTOM else uiState.enabledTypes + GrabberFileType.CUSTOM
        GrabberPrefs.writeTypes(prefs, uiState.enabledTypes)
    }

    private fun startDownloads(paused: Boolean, links: List<GrabberLink> = uiState.selectedLinks) {
        if (links.isEmpty()) return
        val unmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY]
        if (!paused && unmeteredOnly && isNetworkMetered()) {
            confirmDialogConfig = ConfirmDialogConfig(
                title = getString(R.string.download_metered_warning_title),
                message = getString(R.string.download_metered_warning_message),
                positiveLabel = getString(R.string.action_yes),
                onPositive = { beginBatch(links, paused = false, unmeteredOnly = false) },
                negativeLabel = getString(R.string.action_no),
                onNegative = { beginBatch(links, paused = false, unmeteredOnly = true) },
                neutralLabel = getString(R.string.action_cancel)
            )
            return
        }
        beginBatch(links, paused, unmeteredOnly)
    }

    private fun isNetworkMetered(): Boolean =
        getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true

    private fun beginBatch(links: List<GrabberLink>, paused: Boolean, unmeteredOnly: Boolean) {
        val mode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
        val customUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)
        val gated = DownloadDestinationGate.blocks(this, mode, customUri) { newMode, newUri ->
            enqueueBatch(links, paused, unmeteredOnly, newMode, newUri)
        }
        if (!gated) enqueueBatch(links, paused, unmeteredOnly, mode, customUri)
    }

    private fun enqueueBatch(
        links: List<GrabberLink>,
        paused: Boolean,
        unmeteredOnly: Boolean,
        locationMode: String,
        customLocationUri: String?
    ) {
        val referer = uiState.url
        lifecycleScope.launch {
            val cookies = withContext(Dispatchers.IO) {
                links.associate { link ->
                    link.url to link.url.toHttpUrlOrNull()?.let { session.cookiesFor(it) }.orEmpty()
                }
            }
            val usedNames = HashSet<String>()
            var count = 0
            for (link in links) {
                if (ClintDownloadManager.findActiveDownloadForUrl(link.url) != null) continue
                ClintDownloadManager.enqueue(
                    context = this@GrabberActivity,
                    url = link.url,
                    filename = uniqueFilename(link.name, usedNames),
                    userAgent = session.userAgent,
                    referer = referer,
                    cookies = cookies[link.url].orEmpty(),
                    retryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED],
                    unmeteredOnly = unmeteredOnly,
                    splitParts = prefs[DownloadSettingsKeys.SPLIT_PARTS],
                    multithreadingParts = prefs[DownloadSettingsKeys.MULTITHREADING_PARTS],
                    speedLimitBytesPerSec = resolveSpeedLimitBytesPerSec(
                        this@GrabberActivity,
                        prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT],
                        prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT]
                    ),
                    locationMode = locationMode,
                    customLocationUri = customLocationUri,
                    categorizeEnabled = DownloadCategories.isEnabled(this@GrabberActivity),
                    pageUrl = referer,
                    startPaused = paused,
                    incognito = session.isIncognito
                )
                count++
            }
            announce(links, count, paused)
        }
    }

    private fun announce(links: List<GrabberLink>, count: Int, paused: Boolean) {
        if (count == 0) {
            showClintSnackbar(getString(R.string.grabber_already_downloading))
            return
        }
        uiState.setSelected(links.map { it.url }, false)
        showClintSnackbar(
            message = getString(if (paused) R.string.media_capture_batch_added else R.string.media_capture_batch_started, count),
            actionLabel = getString(R.string.download_started_view_action),
            onAction = { DownloadsActivity.open(this) }
        )
    }

    private fun uniqueFilename(name: String, used: MutableSet<String>): String {
        val clean = DownloadFileHelper.sanitizeFileName(name)
        if (used.add(clean.lowercase(Locale.ROOT))) return clean
        val dot = clean.lastIndexOf('.')
        val stem = if (dot > 0) clean.substring(0, dot) else clean
        val extension = if (dot > 0) clean.substring(dot) else ""
        var counter = 2
        while (true) {
            val candidate = "$stem ($counter)$extension"
            if (used.add(candidate.lowercase(Locale.ROOT))) return candidate
            counter++
        }
    }

    companion object {
        private const val EXTRA_URL = "grabber_url"
        private const val EXTRA_TITLE = "grabber_title"
        private const val EXTRA_TOKEN = "grabber_token"
        private const val EXTRA_USER_AGENT = "grabber_user_agent"
        private const val EXTRA_COOKIE_STORE = "grabber_cookie_store"
        private const val EXTRA_INCOGNITO = "grabber_incognito"
        private const val PROBE_CONCURRENCY = 4
        private const val MAX_PROBED = 500

        internal fun launch(
            context: Context,
            url: String = "",
            title: String = "",
            isIncognito: Boolean = false,
            userAgent: String? = null,
            cookieStoreId: String? = null,
            snapshot: GrabberPageSnapshot? = null
        ) {
            val token = snapshot?.let { GrabberHandoff.put(it) } ?: 0L
            context.startActivity(
                Intent(context, GrabberActivity::class.java)
                    .putExtra(EXTRA_URL, url)
                    .putExtra(EXTRA_TITLE, title)
                    .putExtra(EXTRA_TOKEN, token)
                    .putExtra(EXTRA_USER_AGENT, userAgent)
                    .putExtra(EXTRA_COOKIE_STORE, cookieStoreId)
                    .putExtra(EXTRA_INCOGNITO, isIncognito)
            )
        }
    }
}
