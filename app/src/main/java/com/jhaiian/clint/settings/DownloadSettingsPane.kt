package com.jhaiian.clint.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.downloads.DownloadSettingsScreen
import com.jhaiian.clint.settings.downloads.DownloadSettingsUiState
import com.jhaiian.clint.ui.ClintTimePickerDialog
import com.jhaiian.clint.util.ignoreErrors

@Composable
fun DownloadSettingsPane(activity: SettingsActivity, onCustomizeClick: () -> Unit, onTorrentsClick: () -> Unit) {
    val uiState = remember { DownloadSettingsUiState(activity) }

    val folderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            ignoreErrors {
                activity.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            uiState.addSavedLocation(uri)
        }
    }

    fun openFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        folderPickerLauncher.launch(intent)
    }

    fun openAppSettings(action: String) {
        activity.startActivity(Intent(action).apply { data = Uri.parse("package:${activity.packageName}") })
    }

    OnResume { uiState.refreshSystemAccess() }

    var timePickerTarget by remember { mutableStateOf<Boolean?>(null) }

    timePickerTarget?.let { isStart ->
        val initialMinutes = if (isStart) uiState.scheduleStartMinutes else uiState.scheduleEndMinutes
        ClintTimePickerDialog(
            title = stringResource(R.string.download_schedule_picker_title),
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            onDismiss = { timePickerTarget = null }
        ) { hour, minute ->
            val minutes = hour * 60 + minute
            if (isStart) uiState.scheduleStartMinutes = minutes else uiState.scheduleEndMinutes = minutes
        }
    }

    DownloadSettingsScreen(
        state = uiState,
        onPickFolder = { openFolderPicker() },
        onScheduleTimeClick = { isStart -> timePickerTarget = isStart },
        onIgnoreBatteryOptClick = { openAppSettings(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) },
        onGrantAllFilesAccessClick = { openAppSettings(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) },
        onCustomizeClick = onCustomizeClick,
        onTorrentsClick = onTorrentsClick
    )
}
