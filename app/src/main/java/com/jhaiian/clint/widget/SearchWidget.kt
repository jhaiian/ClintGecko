package com.jhaiian.clint.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.BuiltInSearchEngine
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.customSearchEngineName
import com.jhaiian.clint.browser.isCustomEngineKey
import com.jhaiian.clint.browser.searchEngineFor
import com.jhaiian.clint.browser.searchHomeUrlFor
import com.jhaiian.clint.ui.SharpFavicon
import com.jhaiian.clint.util.LocaleHelper
import kotlinx.coroutines.withTimeoutOrNull

private const val ICON_PX = 96
private const val FAVICON_TIMEOUT_MS = 2500L

private class SearchWidgetState(
    val hint: String,
    val voiceLabel: String,
    val incognitoLabel: String,
    val engineIcon: Bitmap?,
    val palette: WidgetPalette
)

class SearchWidget(private val wide: Boolean = false) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val localized = LocaleHelper.wrapContext(context)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val engine = searchEngineFor(prefs)
        val engineName = if (isCustomEngineKey(engine)) {
            customSearchEngineName(prefs).ifBlank { localized.getString(R.string.engine_custom) }
        } else {
            localized.getString((BuiltInSearchEngine.of(engine) ?: BuiltInSearchEngine.DEFAULT).titleRes)
        }
        val homeUrl = searchHomeUrlFor(prefs, engine)
        val favicon = SharpFavicon.cached(homeUrl)
            ?: withTimeoutOrNull(FAVICON_TIMEOUT_MS) { SharpFavicon.load(context, homeUrl) }
        val state = SearchWidgetState(
            hint = localized.getString(R.string.search_bar_hint, engineName),
            voiceLabel = localized.getString(R.string.voice_search),
            incognitoLabel = localized.getString(R.string.new_incognito_tab),
            engineIcon = favicon?.let { Bitmap.createScaledBitmap(it, ICON_PX, ICON_PX, true) },
            palette = widgetPalette(context)
        )
        provideContent { SearchWidgetContent(context, state, wide) }
    }
}

class SearchWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SearchWidget(wide = false)
}

class SearchWideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SearchWidget(wide = true)
}

private fun launchIntent(context: Context, action: String): Intent =
    Intent(context, MainActivity::class.java).setAction(action)

@Composable
private fun SearchWidgetContent(context: Context, state: SearchWidgetState, wide: Boolean) {
    val palette = state.palette
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(52.dp)
                .appWidgetBackground()
                .background(palette.field)
                .cornerRadius(26.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(start = 16.dp, end = if (wide) 0.dp else 16.dp)
                    .clickable(actionStartActivity(launchIntent(context, MainActivity.ACTION_SEARCH))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.engineIcon != null) {
                    Image(
                        provider = ImageProvider(state.engineIcon),
                        contentDescription = null,
                        modifier = GlanceModifier.size(24.dp).cornerRadius(6.dp)
                    )
                } else {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_search),
                        contentDescription = null,
                        modifier = GlanceModifier.size(24.dp),
                        colorFilter = ColorFilter.tint(palette.accent)
                    )
                }
                Spacer(GlanceModifier.width(12.dp))
                Text(
                    text = state.hint,
                    maxLines = 1,
                    style = TextStyle(color = palette.secondaryText, fontSize = 15.sp)
                )
            }
            if (wide) {
                ActionButton(R.drawable.ic_widget_mic, state.voiceLabel, palette, launchIntent(context, MainActivity.ACTION_VOICE_SEARCH))
                ActionButton(R.drawable.ic_widget_incognito, state.incognitoLabel, palette, launchIntent(context, MainActivity.ACTION_NEW_INCOGNITO_TAB))
                Spacer(GlanceModifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun ActionButton(icon: Int, label: String, palette: WidgetPalette, intent: Intent) {
    Box(
        modifier = GlanceModifier
            .size(44.dp)
            .clickable(actionStartActivity(intent)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = label,
            modifier = GlanceModifier.size(22.dp),
            colorFilter = ColorFilter.tint(palette.icon)
        )
    }
}
