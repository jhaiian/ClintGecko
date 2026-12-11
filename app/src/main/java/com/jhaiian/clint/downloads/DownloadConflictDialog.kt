package com.jhaiian.clint.downloads
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Save

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.sheets.ActionSheetRow
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogCancelFooter
import androidx.compose.material.icons.Icons
import com.jhaiian.clint.util.get

data class DownloadConflictDialogRequest(
    val onAddDuplicate: () -> Unit,
    val onOverride: () -> Unit,
    val onRename: () -> Unit,
    val onUpdateLink: (() -> Unit)? = null
)

internal fun hasUnfinishedDownloadNamed(filename: String): Boolean =
    ClintDownloadManager.downloadsFlow.value.any { it.status in DownloadStatus.NOT_FINISHED && it.filename == filename }

internal fun resolveDownloadConflict(
    context: Context,
    existingFinished: Boolean,
    request: DownloadConflictDialogRequest
): DownloadConflictDialogRequest? {
    if (!existingFinished) return request
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    return when (prefs[DownloadSettingsKeys.DUPLICATE_HANDLING]) {
        DownloadSettingsKeys.DUPLICATE_ADD -> {
            request.onAddDuplicate()
            null
        }
        DownloadSettingsKeys.DUPLICATE_OVERWRITE -> {
            request.onOverride()
            null
        }
        else -> request
    }
}

@Composable
internal fun DownloadConflictDialog(request: DownloadConflictDialogRequest, onDismiss: () -> Unit) {
    ClintDialog(
        title = stringResource(R.string.download_conflict_title),
        onDismiss = onDismiss,
        footer = { ClintDialogCancelFooter(onDismiss) }
    ) {
        request.onUpdateLink?.let { onUpdateLink ->
            ActionSheetRow(Icons.Filled.Link, stringResource(R.string.download_conflict_update_link)) { onDismiss(); onUpdateLink() }
        }
        ActionSheetRow(Icons.Filled.Download, stringResource(R.string.download_conflict_add_duplicate)) { onDismiss(); request.onAddDuplicate() }
        ActionSheetRow(Icons.Filled.Save, stringResource(R.string.download_conflict_override)) { onDismiss(); request.onOverride() }
        ActionSheetRow(Icons.Filled.FormatSize, stringResource(R.string.download_conflict_rename)) { onDismiss(); request.onRename() }
    }
}
