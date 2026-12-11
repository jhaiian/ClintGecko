package com.jhaiian.clint.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.GridCells
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.LazyVerticalGrid
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.bookmarks.Bookmark
import com.jhaiian.clint.bookmarks.BookmarkManager
import com.jhaiian.clint.bookmarks.collectDescendantIds
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.home.HomeTileIconFetcher
import com.jhaiian.clint.browser.home.HomeTileStore
import com.jhaiian.clint.browser.home.allSites
import com.jhaiian.clint.browser.home.readHomepageLayout
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.ui.FaviconCache
import com.jhaiian.clint.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val MAX_ITEMS = 100
private const val ICON_PX = 72
private const val ICON_LOAD_TIMEOUT_MS = 4000L
private const val ICON_LOAD_PARALLELISM = 8
private const val GRID_CELL_WIDTH_DP = 80f
private const val MAX_GRID_COLUMNS = 6

internal class WidgetBookmark(val id: Long, val title: String, val host: String, val icon: Bitmap?, val intent: Intent)

private class BookmarksWidgetState(
    val title: String,
    val items: List<WidgetBookmark>,
    val emptyText: String,
    val emptyIntent: Intent?,
    val layout: BookmarksWidgetLayout,
    val palette: WidgetPalette
)

class BookmarksWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val settings = BookmarksWidgetConfig.read(context, appWidgetId)
        val localized = LocaleHelper.wrapContext(context)
        val state = withContext(Dispatchers.IO) { loadState(context, localized, appWidgetId, settings) }
        provideContent { BookmarksWidgetContent(state) }
    }
}

class BookmarksWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BookmarksWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        BookmarksWidgetConfig.remove(context, appWidgetIds)
    }
}

internal class SourceEntry(val id: Long, val url: String, val title: String, val loadIcon: suspend () -> Bitmap?)

private class SourceContent(val title: String, val entries: List<SourceEntry>, val emptyText: Int, val missingFolder: Boolean = false)

private suspend fun loadState(
    context: Context,
    localized: Context,
    appWidgetId: Int,
    settings: BookmarksWidgetSettings
): BookmarksWidgetState {
    val content = when (val source = settings.source) {
        BookmarksWidgetSource.AllBookmarks ->
            SourceContent(localized.getString(R.string.bookmarks_title), bookmarkEntries(context, BookmarkManager.getAll(context)), R.string.bookmarks_empty)
        BookmarksWidgetSource.HomeFavorites ->
            SourceContent(localized.getString(R.string.bookmarks_widget_home_favorites), favoriteEntries(context), R.string.bookmarks_widget_favorites_empty)
        is BookmarksWidgetSource.Folder -> folderContent(context, localized, source.id)
    }
    val icons = loadIcons(content.entries)
    val items = widgetBookmarks(context, content.entries, icons)
    return BookmarksWidgetState(
        title = content.title,
        items = items,
        emptyText = localized.getString(if (content.missingFolder) R.string.bookmarks_widget_folder_missing else content.emptyText),
        emptyIntent = if (content.missingFolder) {
            Intent(context, BookmarksWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        } else null,
        layout = settings.layout,
        palette = widgetPalette(context)
    )
}

internal fun widgetBookmarks(context: Context, entries: List<SourceEntry>, icons: List<Bitmap?>): List<WidgetBookmark> =
    entries.mapIndexed { index, entry ->
        val host = Uri.parse(entry.url).host.orEmpty()
        WidgetBookmark(
            id = entry.id,
            title = entry.title.ifBlank { host.ifBlank { entry.url } },
            host = host,
            icon = icons[index],
            intent = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(entry.url))
        )
    }

private fun folderContent(context: Context, localized: Context, folderId: Long): SourceContent {
    val folders = BookmarkManager.getAllFoldersFlat(context)
    val folder = folders.firstOrNull { it.id == folderId }
        ?: return SourceContent(localized.getString(R.string.bookmarks_title), emptyList(), R.string.bookmarks_folder_empty, missingFolder = true)
    val ids = setOf(folder.id) + collectDescendantIds(folders, setOf(folder.id))
    val bookmarks = BookmarkManager.getAll(context).filter { it.folderId in ids }
    return SourceContent(folder.name, bookmarkEntries(context, bookmarks), R.string.bookmarks_folder_empty)
}

private fun bookmarkEntries(context: Context, bookmarks: List<Bookmark>): List<SourceEntry> =
    bookmarks.take(MAX_ITEMS).map { bookmark ->
        SourceEntry(bookmark.id, bookmark.url, bookmark.title) {
            loadFavicon(context, bookmark.faviconUrl.ifBlank { FaviconCache.faviconUrlFor(bookmark.url) })
        }
    }

