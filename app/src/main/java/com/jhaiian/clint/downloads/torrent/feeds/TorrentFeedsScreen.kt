package com.jhaiian.clint.downloads.torrent.feeds

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.AdaptiveWidthContainer
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.glass.GlassTopBarScaffold
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.formatTimeAgo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val CARD_SHAPE = RoundedCornerShape(20.dp)

@Composable
internal fun TorrentFeedsScreen(state: TorrentFeedsUiState, maxContentWidth: Dp?, onExit: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalClintColors.current
    val openFeedId = state.openFeedId
    val changes by TorrentFeeds.changes.collectAsState()
    val running by TorrentFeedChecker.running.collectAsState()
    val feeds by produceState<List<TorrentFeed>?>(null, changes) {
        value = withContext(Dispatchers.IO) { TorrentFeeds.ofProfile(context, state.profileId) }
    }
    val entries by produceState<List<TorrentFeedEntry>?>(null, openFeedId, changes) {
        value = openFeedId?.let { id -> withContext(Dispatchers.IO) { TorrentFeeds.entries(context, id) } }
    }
    val openFeed = feeds?.firstOrNull { it.id == openFeedId }

    LaunchedEffect(Unit) {
        val stored = withContext(Dispatchers.IO) { TorrentFeeds.ofProfile(context, state.profileId) }
        TorrentFeedMonitor.refreshStale(context, stored)
    }
    BackHandler(enabled = openFeedId != null, onBack = state::close)

    GlassPage {
        GlassTopBarScaffold(
            topBar = {
                FeedsToolbar(state, openFeed, feeds.orEmpty(), running, onBack = { if (openFeedId != null) state.close() else onExit() })
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }
        ) { topInset ->
            val padding = PaddingValues(start = 16.dp, top = 16.dp + topInset, end = 16.dp, bottom = 96.dp)
            Box(Modifier.fillMaxSize()) {
                AdaptiveWidthContainer(maxContentWidth) {
                    if (openFeed != null) FeedEntries(state, openFeed, entries, padding) else FeedList(state, feeds, running, padding)
                }
                if (openFeed == null && !feeds.isNullOrEmpty()) {
                    FloatingActionButton(
                        onClick = state::startAdding,
                        containerColor = colors.buttonBackground,
                        contentColor = colors.buttonIconTint,
                        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 24.dp, end = 20.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.torrent_feed_add))
                    }
                }
            }
        }
    }
    TorrentFeedsDialogs(state, openFeed, entries.orEmpty())
}

@Composable
private fun FeedsToolbar(
    state: TorrentFeedsUiState,
    openFeed: TorrentFeed?,
    feeds: List<TorrentFeed>,
    running: Set<Long>,
    onBack: () -> Unit
) {
    val colors = LocalClintColors.current
    val shown = if (openFeed != null) listOf(openFeed) else feeds
    GlassTopBar(colors.surface, elevation = 4.dp) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.onSurface)
            }
            Text(
                openFeed?.name ?: stringResource(R.string.torrent_feeds_title),
                color = colors.onSurface,
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            if (shown.any { it.id in running }) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = colors.primary, strokeWidth = 2.dp)
                }
            } else if (shown.isNotEmpty()) {
                ToolbarButton(Icons.Filled.Refresh, R.string.torrent_feed_refresh) { state.refresh(shown) }
            }
            if (openFeed != null) {
                ToolbarButton(Icons.Filled.Edit, R.string.torrent_feed_edit) { state.show(TorrentFeedsDialog.EDIT) }
                ToolbarButton(Icons.Filled.Delete, R.string.torrent_feed_remove) { state.confirmRemoval(openFeed) }
            } else {
                ToolbarButton(Icons.Filled.Update, R.string.torrent_feed_interval_title) { state.show(TorrentFeedsDialog.INTERVAL) }
            }
        }
    }
}

@Composable
private fun ToolbarButton(icon: ImageVector, @StringRes label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = stringResource(label), tint = LocalClintColors.current.iconTint)
    }
}

@Composable
private fun FeedList(state: TorrentFeedsUiState, feeds: List<TorrentFeed>?, running: Set<Long>, padding: PaddingValues) {
    if (feeds == null) return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (feeds.isEmpty()) item(key = "empty") { NoFeeds(onAdd = state::startAdding) }
        items(feeds, key = { it.id }) { feed ->
            FeedRow(feed, isChecking = feed.id in running, onClick = { state.open(feed) }, modifier = Modifier.animateItem())
        }
    }
}

