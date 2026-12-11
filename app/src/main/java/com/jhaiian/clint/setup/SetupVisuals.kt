package com.jhaiian.clint.setup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlin.math.PI
import kotlin.math.min
import androidx.compose.ui.graphics.Brush

internal const val TAU = (2.0 * PI).toFloat()

@Composable
internal fun rememberLoopClock(periodMillis: Int, label: String): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMillis, easing = LinearEasing)),
        label = label
    )
}

@Composable
internal fun rememberEntrances(count: Int): List<Animatable<Float, AnimationVector1D>> {
    val entrance = LocalSetupEntrance.current
    return remember { List(count) { Animatable(if (entrance) 0f else 1f) } }
}

internal fun ease(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

internal fun window(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)

internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
internal fun FittedBox(designWidth: Dp, designHeight: Dp, modifier: Modifier = Modifier, fill: Float = 0.9f, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val scale = min(maxWidth.value * fill / designWidth.value, maxHeight.value * fill / designHeight.value).coerceIn(0.4f, 1.25f)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .requiredSize(designWidth, designHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            content()
        }
    }
}

@Composable
internal fun SkeletonLine(widthFraction: Float, color: Color, shimmer: Float, height: Dp = 8.dp, modifier: Modifier = Modifier) {
    val highlight = LocalClintColors.current.primary
    Box(
        modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(CircleShape)
            .background(color)
            .drawBehind {
                val x = (shimmer * 1.6f - 0.3f) * size.width
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, highlight.copy(alpha = 0.18f), Color.Transparent),
                        startX = x - size.width * 0.25f,
                        endX = x + size.width * 0.25f
                    )
                )
            }
    )
}
