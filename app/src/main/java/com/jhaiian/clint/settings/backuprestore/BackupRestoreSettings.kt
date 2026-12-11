package com.jhaiian.clint.settings.backuprestore

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object BackupRestoreSettings {
    val BACKUP = SettingSpec(R.string.backup_row_title, Icons.Filled.Backup, R.string.backup_row_summary)
    val RESTORE = SettingSpec(R.string.restore_row_title, Icons.Filled.Restore, R.string.restore_row_summary)

    val ACTIONS = SettingsGroupSpec(null, BACKUP, RESTORE)

    val groups = listOf(ACTIONS)
}
