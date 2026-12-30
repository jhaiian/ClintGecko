package com.jhaiian.clint.browser.delegates

import android.widget.Toast
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.downloads.torrent.TorrentLinks
import com.jhaiian.clint.downloads.torrent.TorrentOrigin
import com.jhaiian.clint.downloads.torrent.showTorrentDialog
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.ui.SnackbarHostActivity

internal fun <T> T.showTorrentDownload(
    origin: TorrentOrigin,
    onSaveFile: (() -> Unit)? = null
) where T : ClintActivity, T : DownloadFolderPickerHost, T : SnackbarHostActivity {
    showTorrentDialog(origin, onSaveFile = onSaveFile) { name, startPaused ->
        if (startPaused) showDownloadAddedSnackbar(name)
        else showDownloadStartedSnackbar(name, DownloadSettingsKeys.MODE_DEFAULT, null)
    }
}

internal fun <T> T.openMagnet(link: String) where T : ClintActivity, T : DownloadFolderPickerHost, T : SnackbarHostActivity {
    val magnet = TorrentLinks.findMagnet(link)
    if (magnet == null) {
        Toast.makeText(this, R.string.torrent_error_invalid_magnet, Toast.LENGTH_SHORT).show()
        return
    }
    showTorrentDownload(TorrentOrigin.Magnet(magnet))
}

internal fun MainActivity.opensAsMagnet(url: String): Boolean {
    if (!TorrentLinks.isMagnet(url) || !TorrentLinks.opensInClint(this)) return false
    openMagnet(url)
    return true
}
