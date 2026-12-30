package com.jhaiian.clint.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.ui.graphics.vector.ImageVector
import com.jhaiian.clint.BuildConfig
import com.jhaiian.clint.R

enum class SettingsListGroup(@StringRes val label: Int?) {
    GENERAL(R.string.settings_group_general),
    PRIVACY(R.string.settings_group_privacy),
    DATA(R.string.settings_group_data),
    ADVANCED(R.string.settings_group_advanced),
    FOOTER(null)
}

enum class SettingsDestination(
    @StringRes val title: Int,
    @StringRes val summary: Int?,
    val icon: ImageVector,
    val group: SettingsListGroup? = null,
    val parent: SettingsDestination? = null,
    val summaryShowsVersion: Boolean = false
) {
    BROWSER(R.string.browser_settings, R.string.browser_settings_summary, Icons.Filled.Explore, SettingsListGroup.GENERAL),
    LOOK_AND_FEEL(R.string.look_and_feel, R.string.look_and_feel_summary, Icons.Filled.Palette, SettingsListGroup.GENERAL),
    ACCESSIBILITY(R.string.accessibility_title, R.string.accessibility_summary, Icons.Filled.Accessibility, SettingsListGroup.GENERAL),
    PRIVACY(R.string.privacy_settings, R.string.privacy_settings_summary, Icons.Filled.Lock, SettingsListGroup.PRIVACY),
    SITE_SETTINGS(R.string.site_settings, R.string.site_settings_summary, Icons.Filled.WebAsset, SettingsListGroup.PRIVACY),
    PARENTAL_CONTROLS(R.string.parental_controls_title, R.string.parental_controls_summary, Icons.Filled.SupervisorAccount, SettingsListGroup.PRIVACY),
    DOWNLOADS(R.string.download_settings_title, R.string.download_settings_summary, Icons.Filled.Download, SettingsListGroup.DATA),
    DATA_SAVER(R.string.data_saver_title, R.string.data_saver_settings_summary, Icons.Filled.DataSaverOn, SettingsListGroup.DATA),
    BACKUP_RESTORE(R.string.backup_restore_title, R.string.backup_restore_summary, Icons.Filled.SettingsBackupRestore, SettingsListGroup.DATA),
    UPDATES(
        if (BuildConfig.IS_FOSS) R.string.view_changelog_title else R.string.pref_updates_title,
        if (BuildConfig.IS_FOSS) R.string.view_changelog_summary else R.string.pref_updates_summary,
        if (BuildConfig.IS_FOSS) Icons.Filled.History else Icons.Filled.Update,
        SettingsListGroup.ADVANCED
    ),
    PERFORMANCE(R.string.perf_boost_title, R.string.perf_boost_settings_summary, Icons.Filled.Bolt, SettingsListGroup.ADVANCED),
    MISC(R.string.pref_misc_title, R.string.pref_misc_summary, Icons.Filled.Tune, SettingsListGroup.ADVANCED),
    DEVELOPER_TOOLS(R.string.devtools_title, R.string.devtools_summary, Icons.Filled.Terminal, SettingsListGroup.ADVANCED),
    DEBUG(R.string.debug_title, R.string.debug_summary, Icons.Filled.BugReport, SettingsListGroup.ADVANCED),
    SUPPORT_CLINT(R.string.support_clint_title, R.string.support_clint_summary, Icons.Filled.VolunteerActivism),
    ABOUT(R.string.about, R.string.about_summary, Icons.Filled.Info, SettingsListGroup.FOOTER, summaryShowsVersion = true),
    TRANSLATIONS(R.string.translation_settings_title, null, Icons.Filled.Translate, parent = BROWSER),
    FIND_IN_PAGE(R.string.find_settings_title, null, Icons.Filled.FindInPage, parent = BROWSER),
    HOMEPAGE(R.string.homepage_title, null, Icons.Filled.Home, parent = BROWSER),
    SUGGESTIONS(R.string.pref_category_suggestions, null, Icons.Filled.ViewAgenda, parent = BROWSER),
    VIDEO_PLAYER(R.string.video_player_title, null, Icons.Filled.SmartDisplay, parent = BROWSER),
    DOWNLOAD_APPEARANCE(R.string.download_appearance_title, null, Icons.Filled.Palette, parent = DOWNLOADS),
    TORRENTS(R.string.torrent_settings_title, null, Icons.Filled.Hub, parent = DOWNLOADS),
    LIQUID_GLASS(R.string.glass_title, null, Icons.Filled.BubbleChart, parent = LOOK_AND_FEEL);

    val root: SettingsDestination get() = parent?.root ?: this
}
