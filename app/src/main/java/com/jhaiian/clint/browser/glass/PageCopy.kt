package com.jhaiian.clint.browser.glass

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.ui.glass.CopyBuffers
import com.jhaiian.clint.ui.glass.ScreenLayer
import com.jhaiian.clint.ui.glass.ToneGrid
import com.jhaiian.clint.ui.glass.ToneRange
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt

@Stable
class PageCopy(private val lifecycle: Lifecycle) : ScreenLayer {

    private class Frame(val page: View, val image: ImageBitmap, val tones: ToneGrid) {
        fun area(): Rect {
            val location = IntArray(2)
            page.getLocationOnScreen(location)
            return Rect(Offset(location[0].toFloat(), location[1].toFloat()), Size(page.width.toFloat(), page.height.toFloat()))
        }
    }

    private var shownPage: ClintWebView? by mutableStateOf(null)
    private var frame: Frame? by mutableStateOf(null)
    private val capturing = Mutex()

    var page: ClintWebView?
        get() = shownPage
        set(value) {
            if (value === shownPage) return
            shownPage = value
            frame = null
        }

    override fun DrawScope.drawOnScreen() {
        val shown = frame ?: return
        val area = shown.area()
        val pageSize = IntSize(area.width.roundToInt(), area.height.roundToInt())
        val drawPage: DrawScope.() -> Unit = {
            translate(area.left, area.top) { drawImage(shown.image, dstSize = pageSize) }
        }
        scale(1f, -1f, Offset(0f, area.top), drawPage)
        scale(1f, -1f, Offset(0f, area.bottom), drawPage)
        drawPage()
    }

    override fun tonesAt(bounds: Rect): ToneRange? {
        val shown = frame ?: return null
        val area = shown.area()
        if (area.isEmpty) return null
        val left = (bounds.left - area.left) / area.width
        val right = (bounds.right - area.left) / area.width
        val top = (bounds.top - area.top) / area.height
        val bottom = (bounds.bottom - area.top) / area.height
        val mirrored = listOf(top to bottom, -bottom to -top, 2f - bottom to 2f - top)
        return mirrored
            .mapNotNull { (start, end) -> shown.tones.range(Rect(left, start, right, end).intersect(WholePage)) }
            .reduceOrNull(ToneRange::plus)
    }

    override suspend fun stream(soft: Boolean) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            capturing.withLock {
                snapshotFlow { shownPage }.collectLatest { current ->
                    if (current != null) follow(current, if (soft) SOFT_SCALE else SHARP_SCALE)
                }
            }
        }
    }

    private suspend fun follow(page: ClintWebView, scale: Float) {
        val motion = Channel<Unit>(Channel.CONFLATED)
        val listener: () -> Unit = { motion.trySend(Unit) }
        val buffers = CopyBuffers()
        var restlessUntil = SystemClock.uptimeMillis() + SETTLE_MS
        page.motionListener = listener
        try {
            while (true) {
                val bitmap = buffers.next(
                    (page.width * scale).roundToInt().coerceAtLeast(1),
                    (page.height * scale).roundToInt().coerceAtLeast(1)
                )
                val copied = copy(page, bitmap)
                val changed = copied == true && (frame == null || buffers.differs(bitmap))
                if (copied == null) buffers.discard()
                if (changed) {
                    frame = Frame(page, bitmap.asImageBitmap(), ToneGrid(bitmap))
                    buffers.swap()
                }
                val pause = when {
                    copied != true -> RETRY_MS
                    changed || SystemClock.uptimeMillis() < restlessUntil -> RESTLESS_MS
                    else -> STILL_MS
                }
                delay(FRAME_MS)
                if (withTimeoutOrNull(pause - FRAME_MS) { motion.receive() } != null) {
                    restlessUntil = SystemClock.uptimeMillis() + SETTLE_MS
                }
            }
        } finally {
            if (page.motionListener === listener) page.motionListener = null
        }
    }

    private suspend fun copy(page: ClintWebView, target: Bitmap): Boolean? = withTimeoutOrNull(COPY_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation -> page.copyPage(target) { copied -> continuation.resume(copied) } }
    }

    private companion object {
        val WholePage = Rect(0f, 0f, 1f, 1f)
        const val SOFT_SCALE = 1f / 6f
        const val SHARP_SCALE = 1f / 3f
        const val FRAME_MS = 33L
        const val RESTLESS_MS = 100L
        const val RETRY_MS = 250L
        const val STILL_MS = 1500L
        const val SETTLE_MS = 2500L
        const val COPY_TIMEOUT_MS = 1000L
    }
}
