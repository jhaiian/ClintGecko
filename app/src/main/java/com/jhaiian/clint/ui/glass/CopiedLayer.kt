package com.jhaiian.clint.ui.glass

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.roundToInt

@Stable
abstract class CopiedLayer : ScreenLayer {

    private class Frame(val image: ImageBitmap, val origin: Offset, val size: IntSize, val tones: ToneGrid)

    private var frame: Frame? by mutableStateOf(null)

    protected fun show(bitmap: Bitmap, source: View) {
        val location = IntArray(2)
        source.getLocationOnScreen(location)
        frame = Frame(
            image = bitmap.asImageBitmap(),
            origin = Offset(location[0].toFloat(), location[1].toFloat()),
            size = IntSize(source.width, source.height),
            tones = ToneGrid(bitmap)
        )
    }

    override fun DrawScope.drawOnScreen() {
        val shown = frame ?: return
        translate(shown.origin.x, shown.origin.y) {
            drawImage(shown.image, dstSize = shown.size)
        }
    }

    override fun tonesAt(bounds: Rect): ToneRange? {
        val shown = frame ?: return null
        val width = shown.size.width.toFloat()
        val height = shown.size.height.toFloat()
        val area = bounds.translate(-shown.origin.x, -shown.origin.y)
        return shown.tones.range(Rect(area.left / width, area.top / height, area.right / width, area.bottom / height))
    }

    protected companion object {
        const val SOFT_SCALE = 0.25f
        const val SHARP_SCALE = 0.5f
        const val FRAME_MS = 33L
        const val RETRY_MS = 250L
    }
}

@Stable
class SurfaceCopy : CopiedLayer() {

    var surface: SurfaceView? = null

    override suspend fun stream(soft: Boolean) {
        val scale = if (soft) SOFT_SCALE else SHARP_SCALE
        val buffers = CopyBuffers()
        while (true) {
            val shown = surface
            val width = ((shown?.width ?: 0) * scale).roundToInt()
            val height = ((shown?.height ?: 0) * scale).roundToInt()
            if (shown == null || width <= 0 || height <= 0) {
                delay(RETRY_MS)
                continue
            }
            val bitmap = buffers.next(width, height)
            val copied = copyPixels { listener, handler -> PixelCopy.request(shown, bitmap, listener, handler) }
            val changed = copied && buffers.differs(bitmap)
            if (changed) {
                show(bitmap, shown)
                buffers.swap()
            }
            delay(if (changed) FRAME_MS else RETRY_MS)
        }
    }
}

internal suspend fun copyPixels(request: (PixelCopy.OnPixelCopyFinishedListener, Handler) -> Unit): Boolean =
    suspendCancellableCoroutine { continuation ->
        try {
            request(
                PixelCopy.OnPixelCopyFinishedListener { result -> continuation.resume(result == PixelCopy.SUCCESS) },
                Handler(Looper.getMainLooper())
            )
        } catch (_: IllegalArgumentException) {
            continuation.resume(false)
        }
    }
