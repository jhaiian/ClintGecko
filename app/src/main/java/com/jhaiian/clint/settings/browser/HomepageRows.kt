package com.jhaiian.clint.settings.browser

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.ZoomIn
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object HomepageRows {
    val SCOPE = SettingSpec(R.string.homepage_scope_title, Icons.Filled.AccountCircle)
    val SEPARATE_TILES = SettingSpec(R.string.homepage_separate_tiles_title, Icons.Filled.Bookmarks, R.string.homepage_separate_tiles_summary)
    val PROFILE_RESET = SettingSpec(R.string.homepage_profile_reset_title, Icons.Filled.RestartAlt, R.string.homepage_profile_reset_summary)

    val HOMEPAGE = SettingSpec(R.string.homepage_title, Icons.Filled.Home, keywords = listOf(R.string.homepage_clint, R.string.homepage_search_engine))
    val DESIGN = SettingSpec(
        R.string.homepage_design_title, Icons.Filled.Gradient,
        keywords = listOf(
            R.string.homepage_design_plain, R.string.homepage_design_gradient, R.string.homepage_design_solid,
            R.string.homepage_design_custom_gradient, R.string.homepage_design_image
        )
    )
    val BACKGROUND_COLOR = SettingSpec(R.string.homepage_bg_color_title, Icons.Filled.Palette)
    val GRADIENT_START = SettingSpec(R.string.homepage_gradient_start_title, Icons.Filled.ColorLens)
    val GRADIENT_END = SettingSpec(R.string.homepage_gradient_end_title, Icons.Filled.ColorLens)
    val GRADIENT_ANGLE = SettingSpec(R.string.homepage_gradient_angle_title, Icons.AutoMirrored.Filled.RotateRight)
    val IMAGE = SettingSpec(R.string.homepage_image_title, Icons.Filled.Image, R.string.homepage_image_summary)
    val IMAGE_SEPARATE_DARK = SettingSpec(R.string.homepage_image_dark_title, Icons.Filled.DarkMode, R.string.homepage_image_dark_summary)
    val IMAGE_DARK = SettingSpec(R.string.homepage_image_dark_pick_title, Icons.Filled.Image, R.string.homepage_image_summary)
    val FULL_BRIGHTNESS = SettingSpec(R.string.homepage_image_full_brightness_title, Icons.Filled.BrightnessHigh, R.string.homepage_image_full_brightness_summary)
    val IMAGE_DIM = SettingSpec(R.string.homepage_image_dim_title, Icons.Filled.Brightness6)
    val IMAGE_BLUR = SettingSpec(R.string.homepage_image_blur_title, Icons.Filled.BlurOn)
    val PARALLAX = SettingSpec(R.string.homepage_image_parallax_title, Icons.Filled.Layers, R.string.homepage_image_parallax_summary)

    val SHOW_QUICK_ACTIONS = SettingSpec(R.string.homepage_show_quick_actions_title, Icons.Filled.Apps, R.string.homepage_show_quick_actions_summary)
    val SHOW_FAVORITES = SettingSpec(R.string.homepage_show_favorites_title, Icons.Filled.Bookmark, R.string.homepage_show_favorites_summary)
    val SHOW_RECENT = SettingSpec(R.string.homepage_show_recent_title, Icons.Filled.History, R.string.homepage_show_recent_summary)
    val CENTER_CONTENT = SettingSpec(R.string.homepage_center_content_title, Icons.Filled.VerticalAlignCenter, R.string.homepage_center_content_summary)
    val SECTION_ORDER = SettingSpec(R.string.homepage_section_order_title, Icons.Filled.ViewAgenda)
    val QUICK_ACTIONS = SettingSpec(R.string.homepage_quick_actions_choose, Icons.Filled.Apps)
    val WIDGETS = SettingSpec(
        R.string.homepage_block_widgets, Icons.Filled.Widgets,
        keywords = listOf(R.string.homepage_widget_clock, R.string.homepage_widget_continue, R.string.homepage_widget_downloads)
    )
    val RECENT_COUNT = SettingSpec(R.string.homepage_recent_count_title, Icons.Filled.FormatListNumbered)
    val COLUMNS = SettingSpec(R.string.homepage_columns_title, Icons.Filled.GridView)

    val HERO_STYLE = SettingSpec(
        R.string.homepage_hero_style_title, Icons.Filled.Title,
        keywords = listOf(R.string.homepage_hero_full, R.string.homepage_hero_logo, R.string.homepage_hero_text, R.string.homepage_hero_none)
    )
    val LOGO_ACTION = SettingSpec(R.string.homepage_logo_action_title, Icons.Filled.Apps)
    val TITLE_TEXT = SettingSpec(R.string.homepage_title_text_title, Icons.Filled.Edit)
    val GREETING = SettingSpec(R.string.homepage_greeting_title, Icons.Filled.WbSunny, R.string.homepage_greeting_summary)

    val VOICE = SettingSpec(R.string.homepage_voice_title, Icons.Filled.Mic, R.string.homepage_voice_summary)
    val CARD_OPACITY = SettingSpec(R.string.homepage_card_opacity_title, Icons.Filled.Opacity)
    val CARD_CORNER = SettingSpec(R.string.homepage_card_corner_title, Icons.Filled.RoundedCorner)

    val TILE_SHAPE = SettingSpec(
        R.string.homepage_tile_shape_title, Icons.Filled.Category,
        keywords = listOf(R.string.homepage_tile_squircle, R.string.homepage_tile_circle, R.string.homepage_tile_square)
    )
    val TILE_SIZE = SettingSpec(R.string.homepage_tile_size_title, Icons.Filled.ZoomIn)
    val TILE_LABELS = SettingSpec(R.string.homepage_tile_labels_title, Icons.Filled.TextFields, R.string.homepage_tile_labels_summary)
    val FOLDER_STYLE = SettingSpec(
        R.string.homepage_folder_style_title, Icons.Filled.Folder,
        keywords = listOf(R.string.homepage_folder_grid, R.string.homepage_folder_plain)
    )

    val PROFILE = SettingsGroupSpec(R.string.homepage_section_profile, SCOPE, SEPARATE_TILES, PROFILE_RESET)
    val HOMEPAGE_SECTION = SettingsGroupSpec(
        R.string.pref_category_homepage,
        HOMEPAGE, DESIGN, BACKGROUND_COLOR, GRADIENT_START, GRADIENT_END, GRADIENT_ANGLE,
        IMAGE, IMAGE_SEPARATE_DARK, IMAGE_DARK, FULL_BRIGHTNESS, IMAGE_DIM, IMAGE_BLUR, PARALLAX
    )
    val CONTENT = SettingsGroupSpec(
        R.string.homepage_section_content,
        SHOW_QUICK_ACTIONS, SHOW_FAVORITES, SHOW_RECENT, CENTER_CONTENT, SECTION_ORDER, QUICK_ACTIONS, WIDGETS, RECENT_COUNT, COLUMNS
    )
    val HEADER = SettingsGroupSpec(R.string.homepage_section_header, HERO_STYLE, LOGO_ACTION, TITLE_TEXT, GREETING)
    val SHORTCUTS = SettingsGroupSpec(R.string.homepage_section_shortcuts, VOICE, CARD_OPACITY, CARD_CORNER)
    val TILES = SettingsGroupSpec(R.string.homepage_section_tiles, TILE_SHAPE, TILE_SIZE, TILE_LABELS, FOLDER_STYLE)

    val groups = listOf(PROFILE, HOMEPAGE_SECTION, CONTENT, HEADER, SHORTCUTS, TILES)
}
