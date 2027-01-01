package com.jhaiian.clint.downloads.torrent.feeds

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.delegates.DownloadFolderPickerHost
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.ui.ClintSnackbarHost
import com.jhaiian.clint.ui.ConfirmDialogHostActivity
import com.jhaiian.clint.ui.SnackbarHostActivity
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.theme.ClintComposeTheme

class TorrentFeedsActivity : ClintActivity(), SnackbarHostActivity, ConfirmDialogHostActivity, DownloadFolderPickerHost {

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    override val snackbarHostState = SnackbarHostState()

    override var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)

    private var onFolderPicked: ((Uri) -> Unit)? = null

    private val folderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onFolderPicked?.invoke(uri)
        onFolderPicked = null
    }

    override fun pickDownloadFolder(onPicked: (Uri) -> Unit) {
        onFolderPicked = onPicked
        folderLauncher.launch(null)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ClintDownloadManager.init(this)
        val state = TorrentFeedsUiState(this)

        setContent {
            ClintComposeTheme {
                Box {
                    TorrentFeedsScreen(state, maxContentWidth = rememberMaxContentWidth(this@TorrentFeedsActivity), onExit = ::finish)
                    ConfirmDialogHost(confirmDialogConfig) { confirmDialogConfig = null }
                    overlayContent?.invoke()
                    ClintSnackbarHost(hostState = snackbarHostState)
                }
            }
        }
    }

    companion object {
        fun open(context: Context) = context.startActivity(Intent(context, TorrentFeedsActivity::class.java))
    }
}
