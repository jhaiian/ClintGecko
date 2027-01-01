package com.jhaiian.clint.downloads

import com.jhaiian.clint.R

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.delegates.DownloadFolderPickerHost
import com.jhaiian.clint.downloads.torrent.TorrentIntents
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.downloads.torrent.TorrentOrigin
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedsActivity
import com.jhaiian.clint.downloads.torrent.showTorrentDialog
import com.jhaiian.clint.grabber.GrabberActivity
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.ClintSnackbarHost
import com.jhaiian.clint.ui.ConfirmDialogHostActivity
import com.jhaiian.clint.ui.OverlayHostActivity
import com.jhaiian.clint.ui.SnackbarHostActivity
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.ui.theme.ClintComposeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.Activity
import android.content.Context
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.downloads.torrent.TorrentEngine
import com.jhaiian.clint.lucky.LuckyHandoff
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.settings.SettingsActivity
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.copyToClipboard
import com.jhaiian.clint.browser.refreshlink.RefreshLinkTarget

private val CLIPBOARD_LINK_REGEX = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)

open class DownloadsActivity :ClintActivity(), OverlayHostActivity, SnackbarHostActivity, ConfirmDialogHostActivity, DownloadFolderPickerHost {

    protected open val isDownloadReceiver: Boolean get() = false

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    override val snackbarHostState = SnackbarHostState()

    override var confirmDialogConfig: ConfirmDialogConfig?
        get() = uiState.confirmDialogConfig
        set(value) { uiState.confirmDialogConfig = value }

    companion object {
        const val EXTRA_OPEN_ID = "open_download_id"
        const val ACTION_CREATE_TORRENT = "com.jhaiian.clint.downloads.CREATE_TORRENT"

        fun open(context: Context) {
            context.startActivity(
                Intent(context, DownloadsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
        }
    }

    internal lateinit var uiState: DownloadsUiState

    internal var lastRefreshMs = 0L
    internal fun refresh() {}

    internal var manualFolderPickerCallback: ((Uri) -> Unit)? = null
    internal val manualFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            manualFolderPickerCallback?.invoke(uri)
        }
        manualFolderPickerCallback = null
    }

