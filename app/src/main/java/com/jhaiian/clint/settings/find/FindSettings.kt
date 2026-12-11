package com.jhaiian.clint.settings.find

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignTop
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object FindSettings {
    val BAR_TOP = SettingSpec(R.string.find_bar_top_title, Icons.Filled.VerticalAlignTop, R.string.find_bar_top_summary)
    val DIM_PAGE = SettingSpec(R.string.find_dim_page_title, Icons.Filled.Contrast, R.string.find_dim_page_summary)
    val SCROLL_MARKERS = SettingSpec(R.string.find_scroll_markers_title, Icons.Filled.LinearScale, R.string.find_scroll_markers_summary)
    val REMEMBER_OPTIONS = SettingSpec(R.string.find_remember_options_title, Icons.Filled.Restore, R.string.find_remember_options_summary)
    val ADDRESS_BAR = SettingSpec(R.string.find_address_bar_title, Icons.Filled.Search, R.string.find_address_bar_summary)
    val SAVE_RECENT = SettingSpec(R.string.find_save_recent_title, Icons.Filled.History, R.string.find_save_recent_summary)
    val CLEAR_RECENT = SettingSpec(R.string.find_clear_recent_title, Icons.Filled.DeleteSweep, R.string.find_clear_recent_summary)

    val BAR = SettingsGroupSpec(R.string.find_section_bar, BAR_TOP, DIM_PAGE, SCROLL_MARKERS)
    val SEARCH = SettingsGroupSpec(R.string.find_section_search, REMEMBER_OPTIONS, ADDRESS_BAR)
    val HISTORY = SettingsGroupSpec(R.string.find_section_history, SAVE_RECENT, CLEAR_RECENT)

    val groups = listOf(BAR, SEARCH, HISTORY)
}
