package com.jhaiian.clint.downloads.torrent.feeds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadDialogToggle
import com.jhaiian.clint.downloads.torrent.TorrentNoticeDialog
import com.jhaiian.clint.settings.browser.HomepageChoiceDialog
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val MANUAL_ONLY = 0
private const val HALF_HOUR = 30
private const val HOUR = 60
private const val RULE_MAX_LINES = 6
private const val ADDRESS_MAX_LINES = 5
private val INTERVAL_CHOICES = listOf(HALF_HOUR, HOUR, 3 * HOUR, 6 * HOUR, 12 * HOUR, 24 * HOUR, MANUAL_ONLY)

@Composable
internal fun TorrentFeedsDialogs(state: TorrentFeedsUiState, feed: TorrentFeed?, entries: List<TorrentFeedEntry>) {
    when (state.dialog) {
        TorrentFeedsDialog.NOTICE -> TorrentNoticeDialog(onAccept = state::acceptNotice, onDismiss = state::closeDialog)
        TorrentFeedsDialog.ADD -> AddFeedDialog(state)
        TorrentFeedsDialog.EDIT -> if (feed != null) EditFeedDialog(state, feed)
        TorrentFeedsDialog.RULE -> if (feed != null) FeedRuleDialog(state, feed, entries)
        TorrentFeedsDialog.INTERVAL -> TorrentFeedIntervalDialog(
            current = state.interval,
            onConfirm = { state.interval = it; state.closeDialog() },
            onDismiss = state::closeDialog
        )
        null -> {}
    }
}

@Composable
private fun AddFeedDialog(state: TorrentFeedsUiState) {
    var address by rememberSaveable { mutableStateOf("") }
    ClintDialog(
        title = stringResource(R.string.torrent_feed_add),
        onDismiss = state::closeDialog,
        footer = {
            ClintDialogActionFooter(
                onCancel = state::closeDialog,
                positiveLabel = stringResource(R.string.action_add),
                onPositive = { state.add(address) },
                positiveEnabled = !state.isLoading && address.trim().toHttpUrlOrNull() != null
            )
        }
    ) {
        FeedAddressField(
            address,
            onValueChange = { address = it; state.clearError() },
            error = state.error,
            hint = stringResource(if (state.isLoading) R.string.torrent_feed_loading else R.string.torrent_feed_add_message),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            enabled = !state.isLoading
        )
    }
}

@Composable
private fun EditFeedDialog(state: TorrentFeedsUiState, feed: TorrentFeed) {
    var name by rememberSaveable { mutableStateOf(feed.name) }
    var address by rememberSaveable { mutableStateOf(feed.url) }
    ClintDialog(
        title = stringResource(R.string.torrent_feed_edit),
        onDismiss = state::closeDialog,
        footer = {
            ClintDialogActionFooter(
                onCancel = state::closeDialog,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = { state.edit(feed, name, address) },
                positiveEnabled = name.isNotBlank() && address.trim().toHttpUrlOrNull() != null
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ClintOutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.torrent_feed_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FeedAddressField(address, onValueChange = { address = it; state.clearError() }, error = state.error)
        }
    }
}

@Composable
private fun FeedAddressField(
    value: String,
    onValueChange: (String) -> Unit,
    error: Int?,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true
) {
    val isInvalid = value.isNotBlank() && value.trim().toHttpUrlOrNull() == null
    val message = when {
        error != null -> stringResource(error)
        isInvalid -> stringResource(R.string.torrent_list_url_invalid)
        else -> hint
    }
    ClintOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.torrent_feed_address)) },
        enabled = enabled,
        isError = error != null || isInvalid,
        maxLines = ADDRESS_MAX_LINES,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
        supportingText = message?.let { { Text(it) } },
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun FeedRuleDialog(state: TorrentFeedsUiState, feed: TorrentFeed, entries: List<TorrentFeedEntry>) {
    val colors = LocalClintColors.current
    var isEnabled by rememberSaveable { mutableStateOf(feed.rule.isEnabled) }
    var include by rememberSaveable { mutableStateOf(feed.rule.include) }
    var exclude by rememberSaveable { mutableStateOf(feed.rule.exclude) }
    var oncePerEpisode by rememberSaveable { mutableStateOf(feed.rule.oncePerEpisode) }
    val matching by produceState(0, entries, include, exclude) {
        value = withContext(Dispatchers.Default) {
            val rule = TorrentFeedRule(include = include, exclude = exclude)
            entries.count { rule.matches(it.title) }
        }
    }
    ClintDialog(
        title = stringResource(R.string.torrent_feed_auto_title),
        onDismiss = state::closeDialog,
        footer = {
            ClintDialogActionFooter(
                onCancel = state::closeDialog,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = { state.saveRule(feed, TorrentFeedRule(isEnabled, include.trim(), exclude.trim(), oncePerEpisode)) }
            )
        }
    ) {
        SettingsSection(colors.dialogSectionBackground, bottomSpacing = 8.dp) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                DownloadDialogToggle(
                    title = stringResource(R.string.torrent_feed_auto_title),
                    summary = stringResource(R.string.torrent_feed_auto_new_only),
                    checked = isEnabled,
                    onToggle = { isEnabled = !isEnabled }
                )
                if (isEnabled) {
                    DownloadDialogToggle(
                        title = stringResource(R.string.torrent_feed_once_title),
                        summary = stringResource(R.string.torrent_feed_once_summary),
                        checked = oncePerEpisode,
                        onToggle = { oncePerEpisode = !oncePerEpisode }
                    )
                }
            }
        }
        if (isEnabled) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ClintOutlinedTextField(
                    value = include,
                    onValueChange = { include = it },
                    label = { Text(stringResource(R.string.torrent_feed_include)) },
                    maxLines = RULE_MAX_LINES,
                    supportingText = { Text(stringResource(R.string.torrent_feed_include_message)) },
                    modifier = Modifier.fillMaxWidth()
                )
                ClintOutlinedTextField(
                    value = exclude,
                    onValueChange = { exclude = it },
                    label = { Text(stringResource(R.string.torrent_feed_exclude)) },
                    maxLines = RULE_MAX_LINES,
                    supportingText = { Text(stringResource(R.string.torrent_feed_exclude_message)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.torrent_feed_matching, matching, entries.size),
                    color = colors.primary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun TorrentFeedIntervalDialog(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) = HomepageChoiceDialog(
    title = stringResource(R.string.torrent_feed_interval_title),
    options = INTERVAL_CHOICES.map { it.toString() to feedIntervalLabel(it) },
    current = current.toString(),
    onConfirm = { onConfirm(it.toInt()) },
    onDismiss = onDismiss
)

@Composable
internal fun feedIntervalLabel(minutes: Int): String = when (minutes) {
    MANUAL_ONLY -> stringResource(R.string.torrent_feed_interval_manual)
    HALF_HOUR -> stringResource(R.string.torrent_feed_interval_half_hour)
    HOUR -> stringResource(R.string.torrent_feed_interval_hour)
    else -> pluralStringResource(R.plurals.torrent_feed_interval_hours, minutes / HOUR, minutes / HOUR)
}
