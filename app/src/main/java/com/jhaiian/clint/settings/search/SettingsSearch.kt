package com.jhaiian.clint.settings.search

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.BuildConfig
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentEngine
import com.jhaiian.clint.settings.SettingsDestination
import com.jhaiian.clint.settings.about.AboutSettings
import com.jhaiian.clint.settings.accessibility.AccessibilitySettings
import com.jhaiian.clint.settings.backuprestore.BackupRestoreSettings
import com.jhaiian.clint.settings.browser.BrowserSettings
import com.jhaiian.clint.settings.browser.HomepageRows
import com.jhaiian.clint.settings.browser.SuggestionRows
import com.jhaiian.clint.settings.browser.VideoPlayerRows
import com.jhaiian.clint.settings.common.LocalSettingsTopInset
import com.jhaiian.clint.settings.common.SettingsGroupSpec
import com.jhaiian.clint.settings.datasaver.DataSaverSettings
import com.jhaiian.clint.settings.devtools.DevToolsSettings
import com.jhaiian.clint.settings.downloads.DownloadAppearanceSettings
import com.jhaiian.clint.settings.downloads.DownloadSettings
import com.jhaiian.clint.settings.downloads.TorrentSettings
import com.jhaiian.clint.settings.find.FindSettings
import com.jhaiian.clint.settings.lookandfeel.LiquidGlassSettings
import com.jhaiian.clint.settings.lookandfeel.LookAndFeelSettings
import com.jhaiian.clint.settings.misc.MiscSettings
import com.jhaiian.clint.settings.parental.ParentalSettings
import com.jhaiian.clint.settings.performance.PerformanceSettings
import com.jhaiian.clint.settings.privacy.PrivacySettings
import com.jhaiian.clint.settings.site.SiteSettings
import com.jhaiian.clint.settings.translations.TranslationSettings
import com.jhaiian.clint.settings.update.UpdateSettings
import com.jhaiian.clint.ui.glass.GlassCard
import com.jhaiian.clint.ui.glass.GlassLookStore
import com.jhaiian.clint.ui.glass.GlassPage
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTopBar
import com.jhaiian.clint.ui.listscreen.ClintSearchField
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.theme.LocalClintColors
import java.text.Normalizer

class SettingsSearchEntry internal constructor(
    val destination: SettingsDestination,
    @StringRes val title: Int,
    @StringRes val summary: Int?,
    @StringRes val section: Int?,
    val icon: ImageVector,
    val extras: List<Int>,
    val highlight: Boolean
)

class SettingsSearchResult internal constructor(
    val destination: SettingsDestination,
    val highlightTitle: String?
)

private class ResolvedEntry(
    val entry: SettingsSearchEntry,
    val title: String,
    val summary: String?,
    val category: String,
    val normalizedTitle: String,
    val normalizedRest: String
)

private fun MutableList<SettingsSearchEntry>.page(context: Context, destination: SettingsDestination, groups: List<SettingsGroupSpec>) {
    groups.forEach { group ->
        group.rows.filter { it.isAvailable(context) }.forEach { spec ->
            add(SettingsSearchEntry(destination, spec.title, spec.summary, group.label, spec.icon, spec.keywords, true))
        }
    }
}

private fun MutableList<SettingsSearchEntry>.category(destination: SettingsDestination) {
    val summary = destination.summary.takeUnless { destination.summaryShowsVersion }
    add(SettingsSearchEntry(destination, destination.title, summary, null, destination.icon, emptyList(), false))
}

internal fun buildSettingsSearchEntries(context: Context): List<SettingsSearchEntry> = buildList {
    SettingsDestination.entries.filter { it.parent == null }.forEach { category(it) }

    page(context, SettingsDestination.LOOK_AND_FEEL, LookAndFeelSettings.groups)

    page(context, SettingsDestination.LIQUID_GLASS, LiquidGlassSettings.groups)

    page(context, SettingsDestination.BROWSER, BrowserSettings.groups)

    page(context, SettingsDestination.VIDEO_PLAYER, VideoPlayerRows.groups)

    page(context, SettingsDestination.HOMEPAGE, HomepageRows.groups)

    page(context, SettingsDestination.SUGGESTIONS, SuggestionRows.groups)

    page(context, SettingsDestination.PRIVACY, PrivacySettings.groups)

    page(context, SettingsDestination.PARENTAL_CONTROLS, ParentalSettings.groups)

    page(context, SettingsDestination.SITE_SETTINGS, SiteSettings.groups)

    page(context, SettingsDestination.ACCESSIBILITY, AccessibilitySettings.groups)

    page(context, SettingsDestination.DATA_SAVER, DataSaverSettings.groups)

    page(context, SettingsDestination.PERFORMANCE, PerformanceSettings.groups)

    page(context, SettingsDestination.DOWNLOADS, DownloadSettings.groups)

    page(context, SettingsDestination.DOWNLOAD_APPEARANCE, DownloadAppearanceSettings.groups)

    if (TorrentEngine.isSupported) page(context, SettingsDestination.TORRENTS, TorrentSettings.groups)

    page(context, SettingsDestination.BACKUP_RESTORE, BackupRestoreSettings.groups)

    if (!BuildConfig.IS_FOSS) page(context, SettingsDestination.UPDATES, UpdateSettings.groups)

    page(context, SettingsDestination.TRANSLATIONS, TranslationSettings.groups)

    page(context, SettingsDestination.FIND_IN_PAGE, FindSettings.groups)

    page(context, SettingsDestination.MISC, MiscSettings.groups)

    page(context, SettingsDestination.DEVELOPER_TOOLS, DevToolsSettings.groups)

    page(context, SettingsDestination.ABOUT, AboutSettings.groups)
}

