package com.jhaiian.clint.downloads.torrent

import android.content.Intent
import androidx.compose.runtime.key
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.delegates.DownloadFolderPickerHost
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadSavedLocations
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.ui.theme.ClintComposeTheme

internal fun <T> T.showTorrentDialog(
    origin: TorrentOrigin,
    replaces: DownloadItem? = null,
    onSaveFile: (() -> Unit)? = null,
    onClosed: () -> Unit = {},
    onAdded: (name: String, startPaused: Boolean) -> Unit
) where T : ClintActivity, T : DownloadFolderPickerHost {
    val state = TorrentAddState(this, origin, replaces)
    fun close() {
        overlayContent = null
        onClosed()
    }
    overlayContent = {
        ClintComposeTheme {
            key(state) {
                TorrentAddDialog(
                    state = state,
                    onPickFolder = {
                        pickDownloadFolder { uri ->
                            contentResolver.takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                            DownloadSavedLocations.add(this, uri)
                            state.customUri = uri
                        }
                    },
                    onSaveFile = onSaveFile?.let { save ->
                        {
                            overlayContent = null
                            save()
                        }
                    },
                    onView = {
                        close()
                        DownloadsActivity.open(this)
                    },
                    onAdded = { name, startPaused ->
                        close()
                        onAdded(name, startPaused)
                    },
                    onDismiss = ::close
                )
            }
        }
    }
}
