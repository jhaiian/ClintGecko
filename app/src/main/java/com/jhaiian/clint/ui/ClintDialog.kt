package com.jhaiian.clint.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.jhaiian.clint.R
import com.jhaiian.clint.base.ClintActivity
import com.jhaiian.clint.ui.glass.GlassDialog
import com.jhaiian.clint.ui.glass.GlassDialogPanel
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val ClintDialogContentMaxHeight = 440.dp
private val ClintLazyDialogContentMaxHeight = 560.dp

@Composable
internal fun ClintDialogStatusBarEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val systemBars = LocalSystemBars.current

    DisposableEffect(Unit) {
        val activity = context as? ClintActivity
        activity?.trackDialogShown()
        onDispose { activity?.trackDialogDismissed() }
    }

    DisposableEffect(systemBars) {
        (view.parent as? DialogWindowProvider)?.window?.let(systemBars::applyTo)
        onDispose {}
    }
}

fun Modifier.scrollToSelection(scrollState: ScrollState, selected: Boolean): Modifier = composed {
    val coroutineScope = rememberCoroutineScope()
    var hasScrolled by remember { mutableStateOf(false) }
    if (selected) {
        onGloballyPositioned { coordinates ->
            if (!hasScrolled) {
                hasScrolled = true
                val targetY = coordinates.positionInParent().y.roundToInt().coerceAtLeast(0)
                coroutineScope.launch { scrollState.scrollTo(targetY) }
            }
        }
    } else this
}

@Composable
fun ClintDialogFooter(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.End,
        content = content
    )
}

@Composable
fun ClintDialogButton(
    label: String,
    enabled: Boolean = true,
    color: Color = LocalClintColors.current.primary,
    onClick: () -> Unit
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            label,
            color = if (enabled) color else LocalClintColors.current.secondaryText,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun ClintDialogCancelFooter(onDismiss: () -> Unit) {
    ClintDialogFooter {
        ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
    }
}

@Composable
fun ClintDialogActionFooter(
    onCancel: () -> Unit,
    positiveLabel: String,
    onPositive: () -> Unit,
    positiveEnabled: Boolean = true,
    cancelLabel: String = stringResource(R.string.action_cancel)
) {
    ClintDialogFooter {
        ClintDialogButton(cancelLabel, onClick = onCancel)
        ClintDialogButton(positiveLabel, enabled = positiveEnabled, onClick = onPositive)
    }
}

@Composable
fun ClintDialog(
    title: String,
    onDismiss: () -> Unit,
    cancelable: Boolean = true,
    footer: @Composable () -> Unit = { ClintDialogCancelFooter(onDismiss) },
    scrollState: ScrollState = rememberScrollState(),
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalClintColors.current
    GlassDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = true,
            dismissOnBackPress = cancelable,
            dismissOnClickOutside = cancelable
        )
    ) {
        ClintDialogStatusBarEffect()
        Box {
            GlassDialogPanel(RoundedCornerShape(if (compact) 20.dp else 24.dp), colors.popupBackground) {
                Column {
                    Text(
                        title,
                        color = colors.onSurface,
                        fontSize = if (compact) 16.sp else 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = if (compact) {
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)
                        } else {
                            Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp)
                        }
                    )
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = ClintDialogContentMaxHeight)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 8.dp)
                    ) { content() }
                    footer()
                }
            }
        }
    }
}

@Composable
fun ClintLazyDialog(
    title: String,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit = { ClintDialogCancelFooter(onDismiss) },
    content: LazyListScope.() -> Unit
) {
    val colors = LocalClintColors.current
    GlassDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = true)) {
        ClintDialogStatusBarEffect()
        Box {
            GlassDialogPanel(RoundedCornerShape(24.dp), colors.popupBackground) {
                Column {
                    Text(
                        title,
                        color = colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp)
                    )
                    LazyColumn(
                        Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = ClintLazyDialogContentMaxHeight)
                            .padding(horizontal = 8.dp),
                        content = content
                    )
                    footer()
                }
            }
        }
    }
}

@Composable
fun ClintTitlelessDialog(
    onDismiss: () -> Unit,
    cancelable: Boolean = true,
    footer: @Composable () -> Unit = { ClintDialogCancelFooter(onDismiss) },
    scrollState: ScrollState = rememberScrollState(),
    maxContentHeight: Dp = ClintDialogContentMaxHeight,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalClintColors.current
    GlassDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = true,
            dismissOnBackPress = cancelable,
            dismissOnClickOutside = cancelable
        )
    ) {
        ClintDialogStatusBarEffect()
        Box {
            GlassDialogPanel(RoundedCornerShape(24.dp), colors.popupBackground) {
                Column {
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = maxContentHeight)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) { content() }
                    footer()
                }
            }
        }
    }
}
