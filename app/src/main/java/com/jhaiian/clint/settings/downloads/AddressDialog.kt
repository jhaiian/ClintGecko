package com.jhaiian.clint.settings.downloads

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentBans
import com.jhaiian.clint.downloads.torrent.TorrentTrackers
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintOutlinedTextField

private const val LIST_MIN_LINES = 4
private const val LIST_MAX_LINES = 10

@Composable
internal fun AddressDialog(
    title: String,
    initial: String,
    message: String,
    errorFor: @Composable (String) -> String?,
    maxLines: Int,
    minLines: Int = 1,
    positiveLabel: String = stringResource(R.string.action_save),
    keyboardType: KeyboardType = KeyboardType.Uri,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val error = errorFor(text)
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = positiveLabel,
                onPositive = { onConfirm(text) },
                positiveEnabled = error == null
            )
        }
    ) {
        ClintOutlinedTextField(
            value = text,
            onValueChange = { text = it },
            isError = error != null,
            minLines = minLines,
            maxLines = maxLines,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = keyboardType),
            supportingText = { Text(error ?: message) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
internal fun TrackersDialog(
    title: String,
    initial: String,
    message: String,
    positiveLabel: String,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) = AddressDialog(
    title = title,
    initial = initial,
    message = message,
    errorFor = { text ->
        remember(text) { TorrentTrackers.firstInvalid(text) }?.let { stringResource(R.string.torrent_tracker_list_invalid, it) }
    },
    minLines = LIST_MIN_LINES,
    maxLines = LIST_MAX_LINES,
    positiveLabel = positiveLabel,
    onConfirm = { onConfirm(TorrentTrackers.parse(it)) },
    onDismiss = onDismiss
)

@Composable
internal fun BannedPeersDialog(initial: List<String>, onConfirm: (List<String>) -> Unit, onDismiss: () -> Unit) = AddressDialog(
    title = stringResource(R.string.torrent_banned_title),
    initial = initial.joinToString("\n"),
    message = stringResource(R.string.torrent_banned_message),
    errorFor = { text -> remember(text) { TorrentBans.firstInvalid(text) }?.let { stringResource(R.string.torrent_banned_invalid, it) } },
    minLines = LIST_MIN_LINES,
    maxLines = LIST_MAX_LINES,
    onConfirm = { onConfirm(TorrentBans.parse(it)) },
    onDismiss = onDismiss
)
