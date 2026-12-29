package com.jhaiian.clint.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.LocalInsideGlass
import com.jhaiian.clint.ui.glass.ProvideWindowGlass
import com.jhaiian.clint.ui.glass.glassPanel
import com.jhaiian.clint.ui.glass.glassStyleFor
import com.jhaiian.clint.ui.listscreen.PopupShape
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.delay

private const val AnimationRedrawNanos = 500_000_000L
private const val CloseAnimationMillis = 500L

@Composable
fun ClintDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalClintColors.current
    val glass = glassStyleFor(GlassSurface.DIALOGS)
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            closing = true
        } else {
            delay(CloseAnimationMillis)
            closing = false
        }
    }
    ProvideWindowGlass(active = expanded || closing) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = if (glass == null) {
                modifier
            } else {
                Modifier
                    .glassPanel(glass, PopupShape, colors.popupBackground, castShadow = false, backing = colors.background)
                    .then(modifier)
            },
            scrollState = scrollState,
            shape = PopupShape,
            containerColor = if (glass == null) colors.popupBackground else Color.Transparent,
            shadowElevation = if (glass == null) MenuDefaults.ShadowElevation else 0.dp,
            border = if (glass == null) BorderStroke(1.dp, colors.popupStroke) else null
        ) {
            RedrawWhileAnimating(expanded)
            CompositionLocalProvider(LocalInsideGlass provides (glass != null)) { content() }
        }
    }
}

@Composable
private fun RedrawWhileAnimating(expanded: Boolean) {
    val view = LocalView.current
    LaunchedEffect(view, expanded) {
        val start = withFrameNanos { it }
        do {
            view.invalidate()
        } while (withFrameNanos { it } - start < AnimationRedrawNanos)
    }
}

@Composable
fun ClintDropdownTextItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label, color = LocalClintColors.current.popupText) }, onClick = onClick)
}
