package com.jhaiian.clint.settings.lookandfeel

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CallToAction
import androidx.compose.material.icons.filled.FilterTiltShift
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Looks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.ui.graphics.vector.ImageVector
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec
import com.jhaiian.clint.ui.glass.GlassLevel
import com.jhaiian.clint.ui.glass.GlassLook
import com.jhaiian.clint.ui.glass.GlassLookStore
import com.jhaiian.clint.ui.glass.GlassSupport
import com.jhaiian.clint.ui.glass.GlassSurface

object LiquidGlassSettings {
    val ENABLED = SettingSpec(
        R.string.glass_enable_title, Icons.Filled.BubbleChart, R.string.glass_enable_summary,
        GlassLevel.entries.map { it.titleRes } + listOf(
            R.string.glass_blur_title, R.string.glass_tint_title, R.string.glass_highlight_title,
            R.string.glass_shadow_title, R.string.glass_refraction_title, R.string.glass_ambient_title
        )
    )

    val levels: Map<GlassLevel, SettingSpec> = GlassLevel.entries.associateWith { level ->
        val icon = when (level) {
            GlassLevel.FROSTED -> Icons.Filled.BlurOn
            GlassLevel.GLOSSY -> Icons.Filled.AutoAwesome
            GlassLevel.LIQUID -> Icons.Filled.Waves
        }
        option(level.titleRes, icon, level.descRes)
    }

    val BLUR = option(R.string.glass_blur_title, Icons.Filled.BlurOn) { GlassSupport.blur }
    val TINT = option(R.string.glass_tint_title, Icons.Filled.FormatColorFill)
    val HIGHLIGHT = option(R.string.glass_highlight_title, Icons.Filled.Flare)
    val SHADOW = option(R.string.glass_shadow_title, Icons.Filled.Tonality)
    val REFRACTION = option(R.string.glass_refraction_title, Icons.Filled.FilterTiltShift) { it.isLiquid }
    val DEPTH = option(R.string.glass_depth_title, Icons.Filled.Layers, R.string.glass_depth_summary) { it.isLiquid }
    val FRINGE = option(R.string.glass_fringe_title, Icons.Filled.Looks, R.string.glass_fringe_summary) { it.isLiquid }

    val surfaces: Map<GlassSurface, SettingSpec> = GlassSurface.entries.filter { it.supported }.associateWith { surface ->
        when (surface) {
            GlassSurface.ADDRESS_BAR -> option(
                R.string.glass_surface_address_bar, Icons.Filled.WebAsset, R.string.glass_surface_address_bar_summary
            )
            GlassSurface.TOP_BARS -> option(
                R.string.glass_surface_top_bars, Icons.Filled.VerticalAlignTop, R.string.glass_surface_top_bars_summary
            )
            GlassSurface.FLOATING_BARS -> option(
                R.string.glass_surface_floating_bars, Icons.Filled.CallToAction, R.string.glass_surface_floating_bars_summary
            )
            GlassSurface.DIALOGS -> option(
                R.string.glass_surface_dialogs, Icons.Filled.ViewAgenda, R.string.glass_surface_dialogs_summary
            )
            GlassSurface.VIDEO_CONTROLS -> option(
                R.string.glass_surface_video_controls, Icons.Filled.SmartDisplay, R.string.glass_surface_video_controls_summary
            )
            GlassSurface.HOMEPAGE -> option(
                R.string.glass_surface_homepage, Icons.Filled.Home, R.string.glass_surface_homepage_summary
            )
            GlassSurface.SEARCH_SCREEN -> option(
                R.string.glass_surface_search_screen, Icons.Filled.Search, R.string.glass_surface_search_screen_summary
            )
            GlassSurface.TAB_SWITCHER -> option(
                R.string.glass_surface_tab_switcher, Icons.Filled.Tab, R.string.glass_surface_tab_switcher_summary
            )
            GlassSurface.LIST_CARDS -> option(
                R.string.glass_surface_list_cards, Icons.AutoMirrored.Filled.ViewList, R.string.glass_surface_list_cards_summary
            )
            GlassSurface.SETTINGS_CARDS -> option(
                R.string.glass_surface_settings_cards, Icons.Filled.Settings, R.string.glass_surface_settings_cards_summary
            )
        }
    }

    val AMBIENT = option(R.string.glass_ambient_title, Icons.Filled.Gradient, R.string.glass_ambient_summary)
    val AMBIENT_STRENGTH = option(R.string.glass_ambient_strength_title, Icons.Filled.BrightnessMedium) { it.ambient }
    val SAVER = option(R.string.glass_saver_title, Icons.Filled.BatterySaver, R.string.glass_saver_summary)

    val MAIN = SettingsGroupSpec(null, ENABLED)
    val LEVEL = SettingsGroupSpec(R.string.glass_section_level, *levels.values.toTypedArray())
    val FINISH = SettingsGroupSpec(R.string.glass_section_finish, BLUR, TINT, HIGHLIGHT, SHADOW, REFRACTION, DEPTH, FRINGE)
    val PLACES = SettingsGroupSpec(R.string.glass_section_surfaces, *surfaces.values.toTypedArray())
    val BACKGROUND = SettingsGroupSpec(R.string.glass_section_background, AMBIENT, AMBIENT_STRENGTH)
    val POWER = SettingsGroupSpec(R.string.glass_section_power, SAVER)

    val groups = listOf(MAIN, LEVEL, FINISH, PLACES, BACKGROUND, POWER)

    private fun option(
        @StringRes title: Int,
        icon: ImageVector,
        @StringRes summary: Int? = null,
        shown: (GlassLook) -> Boolean = { true }
    ) = SettingSpec(title, icon, summary) { context ->
        GlassLookStore.look(context).value.let { it.enabled && shown(it) }
    }
}
