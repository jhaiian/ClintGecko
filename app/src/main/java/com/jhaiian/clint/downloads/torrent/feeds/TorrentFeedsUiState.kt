package com.jhaiian.clint.downloads.torrent.feeds

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.webview.LocalNetworkAccess
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.downloads.torrent.TorrentNetwork
import com.jhaiian.clint.downloads.torrent.TorrentOrigin
import com.jhaiian.clint.downloads.torrent.TorrentProxy
import com.jhaiian.clint.downloads.torrent.showTorrentDialog
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.settings.common.stored
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.showClintSnackbar
import com.jhaiian.clint.util.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal enum class TorrentFeedsDialog { NOTICE, ADD, EDIT, RULE, INTERVAL }

@Stable
internal class TorrentFeedsUiState(private val activity: TorrentFeedsActivity) {

    private val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
    private var loading: Job? = null

    val profileId: String = ActiveProfile.id(activity)

    var openFeedId by mutableStateOf<Long?>(null)
        private set
    var dialog by mutableStateOf<TorrentFeedsDialog?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<Int?>(null)
        private set
    var interval by prefs.stored(DownloadSettingsKeys.TORRENT_FEED_INTERVAL_MINUTES) {
        TorrentFeedMonitor.schedule(activity, intervalChanged = true)
    }

    fun show(target: TorrentFeedsDialog) {
        error = null
        dialog = target
    }

    fun clearError() {
        error = null
    }

    fun closeDialog() {
        loading?.cancel()
        isLoading = false
        dialog = null
    }

    fun startAdding() = show(if (prefs[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN]) TorrentFeedsDialog.ADD else TorrentFeedsDialog.NOTICE)

    fun acceptNotice(vpnOnly: Boolean) {
        TorrentNetwork.acceptNotice(activity, vpnOnly)
        show(TorrentFeedsDialog.ADD)
    }

    fun open(feed: TorrentFeed) {
        openFeedId = feed.id
        markOpened(feed.id)
    }

    fun close() {
        openFeedId?.let(::markOpened)
        openFeedId = null
    }

    private fun markOpened(id: Long) = store { TorrentFeeds.markOpened(activity, id) }

    private fun store(work: () -> Unit) {
        activity.lifecycleScope.launch(Dispatchers.IO) { work() }
    }

    fun add(text: String) {
        val url = text.trim().toHttpUrlOrNull() ?: return
        withAccess(url) { load(url.toString()) }
    }

    private fun withAccess(url: HttpUrl, action: () -> Unit) {
        if (TorrentProxy.active(activity) != null) action()
        else LocalNetworkAccess.askForFeed(activity, url.host, showDialog = { activity.confirmDialogConfig = it }, onGranted = action)
    }

    private fun load(url: String) {
        if (isLoading || dialog != TorrentFeedsDialog.ADD) return
        isLoading = true
        error = null
        loading = activity.lifecycleScope.launch {
            try {
                if (withContext(Dispatchers.IO) { TorrentFeeds.exists(activity, url, profileId) }) {
                    error = R.string.torrent_feed_exists
                    return@launch
                }
                val page = runInterruptible(Dispatchers.IO) { TorrentFeedClient.page(activity, url) }
                val id = withContext(Dispatchers.IO) { TorrentFeeds.add(activity, url, page, profileId) }
                TorrentFeedMonitor.schedule(activity)
                openFeedId = id
                dialog = null
            } catch (e: TorrentFeedException) {
                ensureActive()
                error = e.failure.message
            } finally {
                if (isActive) isLoading = false
            }
        }
    }

    fun edit(feed: TorrentFeed, name: String, address: String) {
        val url = address.trim().toHttpUrlOrNull() ?: return
        activity.lifecycleScope.launch {
            val isTaken = withContext(Dispatchers.IO) {
                TorrentFeeds.exists(activity, url.toString(), profileId, exceptId = feed.id).also { taken ->
                    if (!taken) TorrentFeeds.edit(activity, feed.id, name.trim(), url.toString())
                }
            }
            if (isTaken) {
                error = R.string.torrent_feed_exists
                return@launch
            }
            dialog = null
            if (url.toString() != feed.url) withAccess(url) { refresh(listOf(feed)) }
        }
    }

    fun refresh(feeds: List<TorrentFeed>) = TorrentFeedMonitor.refresh(activity, feeds)

    fun saveRule(feed: TorrentFeed, rule: TorrentFeedRule) {
        dialog = null
        store { TorrentFeeds.saveRule(activity, feed, rule) }
        if (rule.isEnabled && !feed.rule.isEnabled) askForBackgroundWork()
    }

    private fun askForBackgroundWork() {
        val powerManager = activity.getSystemService(PowerManager::class.java)
        if (powerManager.isIgnoringBatteryOptimizations(activity.packageName)) return
        activity.confirmDialogConfig = ConfirmDialogConfig(
            title = activity.getString(R.string.battery_opt_rationale_title),
            message = activity.getString(R.string.battery_opt_rationale_message),
            positiveLabel = activity.getString(R.string.action_allow),
            onPositive = {
                activity.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${activity.packageName}"))
                )
            },
            negativeLabel = activity.getString(R.string.action_not_now)
        )
    }

    fun confirmRemoval(feed: TorrentFeed) {
        activity.confirmDialogConfig = ConfirmDialogConfig(
            title = activity.getString(R.string.torrent_feed_remove_title, feed.name),
            message = activity.getString(R.string.torrent_feed_remove_message),
            positiveLabel = activity.getString(R.string.torrent_feed_remove),
            onPositive = {
                openFeedId = null
                store {
                    TorrentFeeds.remove(activity, feed.id)
                    TorrentFeedMonitor.schedule(activity)
                }
            },
            negativeLabel = activity.getString(R.string.action_cancel)
        )
    }

    fun download(entry: TorrentFeedEntry) {
        val origin = TorrentLinks.findMagnet(entry.link)?.let { TorrentOrigin.Magnet(it) } ?: TorrentOrigin.FeedLink(entry.link)
        activity.showTorrentDialog(origin) { name, startPaused ->
            store { TorrentFeeds.markAdded(activity, entry.id) }
            activity.showClintSnackbar(
                message = activity.getString(if (startPaused) R.string.download_added_paused else R.string.toast_downloading, name),
                actionLabel = activity.getString(R.string.download_started_view_action),
                onAction = { DownloadsActivity.open(activity) }
            )
        }
    }
}
