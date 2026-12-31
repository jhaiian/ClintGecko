package com.jhaiian.clint.downloads.torrent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDropdownMenu
import com.jhaiian.clint.ui.listscreen.ListMenuItem
import com.jhaiian.clint.ui.theme.LocalClintColors

private val TorrentFilePriority.icon: ImageVector
    get() = when (this) {
        TorrentFilePriority.SKIP -> Icons.Filled.Block
        TorrentFilePriority.NORMAL -> Icons.Outlined.Flag
        TorrentFilePriority.HIGH -> Icons.Filled.KeyboardArrowUp
        TorrentFilePriority.MAXIMUM -> Icons.Filled.KeyboardDoubleArrowUp
    }

@Composable
internal fun torrentFileNote(size: String, priority: TorrentFilePriority?): String =
    if (priority == null || priority == TorrentFilePriority.NORMAL) size
    else stringResource(R.string.torrent_file_size_priority, size, stringResource(priority.label))

@Composable
internal fun TorrentPriorityButton(current: TorrentFilePriority?, onChange: (TorrentFilePriority) -> Unit, canSkip: Boolean = true) {
    val colors = LocalClintColors.current
    val label = stringResource(current?.label ?: R.string.torrent_priority_mixed)
    val isRaised = current == TorrentFilePriority.HIGH || current == TorrentFilePriority.MAXIMUM
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp).semantics { stateDescription = label }) {
            Icon(
                (current ?: TorrentFilePriority.NORMAL).icon, contentDescription = stringResource(R.string.torrent_priority_action),
                tint = if (isRaised) colors.primary else colors.iconTint, modifier = Modifier.size(20.dp)
            )
        }
        ClintDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            TorrentFilePriority.entries.reversed().filter { canSkip || it != TorrentFilePriority.SKIP }.forEach { priority ->
                ListMenuItem(priority.icon, stringResource(priority.label), checked = priority == current) {
                    menuOpen = false
                    onChange(priority)
                }
            }
        }
    }
}
