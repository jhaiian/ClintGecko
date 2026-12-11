package com.jhaiian.clint.shortcuts.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.GridCells
import androidx.glance.appwidget.lazy.LazyVerticalGrid
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.jhaiian.clint.R
import com.jhaiian.clint.shortcuts.ShortcutIconRenderer
import com.jhaiian.clint.shortcuts.ShortcutPinner
import com.jhaiian.clint.shortcuts.ShortcutStore
import com.jhaiian.clint.shortcuts.customShortcutOrder
import com.jhaiian.clint.widget.WidgetPalette
import com.jhaiian.clint.widget.widgetPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ICON_PX = 132
private const val CELL_WIDTH_DP = 76f
private const val MAX_COLUMNS = 5

private class WidgetShortcut(val id: Long, val name: String, val icon: Bitmap, val intent: Intent)

class ShortcutsWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val shortcuts = withContext(Dispatchers.IO) {
            ShortcutStore.getAll(context).sortedWith(customShortcutOrder).map { shortcut ->
                WidgetShortcut(
                    id = shortcut.id.hashCode().toLong(),
                    name = shortcut.name,
                    icon = ShortcutIconRenderer.render(context, shortcut).toDisplayBitmap(ICON_PX),
                    intent = ShortcutPinner.launchIntent(context, shortcut)
                )
            }
        }
        val palette = widgetPalette(context)
        provideContent { WidgetContent(shortcuts, palette) }
    }
}

class ShortcutsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShortcutsWidget()
}

@Composable
private fun WidgetContent(shortcuts: List<WidgetShortcut>, palette: WidgetPalette) {
    val context = LocalContext.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(palette.background)
            .cornerRadius(24.dp)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (shortcuts.isEmpty()) {
            Text(
                text = context.getString(R.string.shortcut_manager_empty),
                style = TextStyle(color = palette.secondaryText, fontSize = 13.sp, textAlign = TextAlign.Center),
                modifier = GlanceModifier.padding(12.dp)
            )
        } else {
            val columns = (LocalSize.current.width.value / CELL_WIDTH_DP).toInt().coerceIn(1, MAX_COLUMNS)
            LazyVerticalGrid(gridCells = GridCells.Fixed(columns), modifier = GlanceModifier.fillMaxSize()) {
                items(shortcuts, itemId = { it.id }) { shortcut ->
                    WidgetCell(shortcut, palette)
                }
            }
        }
    }
}

@Composable
private fun WidgetCell(shortcut: WidgetShortcut, palette: WidgetPalette) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(actionStartActivity(shortcut.intent)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(shortcut.icon),
            contentDescription = null,
            modifier = GlanceModifier.size(44.dp)
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = shortcut.name,
            maxLines = 1,
            style = TextStyle(color = palette.text, fontSize = 11.sp, textAlign = TextAlign.Center),
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp)
        )
    }
}
