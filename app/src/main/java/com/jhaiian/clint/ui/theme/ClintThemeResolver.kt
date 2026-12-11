package com.jhaiian.clint.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal data class ClintResolvedTheme(
    val primary: Color,
    val onPrimary: Color,
    val surface: Color,
    val onSurface: Color,
    val background: Color,
    val statusBar: Color,
    val navigationBar: Color,
    val addressBar: Color,
    val popupBackground: Color,
    val popupText: Color,
    val popupStroke: Color,
    val popupCheck: Color,
    val secondaryText: Color,
    val divider: Color,
    val surfaceVariant: Color,
    val buttonBackground: Color,
    val buttonTextColor: Color,
    val buttonIconTint: Color,
    val iconTint: Color,
    val cardBackground: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val isLight: Boolean
)

private val M3_DARK = darkColorScheme()
private val M3_LIGHT = lightColorScheme()

internal fun dynamicScheme(context: Context, isLight: Boolean): ColorScheme {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
    } else {
        if (isLight) M3_LIGHT else M3_DARK
    }
}

private fun materialYouBase(context: Context, isLight: Boolean): ClintResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return ClintResolvedTheme(
        primary = s.primary,
        onPrimary = s.onPrimary,
        surface = s.surface,
        onSurface = s.onSurface,
        background = s.background,
        statusBar = s.surface,
        navigationBar = s.surface,
        addressBar = s.surfaceVariant,
        popupBackground = s.surfaceContainerHigh,
        popupText = s.onSurface,
        popupStroke = if (isLight) Color(0x1A000000) else Color(0x33FFFFFF),
        popupCheck = s.primary,
        secondaryText = s.onSurfaceVariant,
        divider = s.outlineVariant,
        surfaceVariant = s.surfaceVariant,
        buttonBackground = s.primary,
        buttonTextColor = s.onPrimary,
        buttonIconTint = s.onPrimary,
        iconTint = s.primary,
        cardBackground = s.surfaceContainerHigh,
        error = s.error,
        errorContainer = s.errorContainer,
        onErrorContainer = s.onErrorContainer,
        isLight = isLight
    )
}

private val ON_DARK = Color(0xFFFFFFFF)
private val ON_DARK_MEDIUM = Color(0x99FFFFFF)
private val ON_LIGHT = Color(0xDE000000)
private val ON_LIGHT_MEDIUM = Color(0x99000000)

private fun accentTheme(tones: AccentTones, darkButton: Color, isLight: Boolean): ClintResolvedTheme {
    val surfaces = tones.base
    val onSurface = if (isLight) ON_LIGHT else ON_DARK
    val scheme = if (isLight) M3_LIGHT else M3_DARK
    return ClintResolvedTheme(
        primary = tones.primary,
        onPrimary = if (isLight) ON_DARK else surfaces.background,
        surface = surfaces.surface,
        onSurface = onSurface,
        background = surfaces.background,
        statusBar = surfaces.surface,
        navigationBar = surfaces.surface,
        addressBar = surfaces.addressBar,
        popupBackground = surfaces.surface,
        popupText = onSurface,
        popupStroke = tones.popupStroke,
        popupCheck = tones.primary,
        secondaryText = if (isLight) ON_LIGHT_MEDIUM else ON_DARK_MEDIUM,
        divider = if (isLight) Color(0x1A000000) else Color(0x22FFFFFF),
        surfaceVariant = if (isLight) Color(0x0A000000) else Color(0x1AFFFFFF),
        buttonBackground = if (isLight) tones.primary else darkButton,
        buttonTextColor = ON_DARK,
        buttonIconTint = ON_DARK,
        iconTint = tones.primary,
        cardBackground = surfaces.surface,
        error = scheme.error,
        errorContainer = scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        isLight = isLight
    )
}

private fun ClintResolvedTheme.withSurfaces(surfaces: Surfaces): ClintResolvedTheme = copy(
    surface = surfaces.surface,
    background = surfaces.background,
    statusBar = surfaces.surface,
    navigationBar = surfaces.surface,
    addressBar = surfaces.addressBar,
    popupBackground = surfaces.surface,
    cardBackground = surfaces.surface
)

private fun ClintResolvedTheme.withPureSurfaces(addressBar: Color?, card: Color?): ClintResolvedTheme {
    val pure = if (isLight) Color.White else Color.Black
    return copy(
        surface = pure,
        background = pure,
        statusBar = pure,
        navigationBar = pure,
        addressBar = addressBar ?: pure,
        popupBackground = pure,
        cardBackground = card ?: pure
    )
}

private fun ClintResolvedTheme.withStrongMaterialYou(context: Context): ClintResolvedTheme {
    val s = dynamicScheme(context, isLight)
    val pct = 0.16f
    return copy(
        surface = lerp(s.surfaceContainer, s.primary, pct),
        background = lerp(background, s.primary, pct),
        statusBar = lerp(s.surfaceContainer, s.primary, pct),
        navigationBar = lerp(s.surfaceContainer, s.primary, pct),
        addressBar = lerp(s.surfaceContainerHighest, s.primary, pct + 0.04f),
        popupBackground = lerp(popupBackground, s.primary, pct),
        cardBackground = lerp(cardBackground, s.primary, pct)
    )
}

private fun ClintResolvedTheme.withSoftMaterialYou(context: Context): ClintResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return copy(
        surface = s.surfaceContainer,
        statusBar = s.surfaceContainer,
        navigationBar = s.surfaceContainer,
        addressBar = s.surfaceContainerHighest
    )
}

private fun ClintResolvedTheme.withPureMaterialYou(context: Context): ClintResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return withPureSurfaces(s.surfaceContainerHigh, s.surfaceContainer).copy(popupBackground = s.surfaceContainerHigh)
}

internal fun resolveClintTheme(context: Context, theme: String, accent: String, intensity: SurfaceIntensity): ClintResolvedTheme {
    val isLight = ThemeMode.isLight(theme)
    val neutral = ACCENT_PALETTES.getValue(DEFAULT_ACCENT).tones(isLight)
    if (accent == MATERIAL_YOU_ACCENT) {
        val base = materialYouBase(context, isLight)
        return when (intensity) {
            SurfaceIntensity.NO_TINT -> base.withSurfaces(neutral.base)
            SurfaceIntensity.AMOLED_NO_TINT -> base.withPureSurfaces(null, null)
            SurfaceIntensity.STRONG_TINT -> base.withStrongMaterialYou(context)
            SurfaceIntensity.SOFT_TINT -> base.withSoftMaterialYou(context)
            SurfaceIntensity.PURE_MODE -> base.withPureMaterialYou(context)
        }
    }
    val palette = ACCENT_PALETTES[accent]
    val tones = palette?.tones(isLight) ?: neutral
    val base = accentTheme(tones, (palette ?: ACCENT_PALETTES.getValue(DEFAULT_ACCENT)).darkButton, isLight)
    return when {
        intensity == SurfaceIntensity.NO_TINT -> base.withSurfaces(neutral.base)
        intensity == SurfaceIntensity.AMOLED_NO_TINT -> base.withPureSurfaces(null, null)
        palette == null -> base
        intensity == SurfaceIntensity.SOFT_TINT -> base.withSurfaces(tones.soft)
        intensity == SurfaceIntensity.PURE_MODE -> base.withPureSurfaces(tones.pureAddressBar, tones.pureCard)
        else -> tones.strong?.let { base.withSurfaces(it) } ?: base
    }
}
