package com.jhaiian.clint.mediacapture

import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SubtitlePreviewDialog(
    media: DetectedMedia,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    var isLoading by remember(media.id) { mutableStateOf(true) }
    var content by remember(media.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(media.id) {
        content = withContext(Dispatchers.IO) { SubtitleFileProbe.fetchText(media) }
            ?.takeIf { it.isNotBlank() }
        isLoading = false
    }

    ClintDialog(
        title = stringResource(R.string.media_capture_subtitle_preview_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.back), onClick = onDismiss)
            }
        }
    ) {
        val text = content
        when {
            isLoading -> Box(
                Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.primary, trackColor = colors.surfaceVariant)
            }
            text == null -> Text(
                stringResource(R.string.media_capture_subtitle_preview_error),
                color = colors.secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp)
            )
            else -> SelectionContainer {
                Text(
                    text,
                    color = colors.onSurface,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
