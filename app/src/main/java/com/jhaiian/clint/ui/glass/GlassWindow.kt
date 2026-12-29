package com.jhaiian.clint.ui.glass

import android.view.PixelCopy
import android.view.ViewTreeObserver
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.jhaiian.clint.ui.findActivity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

interface GlassPageHost {
    val glassPage: ScreenLayer
}

@Composable
fun ProvideWindowGlass(active: Boolean = true, content: @Composable () -> Unit) {
    val style = glassStyleFor(GlassSurface.DIALOGS)
    val view = LocalView.current
    val activity = LocalContext.current.findActivity()
    val live = active && style?.live == true
    val layers: List<ScreenLayer> = remember(live, view, activity) {
        if (!live) {
            emptyList()
        } else {
            val dialog = generateSequence(view.parent) { it.parent }.firstNotNullOfOrNull { (it as? DialogWindowProvider)?.window }
            listOfNotNull((activity as? GlassPageHost)?.glassPage) + listOfNotNull(activity?.window, dialog).map(::WindowCopy)
        }
    }
    CompositionLocalProvider(
        LocalGlassStyle provides style,
        LocalGlassBackdrops provides rememberScreenGlass(style, layers),
        LocalInsideGlass provides false,
        content = content
    )
}

@Composable
fun GlassDialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) {
    ProvideWindowGlass {
        Dialog(onDismissRequest = onDismissRequest, properties = properties, content = content)
    }
}

@Stable
private class WindowCopy(private val window: Window) : CopiedLayer() {

    override suspend fun stream(soft: Boolean) {
        val decor = window.peekDecorView() ?: return
        val scale = if (soft) SOFT_SCALE else SHARP_SCALE
        val redraws = Channel<Unit>(Channel.CONFLATED)
        val listener = ViewTreeObserver.OnDrawListener { redraws.trySend(Unit) }
        val buffers = CopyBuffers()
        decor.viewTreeObserver.addOnDrawListener(listener)
        try {
            while (true) {
                val width = (decor.width * scale).roundToInt()
                val height = (decor.height * scale).roundToInt()
                if (width <= 0 || height <= 0) {
                    delay(RETRY_MS)
                    continue
                }
                val bitmap = buffers.next(width, height)
                if (!copyPixels { finished, handler -> PixelCopy.request(window, bitmap, finished, handler) }) {
                    delay(RETRY_MS)
                    continue
                }
                if (buffers.differs(bitmap)) {
                    show(bitmap, decor)
                    buffers.swap()
                }
                redraws.receive()
                delay(FRAME_MS)
            }
        } finally {
            decor.viewTreeObserver.removeOnDrawListener(listener)
        }
    }
}
