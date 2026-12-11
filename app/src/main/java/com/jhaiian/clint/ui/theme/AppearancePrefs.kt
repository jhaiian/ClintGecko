package com.jhaiian.clint.ui.theme

import com.jhaiian.clint.util.EnumPref
import com.jhaiian.clint.util.StringPref

object AppearancePrefs {
    val THEME = StringPref("app_theme", ThemeMode.SYSTEM)
    val ACCENT = StringPref("accent_color", "material_you")
    val INTENSITY = EnumPref("surface_intensity", SurfaceIntensity.SOFT_TINT, SurfaceIntensity.entries, SurfaceIntensity::key)
}
