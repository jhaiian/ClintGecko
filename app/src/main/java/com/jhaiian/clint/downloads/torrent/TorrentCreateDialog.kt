package com.jhaiian.clint.downloads.torrent

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadDialogToggle
import com.jhaiian.clint.downloads.DownloadFileHelper
import com.jhaiian.clint.downloads.DownloadProgressBar
import com.jhaiian.clint.downloads.DownloadRowProgress
import com.jhaiian.clint.downloads.PillButton
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.copyToClipboard
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.get

@Composable
internal fun TorrentCreateDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var noticeAccepted by remember {
        mutableStateOf(PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.TORRENT_NOTICE_SHOWN])
    }
    if (!noticeAccepted) {
        TorrentNoticeDialog(
            onAccept = { vpnOnly ->
                TorrentNetwork.acceptNotice(context, vpnOnly)
                noticeAccepted = true
            },
            onDismiss = onClose
        )
        return
    }
    LifecycleStartEffect(Unit) {
        TorrentCreator.isVisible = true
        TorrentCreatorNotice.cancel(context)
        onStopOrDispose { TorrentCreator.isVisible = false }
    }
    val creation by TorrentCreator.state.collectAsState()
    val readyFiles = (creation as? TorrentCreation.Ready)?.files
    var name by remember(readyFiles) { mutableStateOf(readyFiles?.name.orEmpty()) }
    var seeds by remember(readyFiles) { mutableStateOf(true) }

    fun close() {
        if (creation !is TorrentCreation.Working) TorrentCreator.reset()
        onClose()
    }

    ClintDialog(
        title = stringResource(if (creation is TorrentCreation.Failed) R.string.torrent_create_failed_title else R.string.torrent_create_title),
        onDismiss = ::close,
        footer = {
            TorrentCreateFooter(
                creation = creation,
                canCreate = name.isNotBlank(),
                onCreate = { files -> TorrentCreator.create(context, files, name.trim(), seeds) },
                onClose = ::close
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val phase = creation) {
                TorrentCreation.Choosing -> TorrentFileChoice()
                TorrentCreation.Reading -> ReadingFiles()
                is TorrentCreation.Ready -> TorrentForm(phase.files, name, onNameChange = { name = it }, seeds, onSeedsChange = { seeds = it })
                is TorrentCreation.Working -> CreatingTorrent(phase)
                is TorrentCreation.Done -> CreatedTorrent(phase)
                is TorrentCreation.Failed -> BodyText(phase.message)
            }
        }
    }
}

@Composable
private fun TorrentCreateFooter(creation: TorrentCreation, canCreate: Boolean, onCreate: (TorrentFiles) -> Unit, onClose: () -> Unit) {
    when (creation) {
        TorrentCreation.Choosing, TorrentCreation.Reading ->
            ClintDialogFooter { ClintDialogButton(stringResource(R.string.action_cancel), onClick = onClose) }
        is TorrentCreation.Ready -> ClintDialogActionFooter(
            onCancel = onClose,
            positiveLabel = stringResource(R.string.torrent_create_action),
            onPositive = { onCreate(creation.files) },
            positiveEnabled = canCreate
        )
        is TorrentCreation.Working -> ClintDialogActionFooter(
            onCancel = TorrentCreator::reset,
            positiveLabel = stringResource(R.string.torrent_create_hide),
            onPositive = onClose
        )
        is TorrentCreation.Done -> ClintDialogFooter { ClintDialogButton(stringResource(R.string.action_close), onClick = onClose) }
        is TorrentCreation.Failed -> ClintDialogActionFooter(
            onCancel = onClose,
            positiveLabel = stringResource(R.string.mega_action_try_again),
            onPositive = TorrentCreator::reset
        )
    }
}

@Composable
private fun TorrentFileChoice() {
    val context = LocalContext.current
    var wantsFolder by rememberSaveable { mutableStateOf(false) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) TorrentCreator.readFiles(context, uris)
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) TorrentCreator.readFolder(context, tree)
    }

    fun openPicker() = if (wantsFolder) folder.launch(null) else files.launch(arrayOf("*/*"))

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { openPicker() }

    fun choose(isFolder: Boolean) {
        wantsFolder = isFolder
        if (DownloadFileHelper.needsLegacyStoragePermission(context)) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else openPicker()
    }

    BodyText(stringResource(R.string.torrent_create_intro))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(
            stringResource(R.string.torrent_create_choose_files), Icons.Filled.UploadFile, filled = true,
            onClick = { choose(isFolder = false) }, modifier = Modifier.fillMaxWidth()
        )
        PillButton(
            stringResource(R.string.torrent_create_choose_folder), Icons.Filled.Folder, filled = false,
            onClick = { choose(isFolder = true) }, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ReadingFiles() {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = LocalClintColors.current.primary)
        Text(
            stringResource(R.string.torrent_create_reading), color = LocalClintColors.current.onSurface,
            fontSize = 14.sp, modifier = Modifier.padding(start = 16.dp)
        )
    }
}

@Composable
private fun TorrentForm(
    files: TorrentFiles,
    name: String,
    onNameChange: (String) -> Unit,
    seeds: Boolean,
    onSeedsChange: (Boolean) -> Unit
) {
    val size = formatFileSize(files.totalBytes)
    ClintOutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.torrent_feed_name)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    HintText(
        stringResource(
            R.string.torrent_file_size_priority, pluralStringResource(R.plurals.torrent_file_count, files.entries.size, files.entries.size), size
        )
    )
    SettingsSection(LocalClintColors.current.dialogSectionBackground, bottomSpacing = 0.dp) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            DownloadDialogToggle(
                title = stringResource(R.string.torrent_start_seeding),
                summary = stringResource(R.string.torrent_create_seed_summary),
                checked = seeds,
                onToggle = { onSeedsChange(!seeds) }
            )
        }
    }
    if (seeds && files.root == null) HintText(stringResource(R.string.torrent_create_copy_hint, size))
}

@Composable
private fun CreatingTorrent(creation: TorrentCreation.Working) {
    TorrentName(creation.name)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BodyText(stringResource(R.string.torrent_create_progress, creation.percent))
        DownloadProgressBar(DownloadRowProgress.Determinate(creation.percent / 100f), LocalClintColors.current.primary)
    }
    HintText(stringResource(R.string.torrent_create_background_hint))
}

@Composable
private fun CreatedTorrent(creation: TorrentCreation.Done) {
    val context = LocalContext.current
    val copiedMessage = stringResource(R.string.download_dialog_link_copied)
    TorrentName(creation.name)
    BodyText(stringResource(R.string.torrent_create_done))
    HintText(stringResource(if (creation.isSeeding) R.string.torrent_create_done_seeding else R.string.torrent_create_seed_summary))
    TorrentExportButtons(creation.infoHash, creation.name) {
        PillButton(
            stringResource(R.string.torrent_create_copy_magnet), Icons.Filled.Link, filled = false,
            onClick = { context.copyToClipboard("", creation.magnet, copiedMessage) }
        )
    }
}

@Composable
private fun TorrentName(name: String) =
    Text(name, color = LocalClintColors.current.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)

@Composable
private fun BodyText(text: String) = Text(text, color = LocalClintColors.current.onSurface, fontSize = 14.sp)

@Composable
private fun HintText(text: String) = Text(text, color = LocalClintColors.current.secondaryText, fontSize = 13.sp)