@Composable
private fun FeedRow(feed: TorrentFeed, isChecking: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Row(
        modifier
            .fillMaxWidth()
            .glassCard(GlassSurface.LIST_CARDS, CARD_SHAPE, colors.cardBackground)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeedIcon(isHighlighted = feed.rule.isEnabled)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                feed.name,
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            FeedStatus(feed, isChecking)
            if (feed.newCount > 0) {
                Text(
                    pluralStringResource(R.plurals.torrent_feed_new_count, feed.newCount, feed.newCount),
                    color = colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedIcon(isHighlighted: Boolean) {
    val colors = LocalClintColors.current
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isHighlighted) colors.primary.copy(alpha = 0.18f) else colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.RssFeed,
            contentDescription = null,
            tint = if (isHighlighted) colors.primary else colors.iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun FeedStatus(feed: TorrentFeed, isChecking: Boolean) {
    val colors = LocalClintColors.current
    val text = when {
        isChecking -> stringResource(R.string.torrent_feed_loading)
        feed.failure != null -> stringResource(feed.failure.message)
        else -> stringResource(R.string.torrent_feed_updated, formatTimeAgo(feed.checkedAt, LocalConfiguration.current.locales[0]))
    }
    Text(
        text,
        color = if (feed.failure != null && !isChecking) colors.colorError else colors.secondaryText,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun NoFeeds(onAdd: () -> Unit) {
    val colors = LocalClintColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(colors.cardBackground), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.RssFeed, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(32.dp))
        }
        Text(
            stringResource(R.string.torrent_feeds_empty),
            color = colors.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp)
        )
        Text(
            stringResource(R.string.torrent_feeds_empty_message),
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(
            Modifier
                .padding(top = 20.dp)
                .clip(CircleShape)
                .background(colors.primary)
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(start = 16.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.torrent_feed_add),
                color = colors.onPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun FeedEntries(state: TorrentFeedsUiState, feed: TorrentFeed, entries: List<TorrentFeedEntry>?, padding: PaddingValues) {
    val colors = LocalClintColors.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "rule") { FeedRuleCard(feed.rule, onClick = { state.show(TorrentFeedsDialog.RULE) }) }
        if (feed.failure != null) {
            item(key = "failure") {
                Text(
                    stringResource(feed.failure.message),
                    color = colors.colorError,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        if (entries?.isEmpty() == true) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.torrent_feed_no_entries),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)
                )
            }
        }
        items(entries.orEmpty(), key = { it.id }) { entry ->
            FeedEntryRow(entry, onClick = { state.download(entry) }, modifier = Modifier.animateItem())
        }
    }
}

@Composable
private fun FeedRuleCard(rule: TorrentFeedRule, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    val summary = when {
        !rule.isEnabled -> stringResource(R.string.torrent_feed_auto_summary)
        rule.include.isBlank() -> stringResource(R.string.torrent_feed_auto_all)
        else -> rule.include.lines().filter { it.isNotBlank() }.joinToString("\n") { it.trim() }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .glassCard(GlassSurface.LIST_CARDS, CARD_SHAPE, if (rule.isEnabled) lerp(colors.cardBackground, colors.primary, 0.16f) else colors.cardBackground)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeedIcon(isHighlighted = rule.isEnabled)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(stringResource(R.string.torrent_feed_auto_title), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                summary,
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        ClintSwitch(checked = rule.isEnabled)
    }
}

@Composable
private fun FeedEntryRow(entry: TorrentFeedEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val locale = LocalConfiguration.current.locales[0]
    val details = listOfNotNull(
        formatFileSize(entry.sizeBytes).takeIf { entry.sizeBytes > 0L },
        formatTimeAgo(entry.publishedAt, locale).takeIf { entry.publishedAt > 0L }
    ).joinToString("  \u2022  ")
    val status = when (entry.state) {
        TorrentFeedEntryState.LISTED -> null
        TorrentFeedEntryState.WAITING -> R.string.torrent_feed_entry_waiting
        TorrentFeedEntryState.ADDED -> R.string.torrent_feed_entry_added
        TorrentFeedEntryState.FAILED -> R.string.torrent_feed_entry_failed
    }
    val isFailed = entry.state == TorrentFeedEntryState.FAILED
    Row(
        modifier
            .fillMaxWidth()
            .glassCard(GlassSurface.LIST_CARDS, CARD_SHAPE, colors.cardBackground)
            .clickable(onClickLabel = stringResource(R.string.torrent_add_title), onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(entry.title, color = colors.onSurface, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty()) {
                Text(details, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            if (status != null) {
                Text(
                    stringResource(status),
                    color = if (isFailed) colors.colorError else colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        Icon(
            when (entry.state) {
                TorrentFeedEntryState.LISTED -> Icons.Filled.Download
                TorrentFeedEntryState.WAITING -> Icons.Filled.HourglassBottom
                TorrentFeedEntryState.ADDED -> Icons.Filled.CheckCircle
                TorrentFeedEntryState.FAILED -> Icons.Filled.ErrorOutline
            },
            contentDescription = null,
            tint = when (entry.state) {
                TorrentFeedEntryState.ADDED -> colors.primary
                TorrentFeedEntryState.FAILED -> colors.colorError
                else -> colors.iconTint
            },
            modifier = Modifier.size(22.dp)
        )
    }
}
