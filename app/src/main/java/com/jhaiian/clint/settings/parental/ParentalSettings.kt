package com.jhaiian.clint.settings.parental

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import com.jhaiian.clint.R
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

internal class ProtectedArea(val key: String, val spec: SettingSpec)

internal object ParentalSettings {
    val PASSWORD = SettingSpec(R.string.parental_password_title, Icons.Filled.Lock, R.string.parental_password_summary_off)

    val AREAS = listOf(
        ProtectedArea(ParentalControls.AREA_BLOCKER, SettingSpec(R.string.website_blocker_title, Icons.Filled.Shield, R.string.parental_controls_protects_blocker)),
        ProtectedArea(ParentalControls.AREA_EXTENSIONS, SettingSpec(R.string.ext_title, Icons.Filled.Extension, R.string.parental_controls_protects_extensions)),
        ProtectedArea(ParentalControls.AREA_HISTORY, SettingSpec(R.string.history_title, Icons.Filled.History, R.string.parental_controls_protects_history)),
        ProtectedArea(ParentalControls.AREA_INCOGNITO, SettingSpec(R.string.incognito, Icons.Filled.VisibilityOff, R.string.parental_controls_protects_incognito)),
        ProtectedArea(ParentalControls.AREA_RESTORE, SettingSpec(R.string.backup_restore_title, Icons.Filled.SettingsBackupRestore, R.string.parental_controls_protects_restore))
    )

    val PASSWORD_SECTION = SettingsGroupSpec(R.string.parental_controls_section_password, PASSWORD)
    val PROTECTS = SettingsGroupSpec(R.string.parental_controls_section_protects, *AREAS.map { it.spec }.toTypedArray())

    val groups = listOf(PASSWORD_SECTION, PROTECTS)
}
