package com.jhaiian.clint.settings.misc

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object MiscSettings {
    val DEFAULT_BROWSER = SettingSpec(R.string.default_browser_title, Icons.Filled.Language)
    val RERUN_SETUP = SettingSpec(R.string.pref_rerun_setup_title, Icons.Filled.Refresh, R.string.pref_rerun_setup_summary)

    val APP = SettingsGroupSpec(R.string.misc_section_app, DEFAULT_BROWSER)
    val SETUP = SettingsGroupSpec(R.string.misc_section_setup, RERUN_SETUP)

    val groups = listOf(APP, SETUP)
}
