package com.jhaiian.clint.settings.browser

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.ViewAgenda
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object SuggestionRows {
    val STYLE = SettingSpec(
        R.string.suggestions_style_title, Icons.Filled.ViewAgenda,
        keywords = listOf(R.string.suggestions_style_compact, R.string.suggestions_style_cards)
    )
    val ORDER = SettingSpec(
        R.string.suggestions_order_title, Icons.AutoMirrored.Filled.Sort,
        keywords = listOf(R.string.suggestions_order_bookmarks, R.string.suggestions_order_history, R.string.suggestions_order_web, R.string.suggestions_order_mixed)
    )
    val TEXT_SIZE = SettingSpec(
        R.string.suggestions_text_size_title, Icons.Filled.FormatSize,
        keywords = listOf(R.string.suggestions_text_size_small, R.string.suggestions_text_size_default, R.string.suggestions_text_size_large)
    )
    val URL_MODE = SettingSpec(
        R.string.suggestions_url_mode_title, Icons.Filled.Link,
        keywords = listOf(R.string.suggestions_url_domain, R.string.suggestions_url_full, R.string.suggestions_url_off)
    )
    val SHOW_HEADERS = SettingSpec(R.string.suggestions_show_headers_title, Icons.Filled.Title, R.string.suggestions_show_headers_summary)
    val SHOW_FILL = SettingSpec(R.string.suggestions_show_fill_title, Icons.AutoMirrored.Filled.CallMade, R.string.suggestions_show_fill_summary)
    val SHOW_BOOKMARKS = SettingSpec(R.string.suggestions_show_bookmarks_title, Icons.Filled.Bookmark, R.string.suggestions_show_bookmarks_summary)
    val BOOKMARK_LIMIT = SettingSpec(R.string.suggestions_bookmark_limit_title, Icons.Filled.FormatListNumbered)
    val SHOW_HISTORY = SettingSpec(R.string.suggestions_show_history_title, Icons.Filled.History, R.string.suggestions_show_history_summary)
    val HISTORY_LIMIT = SettingSpec(R.string.suggestions_history_limit_title, Icons.Filled.FormatListNumbered)
    val SHOW_TABS = SettingSpec(R.string.suggestions_show_tabs_title, Icons.Filled.Tab, R.string.suggestions_show_tabs_summary)
    val SHOW_FAVORITES = SettingSpec(R.string.suggestions_show_favorites_title, Icons.Filled.Star, R.string.suggestions_show_favorites_summary)
    val SHOW_PASTE = SettingSpec(R.string.suggestions_show_paste_title, Icons.Filled.ContentPaste, R.string.suggestions_show_paste_summary)
    val SHOW_FIND = SettingSpec(R.string.suggestions_show_find_title, Icons.Filled.FindInPage, R.string.suggestions_show_find_summary)
    val SHOW_ENGINES = SettingSpec(R.string.suggestions_show_engines_title, Icons.Filled.TravelExplore, R.string.suggestions_show_engines_summary)

    val DISPLAY = SettingsGroupSpec(R.string.pref_category_suggestions, STYLE, ORDER, TEXT_SIZE, URL_MODE, SHOW_HEADERS, SHOW_FILL)
    val SOURCES = SettingsGroupSpec(
        null,
        SHOW_BOOKMARKS, BOOKMARK_LIMIT, SHOW_HISTORY, HISTORY_LIMIT, SHOW_TABS, SHOW_FAVORITES, SHOW_PASTE, SHOW_FIND, SHOW_ENGINES
    )

    val groups = listOf(DISPLAY, SOURCES)
}
