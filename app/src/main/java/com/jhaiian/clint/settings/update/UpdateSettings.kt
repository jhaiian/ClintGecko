package com.jhaiian.clint.settings.update

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object UpdateSettings {
    val CHECK_ON_LAUNCH = SettingSpec(R.string.check_update_on_launch_title, Icons.Filled.Refresh, R.string.check_update_on_launch_summary)
    val SKIP_ON_METERED = SettingSpec(R.string.skip_update_on_metered_title, Icons.Filled.Wifi, R.string.skip_update_on_metered_summary)
    val CHECK_FOR_UPDATES = SettingSpec(R.string.check_for_updates_title, Icons.Filled.Update, R.string.check_for_updates_summary)
    val VIEW_CHANGELOG = SettingSpec(R.string.view_changelog_title, Icons.Filled.History, R.string.view_changelog_summary)
    val BETA_CHANNEL = SettingSpec(R.string.beta_channel_title, Icons.Filled.Warning, R.string.beta_channel_summary)

    val UPDATES = SettingsGroupSpec(
        R.string.update_section_updates,
        CHECK_ON_LAUNCH, SKIP_ON_METERED, CHECK_FOR_UPDATES, VIEW_CHANGELOG
    )
    val CHANNEL = SettingsGroupSpec(R.string.update_section_channel, BETA_CHANNEL)

    val groups = listOf(UPDATES, CHANNEL)
}