private val CombiningMarks = Regex("\\p{Mn}+")

private fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(CombiningMarks, "").lowercase()

private fun resolveEntries(context: Context): List<ResolvedEntry> =
    buildSettingsSearchEntries(context).map { entry ->
        val title = context.getString(entry.title)
        val summary = entry.summary?.let { context.getString(it) }
        val category = context.getString(entry.destination.title)
        val rest = buildString {
            append(category)
            entry.section?.let { append(' ').append(context.getString(it)) }
            summary?.let { append(' ').append(it) }
            entry.extras.forEach { append(' ').append(context.getString(it)) }
        }
        ResolvedEntry(entry, title, summary, category, normalizeForSearch(title), normalizeForSearch(rest))
    }

private fun searchEntries(entries: List<ResolvedEntry>, query: String): List<ResolvedEntry> {
    val tokens = normalizeForSearch(query).split(' ', '\t').filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    return entries
        .mapNotNull { resolved ->
            var total = 0
            for (token in tokens) {
                val inTitle = resolved.normalizedTitle.indexOf(token)
                val score = when {
                    inTitle == 0 || (inTitle > 0 && resolved.normalizedTitle[inTitle - 1] == ' ') -> 4
                    inTitle > 0 -> 3
                    resolved.normalizedRest.contains(token) -> 1
                    else -> return@mapNotNull null
                }
                total += score
            }
            resolved to total
        }
        .sortedByDescending { it.second }
        .map { it.first }
}

@Composable
fun SettingsSearchToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalClintColors.current
    GlassTopBar(colors.background) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.onSurface)
            }
            ClintSearchField(
                query = query,
                onQueryChange = onQueryChange,
                hint = stringResource(R.string.settings_search_hint),
                onClose = onClose,
                autoFocus = query.isEmpty()
            )
        }
    }
}

@Composable
fun SettingsSearchResults(query: String, onResultClick: (SettingsSearchResult) -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val glassLook by GlassLookStore.look(context).collectAsState()
    val entries = remember(context, configuration, glassLook) { resolveEntries(context) }
    val results = remember(entries, query) { searchEntries(entries, query) }
    val maxContentWidth = rememberMaxContentWidth(context)
    val topInset = LocalSettingsTopInset.current

    GlassPage {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when {
                query.isBlank() -> SearchMessage(stringResource(R.string.settings_search_prompt), showIcon = true)
                results.isEmpty() -> SearchMessage(stringResource(R.string.settings_search_no_results, query.trim()), showIcon = true)
                else -> LazyColumn(
                    modifier = Modifier
                        .then(if (maxContentWidth != null) Modifier.widthIn(max = maxContentWidth) else Modifier.fillMaxWidth())
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results) { resolved ->
                        SearchResultCard(resolved) {
                            keyboardController?.hide()
                            onResultClick(
                                SettingsSearchResult(
                                    destination = resolved.entry.destination,
                                    highlightTitle = if (resolved.entry.highlight) resolved.title else null
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(text: String, showIcon: Boolean) {
    val colors = LocalClintColors.current
    Box(Modifier.fillMaxSize().padding(top = LocalSettingsTopInset.current).padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (showIcon) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(48.dp))
            }
            Text(
                text,
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun SearchResultCard(resolved: ResolvedEntry, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    GlassCard(
        surface = GlassSurface.SETTINGS_CARDS,
        shape = RoundedCornerShape(14.dp),
        color = colors.cardBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(resolved.entry.icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(resolved.title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                resolved.summary?.let {
                    Text(
                        it,
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (resolved.entry.highlight) {
                    Text(
                        resolved.category,
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}