    private var pendingApkItem: DownloadItem? = null
    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val item = pendingApkItem ?: return@registerForActivityResult
        pendingApkItem = null
        if (packageManager.canRequestPackageInstalls()) launchApkInstall(item)
    }

    private val torrentFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openTorrent(TorrentOrigin.Document(uri))
    }

    internal fun pickTorrentFile() {
        torrentFileLauncher.launch(arrayOf(TorrentLinks.MIME_TYPE, "application/octet-stream"))
    }

    internal fun openTorrent(origin: TorrentOrigin, replaces: DownloadItem? = null, onSaveFile: (() -> Unit)? = null) {
        if (!TorrentEngine.isSupported) {
            Toast.makeText(this, R.string.torrent_error_android_version, Toast.LENGTH_LONG).show()
            return
        }
        uiState.closeManualDownload()
        showTorrentDialog(
            origin = origin,
            replaces = replaces,
            onSaveFile = onSaveFile,
            onClosed = { if (isDownloadReceiver) finish() },
            onAdded = ::announceAdded
        )
    }

    override fun pickDownloadFolder(onPicked: (Uri) -> Unit) = launchManualFolderPicker(onPicked)

    fun launchManualFolderPicker(onPicked: (Uri) -> Unit) {
        manualFolderPickerCallback = { uri ->
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            onPicked(uri)
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        manualFolderPickerLauncher.launch(intent)
    }

    private fun announceAdded(filename: String, startPaused: Boolean) {
        val message = getString(if (startPaused) R.string.download_added_paused else R.string.toast_downloading, filename)
        if (isDownloadReceiver) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            return
        }
        showClintSnackbar(
            message = message,
            actionLabel = getString(R.string.download_started_view_action),
            onAction = { DownloadsActivity.open(this) }
        )
    }

    private fun submitManualDownload(submission: ManualDownloadSubmission, onDismiss: () -> Unit, onRename: () -> Unit) {
        val ua = submission.userAgent.ifBlank { ClintGecko.defaultUserAgent() }
        performManualDownload(
            submission = submission,
            userAgent = ua,
            onDismiss = {
                announceAdded(submission.filename, submission.startPaused)
                onDismiss()
                if (isDownloadReceiver) finish()
            },
            onRename = onRename
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        uiState = DownloadsUiState()
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        uiState.libraryViewMode = LibraryViewModeStore.load(prefs)
        DownloadAppearance.read(prefs).let {
            uiState.appearance = it
            uiState.sortKey = it.sortKey
            uiState.sortOrder = it.sortOrder
        }
        handleOpenIntent(intent)
        handleDownloaderIntent(intent)

        if (isDownloadReceiver) {
            setContent {
                ClintComposeTheme {
                    Box {
                        if (uiState.manualDownloadDialogOpen) {
                            androidx.compose.runtime.key(uiState.manualDownloadPrefillUrl, uiState.manualDownloadSession) {
                                DownloadManualDialog(
                                    prefillUrl = uiState.manualDownloadPrefillUrl,
                                    session = uiState.manualDownloadSession,
                                    onDismiss = { finish() },
                                    onSubmit = { submission, onDismiss, onRename -> submitManualDownload(submission, onDismiss, onRename) }
                                )
                            }
                        }
                        ConfirmDialogHost(uiState.confirmDialogConfig) { uiState.confirmDialogConfig = null }
                        uiState.conflictDialogRequest?.let { req ->
                            DownloadConflictDialog(req) { uiState.conflictDialogRequest = null }
                        }
                        overlayContent?.invoke()
                    }
                }
            }
            return
        }

        setContent {
            ClintComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                val everyItem by ClintDownloadManager.downloadsFlow.collectAsState()
                val activeProfileId = remember { ActiveProfile.id(this@DownloadsActivity) }
                val allItems = remember(everyItem) { everyItem.filter { it.isIncognito || it.profileId == activeProfileId } }

                LaunchedEffect(allItems) {
                    val keepScreenOnEnabled = prefs[DownloadSettingsKeys.KEEP_SCREEN_ON]
                    val hasPendingDownloads = allItems.any { it.status in DownloadStatus.NOT_FINISHED }
                    if (keepScreenOnEnabled && hasPendingDownloads) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                var tick by remember { mutableStateOf(0L) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(1000)
                        tick++
                    }
                }

                Box {
                    CompositionLocalProvider(LocalDownloadAppearance provides uiState.appearance) {
                    DownloadsScreen(
                        state = uiState,
                        allItems = allItems,
                        tick = tick,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onOpenItem = { item -> handleOpenItem(item) },
                        onDownloadSettingsClick = {
                            startActivity(Intent(this@DownloadsActivity, SettingsActivity::class.java)
                                .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, "download_settings"))
                        },
                        onGrabberClick = { GrabberActivity.launch(this@DownloadsActivity) },
                        onFeedsClick = if (TorrentEngine.isSupported) { { TorrentFeedsActivity.open(this@DownloadsActivity) } } else null,
                        onPause = { id -> ClintDownloadManager.pauseByUser(this@DownloadsActivity, id) },
                        onResume = { id -> ClintDownloadManager.resume(this@DownloadsActivity, id) },
                        onRetry = { id -> ClintDownloadManager.retryFailed(this@DownloadsActivity, id) },
                        itemActions = DownloadItemActions(
                            onOpen = { item -> handleOpenItem(item) },
                            onShare = { item -> shareFile(item) },
                            onOpenFolder = { item -> openFolder(item) },
                            onRename = { item -> uiState.renameItem = item },
                            onRedownload = { item -> redownload(item) },
                            onRedownloadOptions = { item -> showRedownloadDialog(item) },
                            onChangeSettings = { item -> uiState.changeSettingsItem = item },
                            onUpdateLink = { item -> uiState.updateLinkItem = item },
                            onUpdateLinkInBrowser = { item -> openBrowserForRefreshLink(item) },
                            onRemove = { item -> uiState.deleteConfirmItems = listOf(item) },
                            onCopyLink = { item -> copyDownloadLink(item) },
                            onCopyFilename = { item -> copyFileName(item) },
                            onCopyPath = { item -> copyFilePath(item) },
                            onProperties = { item -> uiState.propertiesItem = item },
                            onPlayWithLucky = { item -> playWithLucky(item) },
                            onTorrentDetails = { item -> uiState.torrentDetailsId = item.id }
                        ),
                        onAddClick = { uiState.manualDownloadDialogOpen = true },
                        onPasteClick = { downloadFromClipboard() },
                        onDeleteSelectedClick = { items -> uiState.deleteConfirmItems = items },
                        onDeleteConfirmed = { items, deleteFromStorage -> executeDelete(items, deleteFromStorage) },
                        onMultiRedownload = { items -> multiRedownload(items); uiState.exitSelectionMode() },
                        onMultiCopyLink = { items -> copyToClipboard("", items.joinToString("\n") { it.url }, getString(R.string.download_menu_link_copied)) },
                        onMultiCopyFilename = { items -> copyToClipboard("", items.joinToString("\n") { it.filename }, getString(R.string.download_menu_filename_copied)) },
                        onMultiCopyPath = { items -> copyToClipboard("", items.joinToString("\n") { pathFor(it) }, getString(R.string.download_menu_path_copied)) },
                        onSubmitManualDownload = { submission, onDismiss, onRename -> submitManualDownload(submission, onDismiss, onRename) }
                    )
                    }
                    ConfirmDialogHost(uiState.confirmDialogConfig) { uiState.confirmDialogConfig = null }
                    uiState.conflictDialogRequest?.let { req ->
                        DownloadConflictDialog(req) { uiState.conflictDialogRequest = null }
                    }
                    overlayContent?.invoke()
                    ClintSnackbarHost(hostState = snackbarHostState)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenIntent(intent)
        handleDownloaderIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        uiState.appearance = DownloadAppearance.read(PreferenceManager.getDefaultSharedPreferences(this))
        ClintDownloadManager.resumeTimeoutPaused(this)
    }

    private fun pathFor(item: DownloadItem): String = when {
        item.file != null -> item.file.absolutePath
        item.contentUri != null -> {
            val uri = Uri.parse(item.contentUri)
            val seg = uri.lastPathSegment ?: item.contentUri
            when {
                seg.startsWith("primary:") -> "/storage/emulated/0/${seg.removePrefix("primary:")}"
                seg.contains(":") -> { val p = seg.split(":", limit = 2); "/storage/${p[0]}/${p[1]}" }
                else -> item.contentUri
            }
        }
        else -> item.filename
    }

    private fun executeDelete(toRemove: List<DownloadItem>, deleteFromStorage: Boolean) {
        val count = toRemove.size
        if (count == 0) return
        uiState.deleteProgress = DeleteProgress(0, count)
        lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                toRemove.forEachIndexed { index, item ->
                    ClintDownloadManager.remove(this@DownloadsActivity, item.id, deleteFromStorage)
                    val done = index + 1
                    withContext(Dispatchers.Main) { uiState.deleteProgress = DeleteProgress(done, count) }
                }
            }
            uiState.deleteProgress = null
            uiState.exitSelectionMode()
            Toast.makeText(this@DownloadsActivity, getString(R.string.downloads_items_removed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun downloadFromClipboard() {
        val text = clipboardText().orEmpty()
        val magnet = TorrentLinks.findMagnet(text)
        val url = CLIPBOARD_LINK_REGEX.find(text)?.value?.trimEnd('.', ',', ';', ':', '!', '?')
        when {
            magnet != null -> openTorrent(TorrentOrigin.Magnet(magnet))
            url != null -> uiState.openManualDownload(url)
            else -> showClintSnackbar(message = getString(R.string.download_clipboard_no_link))
        }
    }

    private fun clipboardText(): String? {
        val clip = getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()
    }

    private fun handleDownloaderIntent(intent: Intent?) {
        val torrent = intent?.let(TorrentIntents::origin)
        if (torrent != null) {
            openTorrent(torrent)
            return
        }
        val incoming = parseIncomingDownload(intent) ?: return
        uiState.openManualDownload(incoming.url, incoming.session)
    }

    private fun handleOpenIntent(intent: Intent?) {
        if (intent != null && intent.action == ACTION_CREATE_TORRENT) {
            intent.action = null
            uiState.torrentCreatorOpen = true
            return
        }
        val id = intent?.getIntExtra(EXTRA_OPEN_ID, -1) ?: return
        if (id == -1) return
        val item = ClintDownloadManager.findItem(id) ?: return
        handleOpenItem(item)
    }

    internal fun handleOpenItem(item: DownloadItem) {
        if (item.status != DownloadStatus.COMPLETE) return
        if (item.isTorrentFolder) {
            uiState.torrentDetailsId = item.id
            return
        }
        if (!fileStillExists(item)) {
            Toast.makeText(this, getString(R.string.download_file_missing), Toast.LENGTH_SHORT).show()
            return
        }
        if (TorrentLinks.isTorrentFile(item.filename) && TorrentLinks.opensInClint(this)) {
            openTorrent(item.file?.let { TorrentOrigin.LocalFile(it) } ?: TorrentOrigin.Document(Uri.parse(item.contentUri)))
            return
        }
        val ext = when {
            item.file != null -> item.file.extension.lowercase()
            item.contentUri != null -> item.filename.substringAfterLast('.').lowercase()
            else -> return
        }
        if (ext == "apk") handleApkOpen(item) else openFile(item)
    }

    private fun fileStillExists(item: DownloadItem): Boolean = when {
        item.file != null -> item.file.exists()
        item.contentUri != null -> runCatching {
            DocumentFile.fromSingleUri(this, Uri.parse(item.contentUri))?.exists() == true
        }.getOrDefault(false)
        else -> false
    }

    private fun handleApkOpen(item: DownloadItem) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.install_apk_dialog_title),
            message = getString(R.string.install_apk_dialog_message, item.filename),
            positiveLabel = getString(R.string.install_apk_dialog_confirm),
            onPositive = {
                if (packageManager.canRequestPackageInstalls()) launchApkInstall(item)
                else showInstallPermissionDialog(item)
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun showInstallPermissionDialog(item: DownloadItem) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.install_apk_permission_title),
            message = getString(R.string.install_apk_permission_message),
            positiveLabel = getString(R.string.action_open_settings),
            onPositive = {
                pendingApkItem = item
                installPermissionLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                )
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun launchApkInstall(item: DownloadItem) {
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {}
    }

    private fun multiRedownload(items: List<DownloadItem>) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.redownload_multi_confirm_title, items.size),
            message = getString(R.string.redownload_multi_confirm_message),
            positiveLabel = getString(R.string.redownload_confirm_action),
            onPositive = {
                items.forEach { ClintDownloadManager.redownloadItem(this, it) }
                lastRefreshMs = 0L
                uiState.exitSelectionMode()
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun shareFile(item: DownloadItem) {
        if (item.isTorrentFolder) {
            handleOpenItem(item)
            return
        }
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, item.filename))
        } catch (_: Exception) {}
    }

    private fun openFolder(item: DownloadItem) {
        DownloadFolderOpener.open(this, item.file, item.contentUri)?.let(::showOpenFolderError)
    }

    private fun showOpenFolderError(path: String) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.open_folder_error_title),
            message = getString(R.string.open_folder_error_message, path),
            positiveLabel = getString(R.string.action_ok)
        )
    }

    private fun redownload(item: DownloadItem) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.redownload_confirm_title),
            message = getString(R.string.redownload_confirm_message),
            positiveLabel = getString(R.string.redownload_confirm_action),
            onPositive = {
                lastRefreshMs = 0L
                ClintDownloadManager.redownloadItem(this, item)
            },
            negativeLabel = getString(R.string.action_cancel)
        )
    }

    private fun copyDownloadLink(item: DownloadItem) {
        copyToClipboard(getString(R.string.download_dialog_link_clip_label), item.mega?.link?.takeIf { it.isNotBlank() } ?: item.url, getString(R.string.download_menu_link_copied))
    }

    private fun copyFileName(item: DownloadItem) {
        copyToClipboard(getString(R.string.download_menu_copy_filename), item.filename, getString(R.string.download_menu_filename_copied))
    }

    private fun copyFilePath(item: DownloadItem) {
        val path = when {
            item.file != null -> item.file.absolutePath
            item.contentUri != null -> {
                val uri = Uri.parse(item.contentUri)
                val segment = uri.lastPathSegment ?: item.contentUri
                when {
                    segment.startsWith("primary:") -> "/storage/emulated/0/${segment.removePrefix("primary:")}"
                    segment.contains(":") -> {
                        val parts = segment.split(":", limit = 2)
                        "/storage/${parts[0]}/${parts[1]}"
                    }
                    else -> item.contentUri
                }
            }
            else -> return
        }
        copyToClipboard(getString(R.string.download_menu_copy_path), path, getString(R.string.download_menu_path_copied))
    }

    private fun openFile(item: DownloadItem) {
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val uri = when {
            item.file != null -> FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file)
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_: Exception) {}
    }

    private fun playWithLucky(item: DownloadItem) {
        val ext = item.filename.substringAfterLast('.').lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        val uri = when {
            item.file != null -> runCatching { FileProvider.getUriForFile(this, "$packageName.fileprovider", item.file) }.getOrNull()
            item.contentUri != null -> Uri.parse(item.contentUri)
            else -> null
        } ?: return
        LuckyHandoff.playFile(this, uri, item.filename.substringBeforeLast('.'), mime)
    }

    private fun openBrowserForRefreshLink(item: DownloadItem) {
        startActivity(RefreshLinkTarget.of(item).intent(this))
    }

}
