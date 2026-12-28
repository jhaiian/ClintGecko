package com.jhaiian.clint.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.listscreen.PopupShape
import com.jhaiian.clint.ui.theme.LocalClintColors

private const val AnimationRedrawNanos = 500_000_000L

@Composable
fun ClintDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalClintColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        scrollState = scrollState,
        shape = PopupShape,
        containerColor = colors.popupBackground,
        border = BorderStroke(1.dp, colors.popupStroke)
    ) {
        RedrawWhileAnimating(expanded)
        content()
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
