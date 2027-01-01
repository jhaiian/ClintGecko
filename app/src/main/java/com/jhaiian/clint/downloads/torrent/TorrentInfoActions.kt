package com.jhaiian.clint.downloads.torrent

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.PillButton
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TorrentExportButtons(infoHash: String, name: String, modifier: Modifier = Modifier, more: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareLabel = stringResource(R.string.torrent_share_file)

    fun tell(@StringRes message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(TorrentLinks.MIME_TYPE)) { target ->
        if (target != null) scope.launch {
            tell(if (TorrentFileExport.save(context, infoHash, target)) R.string.torrent_file_saved else R.string.torrent_file_export_failed)
        }
    }

    fun share() {
        scope.launch {
            if (!TorrentFileExport.share(context, infoHash, name, shareLabel)) tell(R.string.torrent_file_export_failed)
        }
    }

    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PillButton(
            stringResource(R.string.torrent_save_file), Icons.Filled.Save, filled = false,
            onClick = { saveLauncher.launch(TorrentFileExport.fileName(name)) }
        )
        PillButton(shareLabel, Icons.Filled.Share, filled = false, onClick = ::share)
        more()
    }
}

@Composable
internal fun TorrentInfoActions(download: DownloadItem, source: TorrentSource) {
    val context = LocalContext.current
    var asksRecheck by rememberSaveable { mutableStateOf(false) }
    TorrentExportButtons(source.infoHash, download.filename, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (download.canRecheck) {
            PillButton(stringResource(R.string.torrent_recheck), Icons.Filled.Sync, filled = false, onClick = { asksRecheck = true })
        }
    }
    if (asksRecheck) {
        ConfirmDialogHost(
            ConfirmDialogConfig(
                title = stringResource(R.string.torrent_recheck_title),
                message = stringResource(R.string.torrent_recheck_message),
                positiveLabel = stringResource(R.string.torrent_recheck),
                onPositive = { TorrentRecheck.request(context, download.id) },
                negativeLabel = stringResource(R.string.action_cancel)
            ),
            onDismiss = { asksRecheck = false }
        )
    }
}
