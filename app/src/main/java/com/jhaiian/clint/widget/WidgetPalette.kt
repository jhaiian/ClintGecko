package com.jhaiian.clint.widget

import android.content.Context
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import androidx.preference.PreferenceManager
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.ui.theme.ThemeMode
import com.jhaiian.clint.ui.theme.resolveClintColors
import com.jhaiian.clint.util.get

internal class WidgetPalette(
    val background: ColorProvider,
    val text: ColorProvider,
    val secondaryText: ColorProvider,
    val field: ColorProvider,
    val icon: ColorProvider,
    val accent: ColorProvider
)

internal fun widgetPalette(context: Context): WidgetPalette {
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    val theme = prefs[AppearancePrefs.THEME]
    val accent = prefs[AppearancePrefs.ACCENT]
    val intensity = prefs[AppearancePrefs.INTENSITY]
    val light = resolveClintColors(context, true, accent, intensity)
    val dark = resolveClintColors(context, false, accent, intensity)
    val day = if (theme == ThemeMode.DARK) dark else light
    val night = if (theme == ThemeMode.LIGHT) light else dark
    return WidgetPalette(
        background = ColorProvider(day.background, night.background),
        text = ColorProvider(day.onSurface, night.onSurface),
        secondaryText = ColorProvider(day.secondaryText, night.secondaryText),
        field = ColorProvider(day.addressBarColor, night.addressBarColor),
        icon = ColorProvider(day.iconTint, night.iconTint),
        accent = ColorProvider(day.primary, night.primary)
    )
}
