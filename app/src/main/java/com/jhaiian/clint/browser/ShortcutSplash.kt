package com.jhaiian.clint.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.shortcuts.ShortcutIcon
import com.jhaiian.clint.shortcuts.ShortcutIconImage
import com.jhaiian.clint.shortcuts.ShortcutIconRenderer
import com.jhaiian.clint.shortcuts.WebAppShortcut
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ShortcutSplash(val shortcut: WebAppShortcut)

private const val SPLASH_MIN_MS = 400L
private const val SPLASH_MAX_MS = 4000L
private const val SPLASH_READY_PROGRESS = 80

@Composable
internal fun ShortcutSplashOverlay(activity: MainActivity, splash: ShortcutSplash?, onDone: () -> Unit) {
    var shown by remember { mutableStateOf<ShortcutSplash?>(null) }
    if (splash != null) shown = splash
    LaunchedEffect(splash) {
        if (splash == null) return@LaunchedEffect
        val startedAt = System.currentTimeMillis()
        withTimeoutOrNull(SPLASH_MAX_MS) {
            snapshotFlow {
                activity.uiState.tabsRevision
                (activity.tabManager.activeTab?.webView?.pageState?.progress ?: 100) >= SPLASH_READY_PROGRESS
            }.first { it }
        }
        delay((SPLASH_MIN_MS - (System.currentTimeMillis() - startedAt)).coerceAtLeast(0L))
        onDone()
    }
    AnimatedVisibility(
        visible = splash != null,
        enter = fadeIn(tween(0)),
        exit = fadeOut(tween(220))
    ) {
        shown?.let { SplashContent(it) }
    }
}

@Composable
private fun SplashContent(splash: ShortcutSplash) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val shortcut = splash.shortcut
    val background = shortcut.themeColor?.let { Color(it) } ?: colors.surface
    val textColor = if (shortcut.themeColor == null) colors.onSurface else if (background.luminance() > 0.5f) Color.Black else Color.White
    val icon by produceState<ShortcutIcon?>(null, shortcut) {
        value = withContext(Dispatchers.IO) { ShortcutIconRenderer.render(context, shortcut) }
    }
    Column(
        modifier = Modifier.fillMaxSize().background(background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon?.let { ShortcutIconImage(it, 96.dp) }
        Text(
            text = shortcut.name,
            color = textColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 320.dp).padding(start = 24.dp, end = 24.dp, top = 20.dp)
        )
    }
}
