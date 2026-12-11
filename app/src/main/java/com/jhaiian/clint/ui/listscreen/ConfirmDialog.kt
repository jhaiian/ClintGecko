package com.jhaiian.clint.ui.listscreen

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.theme.LocalClintColors

data class ConfirmDialogConfig(
    val title: String,
    val message: String,
    val positiveLabel: String,
    val onPositive: () -> Unit = {},
    val negativeLabel: String? = null,
    val onNegative: () -> Unit = {},
    val neutralLabel: String? = null,
    val onNeutral: () -> Unit = {},
    val cancelable: Boolean = true
)

@Composable
fun ConfirmDialogHost(config: ConfirmDialogConfig?, onDismiss: () -> Unit) {
    if (config == null) return
    val colors = LocalClintColors.current
    ClintDialog(
        title = config.title,
        onDismiss = onDismiss,
        cancelable = config.cancelable,
        footer = {
            ClintDialogFooter {
                config.neutralLabel?.let { label ->
                    ClintDialogButton(label) { onDismiss(); config.onNeutral() }
                }
                config.negativeLabel?.let { label ->
                    ClintDialogButton(label) { onDismiss(); config.onNegative() }
                }
                ClintDialogButton(config.positiveLabel) { onDismiss(); config.onPositive() }
            }
        }
    ) {
        Text(config.message, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}
