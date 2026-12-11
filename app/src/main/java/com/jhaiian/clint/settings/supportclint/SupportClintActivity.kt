package com.jhaiian.clint.settings.supportclint

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.ui.DocumentViewer
import com.jhaiian.clint.ui.OverlayHostActivity
import com.jhaiian.clint.ui.theme.ClintComposeTheme

class SupportClintActivity : ClintActivity(), OverlayHostActivity {

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            ClintComposeTheme {
                Box {
                    SupportClintScreen(
                        onBack = { finish() },
                        onViewSupportersClick = {
                            DocumentViewer.show(
                                this@SupportClintActivity,
                                getString(R.string.document_viewer_supporters_title),
                                DocumentViewer.SUPPORTERS_URL
                            )
                        }
                    )
                    overlayContent?.invoke()
                }
            }
        }
    }
}
