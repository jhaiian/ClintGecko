package com.jhaiian.clint.customtab

import com.jhaiian.clint.browser.glass.PageCopy
import com.jhaiian.clint.browser.glass.barSurface
import com.jhaiian.clint.browser.glass.rememberPageGlass
import com.jhaiian.clint.ui.ClintDropdownMenu
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.delegates.DownloadFolderPickerHost
import com.jhaiian.clint.browser.delegates.applyWebDarkMode
import com.jhaiian.clint.browser.delegates.downloadFolderPickerIntent
import com.jhaiian.clint.browser.desktop.DesktopMode
import com.jhaiian.clint.browser.desktop.SitePermissionDesktopChoices
import com.jhaiian.clint.browser.dialogs.JsDialog
import com.jhaiian.clint.browser.dialogs.JsDialogRequest
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.browser.webview.ClintWebChromeClient
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.webview.ClintWebViewClient
import com.jhaiian.clint.browser.webview.CustomViewCallback
import com.jhaiian.clint.browser.webview.FileChooserParams
import com.jhaiian.clint.ui.ClintSnackbarHost
import com.jhaiian.clint.ui.OverlayHostActivity
import com.jhaiian.clint.ui.SnackbarHostActivity
import com.jhaiian.clint.ui.glass.GlassPageHost
import com.jhaiian.clint.ui.glass.LocalGlassBackdrops
import com.jhaiian.clint.ui.glass.RegisterGlassOverlay
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.copyToClipboard
import com.jhaiian.clint.util.ignoreErrors

class CustomTabActivity : ClintActivity(), OverlayHostActivity, SnackbarHostActivity, DownloadFolderPickerHost, GlassPageHost {

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    override val snackbarHostState = SnackbarHostState()

    override val glassPage = PageCopy(lifecycle)

