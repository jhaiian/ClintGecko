package com.jhaiian.clint.downloads

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.ClintDropdownMenu
import com.jhaiian.clint.ui.ClintDropdownTextItem
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
internal fun DownloadDialogLabel(text: String) {
    val colors = LocalClintColors.current
    Text(text, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
}

@Composable
internal fun DownloadDialogToggle(title: String, summary: String, checked: Boolean, onToggle: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(summary, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        ClintSwitch(checked = checked)
    }
}

@Composable
internal fun OpenTorrentFileRow(compact: Boolean, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = if (compact) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(if (compact) 16.dp else 20.dp))
        Text(
            stringResource(R.string.torrent_open_file), color = colors.onSurface,
            fontSize = if (compact) 12.sp else 13.sp, modifier = Modifier.padding(start = if (compact) 8.dp else 10.dp)
        )
    }
}

@Composable
internal fun DownloadLocationPicker(
    locationMode: String,
    customUri: Uri?,
    onLocationModeChange: (String) -> Unit,
    onCustomUriChange: (Uri) -> Unit,
    onPickFolder: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    var menuOpen by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val storageInfoText = remember(locationMode, customUri) { resolveStorageInfoText(context, locationMode, customUri) }
    Box(Modifier.onGloballyPositioned { anchorWidthPx = it.size.width }) {
        Row(
            Modifier.fillMaxWidth().clickable { menuOpen = true }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.download_location_label), color = colors.secondaryText, fontSize = 11.sp)
                Text(
                    if (locationMode == DownloadSettingsKeys.MODE_CUSTOM) stringResource(R.string.download_location_option_custom)
                    else stringResource(R.string.download_location_option_default),
                    color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = colors.iconTint)
        }
        ClintDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            modifier = Modifier.width(with(density) { anchorWidthPx.toDp() })
        ) {
            ClintDropdownTextItem(stringResource(R.string.download_location_option_default)) {
                menuOpen = false
                onLocationModeChange(DownloadSettingsKeys.MODE_DEFAULT)
            }
            ClintDropdownTextItem(stringResource(R.string.download_location_option_custom)) {
                menuOpen = false
                onLocationModeChange(DownloadSettingsKeys.MODE_CUSTOM)
                if (customUri == null) onPickFolder()
            }
        }
    }
    if (locationMode == DownloadSettingsKeys.MODE_CUSTOM) {
        SavedLocationFolderRow(customUri = customUri, compact = false, onSelect = onCustomUriChange, onAddNew = onPickFolder)
    }
    if (storageInfoText.isNotEmpty()) {
        Text(storageInfoText, color = colors.secondaryText, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
