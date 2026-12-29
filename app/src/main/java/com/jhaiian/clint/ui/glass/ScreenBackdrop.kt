package com.jhaiian.clint.ui.glass

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch

@Stable
interface ScreenLayer {
    fun DrawScope.drawOnScreen()

    fun tonesAt(bounds: Rect): ToneRange?

    suspend fun stream(soft: Boolean)
}

@Stable
class ScreenBackdrop(private val base: Color, private val layers: List<ScreenLayer>) : Backdrop, GlassTones {

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        val bleed = BaseBleed.toPx()
        drawRect(base, Offset(-bleed, -bleed), Size(size.width + bleed * 2, size.height + bleed * 2))
        val position = coordinates?.takeIf { it.isAttached }?.positionOnScreen() ?: return
        translate(-position.x, -position.y) {
            layers.forEach { layer -> with(layer) { drawOnScreen() } }
        }
    }

    override fun at(bounds: Rect): ToneRange? = layers.mapNotNull { it.tonesAt(bounds) }.reduceOrNull(ToneRange::plus)

    private companion object {
        val BaseBleed = 64.dp
    }
}

@Composable
fun StreamGlass(style: GlassStyle?, layers: List<ScreenLayer>, streaming: Boolean = true) {
    val active = streaming && style?.live == true
    val soft = style == null || style.blur >= SoftBlur
    LaunchedEffect(layers, soft, active) {
        if (active) layers.forEach { layer -> launch { layer.stream(soft) } }
    }
}

@Composable
fun rememberScreenGlass(
    style: GlassStyle?,
    layers: List<ScreenLayer>,
    streaming: Boolean = true,
    base: Color = LocalClintColors.current.background
): GlassBackdrops? {
    StreamGlass(style, layers, streaming)
    val shown = if (style?.live == true) layers else emptyList()
    return remember(shown, base) {
        if (shown.isEmpty()) return@remember null
        val backdrop = ScreenBackdrop(base, shown)
        GlassBackdrops(backdrop, tones = backdrop)
    }
}

class CopyBuffers {
    private val bitmaps = arrayOfNulls<Bitmap>(2)
    private var index = 0

    fun next(width: Int, height: Int): Bitmap =
        bitmaps[index]?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmaps[index] = it }

    fun differs(bitmap: Bitmap): Boolean = bitmaps[1 - index]?.let(bitmap::sameAs) != true

    fun swap() {
        index = 1 - index
    }

    fun discard() {
        bitmaps[index] = null
    }
}

private val SoftBlur = 8.dp
