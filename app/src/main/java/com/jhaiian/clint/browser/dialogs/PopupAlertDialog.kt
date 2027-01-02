package com.jhaiian.clint.browser.dialogs

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.webview.DontAskAgainRow
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.theme.LocalClintColors
import android.text.Html
import android.widget.TextView

data class PopupAlertRequest(
    val sourceHost: String,
    val newUrl: String,
    val showRemember: Boolean,
    val onAllow: (remember: Boolean) -> Unit,
    val onDeny: (remember: Boolean) -> Unit
)

@Composable
internal fun PopupAlertDialog(request: PopupAlertRequest, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    var dontAsk by remember(request) { mutableStateOf(false) }

    ClintDialog(
        title = stringResource(R.string.popup_alert_title),
        onDismiss = { onDismiss(); request.onDeny(false) },
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_no)) { onDismiss(); request.onDeny(dontAsk) }
                ClintDialogButton(stringResource(R.string.action_yes)) { onDismiss(); request.onAllow(dontAsk) }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {

            AndroidView(
                factory = { ctx ->
                    TextView(ctx).apply {
                        setTextColor(colors.onSurface.toArgb())
                        textSize = 14f
                    }
                },
                update = { tv ->
                    tv.setTextColor(colors.onSurface.toArgb())
                    tv.text = Html.fromHtml(
                        context.getString(R.string.popup_alert_message, request.sourceHost),
                        Html.FROM_HTML_MODE_COMPACT
                    )
                }
            )
            Text(
                stringResource(R.string.popup_alert_opens_label),
                color = colors.primary,
                fontSize = 11.sp,
                letterSpacing = 0.1.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            Surface(color = insideGlass(colors.cardBackground), shape = RoundedCornerShape(14.dp)) {
                Text(
                    request.newUrl,
                    color = colors.onSurface,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(14.dp)
                )
            }
            if (request.showRemember) DontAskAgainRow(dontAsk) { dontAsk = it }
        }
    }
}
