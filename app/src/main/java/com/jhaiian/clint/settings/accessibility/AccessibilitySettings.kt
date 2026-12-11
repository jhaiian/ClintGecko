package com.jhaiian.clint.settings.accessibility

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object AccessibilitySettings {
    val AUTO_FONT_SIZE = SettingSpec(R.string.accessibility_auto_font_size_title, Icons.Filled.TextFields, R.string.accessibility_auto_font_size_summary)
    val FONT_SIZE = SettingSpec(R.string.accessibility_font_size_title, Icons.Filled.FormatSize, R.string.accessibility_font_size_summary)
    val FORCE_ZOOM = SettingSpec(R.string.accessibility_force_zoom_title, Icons.Filled.ZoomIn, R.string.accessibility_force_zoom_summary)
    val COLOR_FILTER = SettingSpec(
        R.string.accessibility_color_filter_title, Icons.Filled.FilterBAndW, R.string.accessibility_color_filter_summary,
        AccessibilityPrefs.COLOR_FILTERS.map(::colorFilterLabelRes)
    )

    val KEEP_IMAGE_COLORS = SettingSpec(
        R.string.accessibility_keep_image_colors_title, Icons.Filled.Image, R.string.accessibility_keep_image_colors_summary
    )

    val TEXT = SettingsGroupSpec(R.string.accessibility_section_text, AUTO_FONT_SIZE, FONT_SIZE)
    val ZOOM = SettingsGroupSpec(R.string.accessibility_section_zoom, FORCE_ZOOM)
    val COLORS = SettingsGroupSpec(R.string.accessibility_section_colors, COLOR_FILTER, KEEP_IMAGE_COLORS)

    val groups = listOf(TEXT, ZOOM, COLORS)
}