    private val desktopMode = DesktopMode(SitePermissionDesktopChoices(this))
    private var webView: ClintWebView? = null
    private var pageTitle by mutableStateOf("")
    private var pageUrl by mutableStateOf("")
    private var jsDialogRequest by mutableStateOf<JsDialogRequest?>(null)
    private var isFullscreen by mutableStateOf(false)
    private var fullscreenCallback: CustomViewCallback? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var folderPickerCallback: ((Uri) -> Unit)? = null

    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        filePathCallback?.onReceiveValue(FileChooserParams.parseResult(result.resultCode, result.data))
        filePathCallback = null
    }

    private val folderPickerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.takeIf { result.resultCode == RESULT_OK }?.let { folderPickerCallback?.invoke(it) }
        folderPickerCallback = null
    }

    override fun pickDownloadFolder(onPicked: (Uri) -> Unit) {
        folderPickerCallback = onPicked
        folderPickerLauncher.launch(downloadFolderPickerIntent())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startUrl = intent.data?.toString()
        if (startUrl == null) {
            finish()
            return
        }
        pageUrl = startUrl
        ClintGecko.init(this)
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)

        val view = ClintWebView(this, profileId = intent.getStringExtra(EXTRA_PROFILE_ID))
        view.settings.javaScriptEnabled = prefs.getBoolean("javascript_enabled", true)
        desktopMode.settleFor(startUrl, false)
        view.settings.desktopMode = desktopMode.enabled
        applyWebDarkMode(view)
        bindDownloads(view)
        view.webViewClient = ClintWebViewClient(
            prefs = prefs,
            onPageStartedCallback = { url -> onPageStarted(view, url) },
            onTabUrlUpdatedCallback = { _, url -> pageUrl = url },
            getTabId = { "custom_tab" }
        )
        view.webChromeClient = ClintWebChromeClient(
            onTitleChanged = { pageTitle = it },
            onUrlChanged = { if (it.isNotEmpty()) pageUrl = it },
            onNewWindowRequest = { view.loadUrl(it) },
            onFullscreenShow = { _, callback -> enterFullscreen(callback) },
            onFullscreenHide = { leaveFullscreen() },
            isFullscreenActive = { isFullscreen },
            onFileChooser = { callback, params -> launchFileChooser(callback, params) },
            onJsDialog = { jsDialogRequest?.cancel(); jsDialogRequest = it }
        )
        webView = view
        glassPage.page = view
        view.loadUrl(startUrl)

        setContent {
            ClintComposeTheme {
                val colors = LocalClintColors.current
                val pageGlass = rememberPageGlass(
                    page = glassPage,
                    bars = !isFullscreen,
                    floating = !isFullscreen && snackbarHostState.currentSnackbarData != null
                )
                RegisterGlassOverlay(pageGlass)
                BackHandler {
                    when {
                        isFullscreen -> fullscreenCallback?.onCustomViewHidden()
                        view.canGoBack() -> view.goBack()
                        else -> finish()
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(colors.surface)
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (!isFullscreen) {
                            CompositionLocalProvider(LocalGlassBackdrops provides pageGlass) {
                                CustomTabBar(
                                    title = pageTitle,
                                    url = pageUrl,
                                    isDesktopMode = desktopMode.enabled,
                                    onClose = { finish() },
                                    onShare = { shareCurrent() },
                                    onCopy = { copyCurrent() },
                                    onDesktopMode = { toggleDesktopMode() },
                                    onOpenInClint = { openInClint() },
                                    modifier = Modifier
                                        .barSurface()
                                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                                )
                            }
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .then(
                                    if (isFullscreen) Modifier
                                    else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                                )
                        ) {
                            val pageProgress = view.pageState.progress
                            if (!isFullscreen && view.pageState.isLoading && pageProgress in 1..99) {
                                LinearProgressIndicator(
                                    progress = { pageProgress / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.primary,
                                    trackColor = colors.divider
                                )
                            }
                            AndroidView(
                                factory = { view },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }
                    overlayContent?.invoke()
                    jsDialogRequest?.let { request -> JsDialog(request) { jsDialogRequest = null } }
                    ClintSnackbarHost(snackbarHostState)
                }
            }
        }
    }

    private fun onPageStarted(view: ClintWebView, url: String) {
        if (DesktopMode.webHostOf(url) == null || desktopMode.releaseReload(url)) return
        if (!desktopMode.settleFor(url, false)) return
        view.settings.desktopMode = desktopMode.enabled
        desktopMode.holdReload(url)
        view.stopLoading()
        view.loadUrl(url)
    }

    private fun toggleDesktopMode() {
        val view = webView ?: return
        desktopMode.toggle(view.url, false)
        view.settings.desktopMode = desktopMode.enabled
        view.reload()
    }

    private fun enterFullscreen(callback: CustomViewCallback) {
        fullscreenCallback = callback
        isFullscreen = true
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun leaveFullscreen() {
        fullscreenCallback = null
        isFullscreen = false
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }

    private fun launchFileChooser(callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = callback
        val mimeTypes = params.acceptTypes.orEmpty().filter { it.contains('/') }
        val content = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeTypes.singleOrNull() ?: "*/*"
            if (mimeTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
            if (params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        return try {
            fileChooserLauncher.launch(Intent.createChooser(content, null))
            true
        } catch (_: ActivityNotFoundException) {
            filePathCallback = null
            false
        }
    }

    private fun currentUrl(): String = pageUrl.ifEmpty { webView?.url ?: intent.data?.toString().orEmpty() }

    private fun shareCurrent() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, currentUrl())
        ignoreErrors { startActivity(Intent.createChooser(send, null)) }
    }

    private fun copyCurrent() {
        copyToClipboard("", currentUrl(), getString(R.string.download_menu_link_copied))
    }

    private fun openInClint() {
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl()))
            .setClass(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ignoreErrors { startActivity(open) }
        finish()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onPause() {
        webView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        jsDialogRequest?.cancel()
        filePathCallback?.onReceiveValue(null)
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PROFILE_ID = "com.jhaiian.clint.extra.CUSTOM_TAB_PROFILE_ID"

        fun intent(context: Context, url: String, profileId: String?): Intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setClass(context, CustomTabActivity::class.java)
                .putExtra(EXTRA_PROFILE_ID, profileId)
    }
}

@Composable
private fun CustomTabBar(
    title: String,
    url: String,
    isDesktopMode: Boolean,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDesktopMode: () -> Unit,
    onOpenInClint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val host = remember(url) { runCatching { Uri.parse(url).host }.getOrNull().orEmpty() }
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = colors.iconTint)
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                text = title.ifEmpty { host },
                color = colors.onSurface,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = host,
                color = colors.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.shortcut_manager_more_options), tint = colors.iconTint)
            }
            ClintDropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                ListMenuItem(Icons.Filled.Share, stringResource(R.string.download_menu_share), checked = false) {
                    menuOpen = false; onShare()
                }
                ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.downloads_sheet_copy_link), checked = false) {
                    menuOpen = false; onCopy()
                }
                ListMenuItem(Icons.Filled.DesktopWindows, stringResource(R.string.desktop_mode), checked = isDesktopMode) {
                    menuOpen = false; onDesktopMode()
                }
                ListMenuItem(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.custom_tab_open_in_clint), checked = false) {
                    menuOpen = false; onOpenInClint()
                }
            }
        }
    }
}