private fun favoriteEntries(context: Context): List<SourceEntry> {
    val profileId = ActiveProfile.id(context)
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    val tileProfile = profileId.takeIf { readHomepageLayout(context, prefs, profileId).separateTiles }
    return HomeTileStore.load(context, tileProfile).allSites().take(MAX_ITEMS).map { site ->
        SourceEntry(site.id.hashCode().toLong(), site.url, site.title) {
            val tileIcon = if (site.customIcon) {
                HomeTileStore.loadIcon(context, site.id)
            } else {
                HomeTileIconFetcher.cached(site.url) ?: HomeTileIconFetcher.load(context, site.url)
            }
            tileIcon ?: loadFavicon(context, FaviconCache.faviconUrlFor(site.url))
        }
    }
}

internal suspend fun loadIcons(entries: List<SourceEntry>): List<Bitmap?> {
    val gate = Semaphore(ICON_LOAD_PARALLELISM)
    val deadline = SystemClock.elapsedRealtime() + ICON_LOAD_TIMEOUT_MS
    return coroutineScope {
        entries.map { entry ->
            async {
                gate.withPermit {
                    val remaining = deadline - SystemClock.elapsedRealtime()
                    if (remaining <= 0) null else withTimeoutOrNull(remaining) { entry.loadIcon() }
                }?.let { Bitmap.createScaledBitmap(it, ICON_PX, ICON_PX, true) }
            }
        }.awaitAll()
    }
}

internal suspend fun loadFavicon(context: Context, faviconUrl: String): Bitmap? =
    suspendCancellableCoroutine { continuation ->
        FaviconCache.load(context, faviconUrl) { if (continuation.isActive) continuation.resume(it) }
    }

@Composable
private fun BookmarksWidgetContent(state: BookmarksWidgetState) {
    val palette = state.palette
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(palette.background)
            .cornerRadius(24.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = state.title,
            maxLines = 1,
            style = TextStyle(color = palette.accent, fontSize = 13.sp),
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
        )
        when {
            state.items.isEmpty() -> EmptyState(state)
            state.layout == BookmarksWidgetLayout.GRID -> BookmarkGrid(state.items, palette)
            else -> BookmarkList(state.items, palette)
        }
    }
}

@Composable
private fun EmptyState(state: BookmarksWidgetState) {
    val modifier = GlanceModifier.fillMaxSize()
    Box(
        modifier = state.emptyIntent?.let { modifier.clickable(actionStartActivity(it)) } ?: modifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = state.emptyText,
            style = TextStyle(color = state.palette.secondaryText, fontSize = 13.sp, textAlign = TextAlign.Center),
            modifier = GlanceModifier.padding(12.dp)
        )
    }
}

@Composable
internal fun BookmarkList(items: List<WidgetBookmark>, palette: WidgetPalette) {
    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        items(items, itemId = { it.id }) { bookmark ->
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clickable(actionStartActivity(bookmark.intent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookmarkIcon(bookmark, palette, 36.dp)
                Spacer(GlanceModifier.width(12.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = bookmark.title,
                        maxLines = 1,
                        style = TextStyle(color = palette.text, fontSize = 14.sp)
                    )
                    if (bookmark.host.isNotEmpty()) {
                        Text(
                            text = bookmark.host,
                            maxLines = 1,
                            style = TextStyle(color = palette.secondaryText, fontSize = 12.sp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkGrid(items: List<WidgetBookmark>, palette: WidgetPalette) {
    val columns = (LocalSize.current.width.value / GRID_CELL_WIDTH_DP).toInt().coerceIn(1, MAX_GRID_COLUMNS)
    LazyVerticalGrid(gridCells = GridCells.Fixed(columns), modifier = GlanceModifier.fillMaxSize()) {
        items(items, itemId = { it.id }) { bookmark ->
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clickable(actionStartActivity(bookmark.intent)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BookmarkIcon(bookmark, palette, 44.dp)
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = bookmark.title,
                    maxLines = 1,
                    style = TextStyle(color = palette.text, fontSize = 11.sp, textAlign = TextAlign.Center),
                    modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun BookmarkIcon(bookmark: WidgetBookmark, palette: WidgetPalette, size: Dp) {
    Box(
        modifier = GlanceModifier.size(size).background(palette.field).cornerRadius(size / 4),
        contentAlignment = Alignment.Center
    ) {
        if (bookmark.icon != null) {
            Image(
                provider = ImageProvider(bookmark.icon),
                contentDescription = null,
                modifier = GlanceModifier.size(size * 0.6f)
            )
        } else {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_bookmark),
                contentDescription = null,
                modifier = GlanceModifier.size(size * 0.55f),
                colorFilter = ColorFilter.tint(palette.accent)
            )
        }
    }
}
