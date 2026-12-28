package com.jhaiian.clint.settings.devtools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object DevToolsSettings {
    val ENABLE = SettingSpec(R.string.devtools_enable_title, Icons.Filled.Terminal, R.string.devtools_enable_summary)
    val PRESERVE_LOG = SettingSpec(R.string.devtools_preserve_log, Icons.Filled.History, R.string.devtools_preserve_log_summary)
    val REMOTE_DEBUGGING = SettingSpec(R.string.devtools_remote_title, Icons.Filled.Usb, R.string.devtools_remote_summary)

    val TOOLS = SettingsGroupSpec(R.string.devtools_section_tools, ENABLE, PRESERVE_LOG)
    val CONNECTION = SettingsGroupSpec(R.string.devtools_section_connection, REMOTE_DEBUGGING)

    val groups = listOf(TOOLS, CONNECTION)
}
