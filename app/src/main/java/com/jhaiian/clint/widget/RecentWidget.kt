package com.jhaiian.clint.widget

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.searchEngineFor
import com.jhaiian.clint.browser.searchQueryUrlFor
import com.jhaiian.clint.history.SearchHistoryManager
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.ui.FaviconCache
import com.jhaiian.clint.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_RECENT = 6

private class RecentWidgetState(
    val title: String,
    val items: List<WidgetBookmark>,
    val emptyText: String,
    val palette: WidgetPalette
)

class RecentWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val localized = LocaleHelper.wrapContext(context)
        val state = withContext(Dispatchers.IO) { loadState(context, localized) }
        provideContent { RecentWidgetContent(state) }
    }
}

class RecentWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentWidget()
}

private suspend fun loadState(context: Context, localized: Context): RecentWidgetState {
    val locked = ParentalControls.isProtected(context, ParentalControls.AREA_HISTORY)
    val entries = if (locked) emptyList() else recentEntries(context)
    val icons = loadIcons(entries)
    return RecentWidgetState(
        title = localized.getString(R.string.recent_widget_label),
        items = widgetBookmarks(context, entries, icons),
        emptyText = localized.getString(if (locked) R.string.recent_widget_locked else R.string.history_empty),
        palette = widgetPalette(context)
    )
}

private fun recentEntries(context: Context): List<SourceEntry> {
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    return SearchHistoryManager.getRecent(context).take(MAX_RECENT).mapIndexed { index, item ->
        val isPage = item.query.startsWith("http")
        val url = if (isPage) item.query else searchQueryUrlFor(prefs, searchEngineFor(prefs), Uri.encode(item.query))
        SourceEntry(index.toLong(), url, item.title.ifBlank { item.query }) {
            if (isPage) loadFavicon(context, FaviconCache.faviconUrlFor(url)) else null
        }
    }
}

@Composable
private fun RecentWidgetContent(state: RecentWidgetState) {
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
        if (state.items.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = state.emptyText,
                    style = TextStyle(color = palette.secondaryText, fontSize = 13.sp, textAlign = TextAlign.Center),
                    modifier = GlanceModifier.padding(12.dp)
                )
            }
        } else {
            BookmarkList(state.items, palette)
        }
    }
}
