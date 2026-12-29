package com.jhaiian.clint.settings.holdmenu

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.browser.sheets.HoldMenuStore
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.rememberMaxContentWidth
import com.jhaiian.clint.ui.theme.ClintComposeTheme

class HoldMenuActivity : ClintActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val state = HoldMenuUiState(HoldMenuStore.read(prefs))

        setContent {
            ClintComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                var resetConfirm by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

                Box {
                    HoldMenuScreen(
                        state = state,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onCenteredChanged = { centered ->
                            state.centered = centered
                            HoldMenuStore.writeCentered(prefs, centered)
                        },
                        onOrderChanged = { HoldMenuStore.writeOrder(prefs, state.items) },
                        onToggle = { item ->
                            state.toggle(item)
                            HoldMenuStore.writeHidden(prefs, state.hidden)
                        },
                        onResetClick = {
                            resetConfirm = ConfirmDialogConfig(
                                title = getString(R.string.hold_menu_reset_title),
                                message = getString(R.string.hold_menu_reset_message),
                                negativeLabel = getString(R.string.action_cancel),
                                positiveLabel = getString(R.string.menu_customization_reset_action),
                                onPositive = {
                                    HoldMenuStore.reset(prefs)
                                    state.load(HoldMenuStore.read(prefs))
                                }
                            )
                        }
                    )

                    ConfirmDialogHost(resetConfirm) { resetConfirm = null }
                }
            }
        }
    }
}
