package com.jhaiian.clint.settings.lookandfeel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material.icons.filled.Workspaces
import com.jhaiian.clint.R
import com.jhaiian.clint.appicon.AppIcon
import com.jhaiian.clint.extensions.ExtensionPopupStyle
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec
import com.jhaiian.clint.ui.theme.ACCENT_OPTIONS

object LookAndFeelSettings {
    private val TAB_BAR_POSITIONS = listOf(R.string.tab_bar_position_follow, R.string.address_bar_position_top, R.string.address_bar_position_bottom)

    val APP_LANGUAGE = SettingSpec(R.string.pref_language_title, Icons.Filled.Translate, keywords = listOf(R.string.language_system))
    val THEME = SettingSpec(
        R.string.pref_app_theme_title, Icons.Filled.Palette, R.string.pref_app_theme_summary,
        listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)
    )
    val ACCENT = SettingSpec(R.string.pref_accent_color_title, Icons.Filled.Brush, keywords = ACCENT_OPTIONS.map { it.titleRes })
    val CUSTOM_THEMES = SettingSpec(R.string.custom_themes_title, Icons.Filled.ColorLens, R.string.custom_themes_row_summary)
    val SURFACE_INTENSITY = SettingSpec(
        R.string.pref_surface_intensity_title, Icons.Filled.Contrast,
        keywords = listOf(
            R.string.surface_intensity_pure, R.string.surface_intensity_soft, R.string.surface_intensity_strong,
            R.string.surface_intensity_no_tint, R.string.surface_intensity_amoled_no_tint
        )
    )
    val LIQUID_GLASS = SettingSpec(R.string.glass_title, Icons.Filled.BubbleChart)
    val APP_ICON = SettingSpec(
        R.string.pref_app_icon_title, Icons.Filled.Apps, R.string.pref_app_icon_summary,
        AppIcon.entries.map { it.titleRes }
    )
    val ADDRESS_BAR_POSITION = SettingSpec(
        R.string.pref_address_bar_position_title, Icons.Filled.WebAsset,
        keywords = listOf(R.string.address_bar_position_top, R.string.address_bar_position_bottom, R.string.address_bar_position_split)
    )
    val SCROLL_HIDE_MODE = SettingSpec(
        R.string.pref_nested_scroll_title, Icons.Filled.SwapVert,
        keywords = listOf(R.string.nested_scroll_off, R.string.nested_scroll_search_bar, R.string.nested_scroll_nav_bar, R.string.nested_scroll_both)
    )
    val SHOW_HOME_BUTTON = SettingSpec(R.string.pref_show_home_button_title, Icons.Filled.Home, R.string.pref_show_home_button_summary)
    val HOME_BUTTON_RIGHT = SettingSpec(R.string.pref_home_button_right_title, Icons.Filled.PanTool, R.string.pref_home_button_right_summary)
    val STRIP_URL_SCHEME = SettingSpec(R.string.pref_strip_url_scheme_title, Icons.Filled.Link, R.string.pref_strip_url_scheme_summary)
    val TOOLBAR_CUSTOMIZATION = SettingSpec(
        R.string.toolbar_customization_title, Icons.Filled.Reorder, R.string.toolbar_customization_settings_summary,
        listOf(
            R.string.toolbar_customization_top_section, R.string.toolbar_customization_bottom_section,
            R.string.toolbar_customization_tab_counter, R.string.profiles_toolbar_button, R.string.toolbar_customization_add_action,
            R.string.toolbar_customization_compact, R.string.toolbar_customization_labels, R.string.toolbar_customization_bottom_position,
            R.string.homepage_search_shape_title, R.string.homepage_shape_pill, R.string.homepage_shape_rounded, R.string.homepage_shape_square,
            R.string.toolbar_customization_progress_title, R.string.toolbar_customization_progress_classic, R.string.toolbar_customization_progress_squiggle
        )
    )
    val TAB_STRIP = SettingSpec(R.string.pref_tab_strip_title, Icons.Filled.Tab, R.string.pref_tab_strip_summary)
    val TAB_STRIP_POSITION = SettingSpec(R.string.pref_tab_strip_position_title, Icons.Filled.VerticalAlignTop, keywords = TAB_BAR_POSITIONS)
    val TAB_GROUPS = SettingSpec(R.string.pref_tab_groups_title, Icons.Filled.Workspaces, R.string.pref_tab_groups_summary)
    val TAB_GROUP_BAR_POSITION = SettingSpec(R.string.pref_tab_group_bar_position_title, Icons.Filled.Layers, keywords = TAB_BAR_POSITIONS)
    val MENU_STYLE = SettingSpec(
        R.string.pref_menu_style_title, Icons.Filled.MoreVert,
        keywords = listOf(R.string.menu_style_bottom_sheet, R.string.menu_style_popup)
    )
    val EXTENSION_POPUP_STYLE = SettingSpec(
        R.string.pref_ext_popup_style_title, Icons.Filled.Extension,
        keywords = ExtensionPopupStyle.entries.map { it.titleRes }
    )
    val MENU_REMEMBER_SCROLL = SettingSpec(R.string.pref_menu_remember_scroll_title, Icons.Filled.SwapVert, R.string.pref_menu_remember_scroll_summary)
    val MENU_CUSTOMIZATION = SettingSpec(
        R.string.menu_customization_title, Icons.Filled.Reorder, R.string.menu_customization_settings_summary,
        listOf(
            R.string.menu_customization_grid_columns, R.string.menu_customization_density,
            R.string.menu_customization_show_header, R.string.menu_customization_grid_labels, R.string.menu_customization_show_nav_bar,
            R.string.menu_customization_nav_bar, R.string.menu_section_grid, R.string.menu_section_toggles,
            R.string.menu_section_hidden
        )
    )
    val HOLD_MENU = SettingSpec(
        R.string.hold_menu_title, Icons.Filled.TouchApp, R.string.hold_menu_settings_summary,
        listOf(
            R.string.hold_menu_position_center, R.string.hold_menu_position_bottom,
            R.string.hold_menu_links, R.string.hold_menu_images
        )
    )
    val HIDE_STATUS_BAR = SettingSpec(R.string.hide_status_bar, Icons.Filled.Fullscreen, R.string.hide_status_bar_summary)
    val HIDE_SYSTEM_NAVIGATION = SettingSpec(R.string.hide_system_navigation, Icons.Filled.Fullscreen, R.string.hide_system_navigation_summary)
    val EXIT_CONFIRMATION = SettingSpec(
        R.string.exit_confirmation_title, Icons.Filled.Close,
        keywords = listOf(R.string.exit_confirmation_off, R.string.exit_confirmation_toast, R.string.exit_confirmation_dialog)
    )
    val BACK_CLOSE_TAB = SettingSpec(
        R.string.back_close_tab_title, Icons.Filled.Tab,
        keywords = listOf(R.string.back_close_tab_opener, R.string.back_close_tab_any, R.string.back_close_tab_never)
    )
    val BACK_RETURN_HOME = SettingSpec(R.string.back_return_home_title, Icons.Filled.Home, R.string.back_return_home_summary)
    val POPUP_ALERT_STYLE = SettingSpec(
        R.string.pref_popup_alert_style_title, Icons.Filled.Layers,
        keywords = listOf(R.string.popup_alert_style_dialog, R.string.popup_alert_style_snackbar)
    )
    val POPUP_EXTENSIONS_FIRST = SettingSpec(R.string.pref_popup_extensions_first_title, Icons.Filled.Extension, R.string.pref_popup_extensions_first_summary)

    val LANGUAGE = SettingsGroupSpec(R.string.pref_category_language, APP_LANGUAGE)
    val APPEARANCE = SettingsGroupSpec(R.string.pref_category_appearance, THEME, ACCENT, CUSTOM_THEMES, SURFACE_INTENSITY, LIQUID_GLASS, APP_ICON)
    val ADDRESS_BAR = SettingsGroupSpec(
        R.string.pref_category_address_bar,
        ADDRESS_BAR_POSITION, SCROLL_HIDE_MODE, SHOW_HOME_BUTTON, HOME_BUTTON_RIGHT, STRIP_URL_SCHEME, TOOLBAR_CUSTOMIZATION
    )
    val TABS = SettingsGroupSpec(R.string.pref_category_tabs, TAB_STRIP, TAB_STRIP_POSITION, TAB_GROUPS, TAB_GROUP_BAR_POSITION)
    val MENU = SettingsGroupSpec(R.string.menu, MENU_STYLE, EXTENSION_POPUP_STYLE, MENU_REMEMBER_SCROLL, MENU_CUSTOMIZATION, HOLD_MENU)
    val FULLSCREEN = SettingsGroupSpec(R.string.pref_category_fullscreen, HIDE_STATUS_BAR, HIDE_SYSTEM_NAVIGATION)
    val NAVIGATION = SettingsGroupSpec(
        R.string.pref_category_navigation,
        EXIT_CONFIRMATION, BACK_CLOSE_TAB, BACK_RETURN_HOME, POPUP_ALERT_STYLE, POPUP_EXTENSIONS_FIRST
    )

    val groups = listOf(LANGUAGE, APPEARANCE, ADDRESS_BAR, TABS, MENU, FULLSCREEN, NAVIGATION)
}
