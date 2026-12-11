package com.jhaiian.clint.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import com.jhaiian.clint.R
import com.jhaiian.clint.bookmarks.BookmarksActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.history.HistoryActivity
import com.jhaiian.clint.util.LocaleHelper

private class QuickAction(val icon: Int, val label: String, val intent: Intent)

class QuickActionsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val localized = LocaleHelper.wrapContext(context)
        val actions = listOf(
            QuickAction(R.drawable.ic_widget_add, localized.getString(R.string.new_tab), Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_NEW_TAB)),
            QuickAction(R.drawable.ic_widget_incognito, localized.getString(R.string.new_incognito_tab), Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_NEW_INCOGNITO_TAB)),
            QuickAction(R.drawable.ic_widget_download, localized.getString(R.string.menu_downloads), Intent(context, DownloadsActivity::class.java)),
            QuickAction(R.drawable.ic_widget_bookmark, localized.getString(R.string.menu_bookmarks), Intent(context, BookmarksActivity::class.java)),
            QuickAction(R.drawable.ic_widget_history, localized.getString(R.string.menu_history), Intent(context, HistoryActivity::class.java))
        )
        val palette = widgetPalette(context)
        provideContent { QuickActionsContent(actions, palette) }
    }
}

class QuickActionsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickActionsWidget()
}

@Composable
private fun QuickActionsContent(actions: List<QuickAction>, palette: WidgetPalette) {
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(56.dp)
                .appWidgetBackground()
                .background(palette.field)
                .cornerRadius(28.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            actions.forEach { action ->
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .clickable(actionStartActivity(action.intent)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(action.icon),
                        contentDescription = action.label,
                        modifier = GlanceModifier.size(24.dp),
                        colorFilter = ColorFilter.tint(palette.icon)
                    )
                }
            }
        }
    }
}
