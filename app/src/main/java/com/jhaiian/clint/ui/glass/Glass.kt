package com.jhaiian.clint.ui.glass

import android.os.Build
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.flow.collectLatest

@Stable
class GlassBackdrops(val source: Backdrop, val needsBlur: Boolean = true, val tones: GlassTones? = null)

val LocalGlassBackdrops = staticCompositionLocalOf<GlassBackdrops?> { null }

val LocalInsideGlass = staticCompositionLocalOf { false }

@Stable
class GlassStage(val view: View?) {
    private val overlays = mutableStateListOf<GlassBackdrops>()

    val overlay: GlassBackdrops? get() = overlays.lastOrNull()

    fun add(backdrops: GlassBackdrops) {
        overlays.add(backdrops)
    }

    fun remove(backdrops: GlassBackdrops) {
        overlays.remove(backdrops)
    }
}

val LocalGlassStage = staticCompositionLocalOf { GlassStage(null) }

val GlassBarShape = RoundedCornerShape(0.dp)

@Composable
fun RegisterGlassOverlay(backdrops: GlassBackdrops?) {
    val stage = LocalGlassStage.current
    val view = LocalView.current
    DisposableEffect(stage, view, backdrops) {
        val shown = backdrops.takeIf { stage.view === view }
        if (shown != null) stage.add(shown)
        onDispose { if (shown != null) stage.remove(shown) }
    }
}

@Composable
@ReadOnlyComposable
fun insideGlass(color: Color): Color = if (LocalInsideGlass.current) color.copy(alpha = color.alpha * NESTED_ALPHA) else color

@Composable
fun GlassPanel(
    surface: GlassSurface,
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    elevation: Dp = 0.dp,
    castShadow: Boolean = true,
    backing: Color = LocalClintColors.current.background,
    content: @Composable () -> Unit
) {
    val nested = LocalInsideGlass.current
    val style = if (nested) null else glassStyleFor(surface)
    Surface(
        shape = shape,
        color = if (style == null) insideGlass(color) else Color.Transparent,
        contentColor = contentColorFor(color),
        border = border.takeIf { style == null },
        shadowElevation = if (style == null && !nested) elevation else 0.dp,
        modifier = if (style == null) modifier else modifier.glassPanel(style, shape, color, castShadow, backing)
    ) {
        CompositionLocalProvider(LocalInsideGlass provides (nested || style != null), content = content)
    }
}

@Composable
fun GlassDialogPanel(shape: Shape, color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    GlassPanel(GlassSurface.DIALOGS, shape, color, modifier, castShadow = false, backing = Color.Transparent, content = content)
}

@Composable
fun GlassCard(
    surface: GlassSurface,
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassPanel(surface, shape, color, modifier, elevation = elevation, backing = Color.Transparent) {
        Column(content = content)
    }
}

@Composable
fun Modifier.glassCard(surface: GlassSurface, shape: Shape, color: Color): Modifier {
    val style = if (LocalInsideGlass.current) null else glassStyleFor(surface)
    return if (style == null) background(insideGlass(color), shape).clip(shape) else glassPanel(style, shape, color)
}

@Composable
fun Modifier.glassSelection(surface: GlassSurface, selected: Boolean): Modifier {
    if (glassStyleFor(surface) == null) return this
    val alpha by animateFloatAsState(if (selected) SELECTED_ALPHA else 0f, label = "glassSelection")
    val color = LocalClintColors.current.primary
    return drawBehind { if (alpha > 0f) drawRect(color, alpha = alpha) }
}

@Composable
fun Modifier.liftedCard(surface: GlassSurface, shape: Shape, elevation: Dp = 0.dp): Modifier {
    val style = glassStyleFor(surface) ?: return shadow(elevation, shape)
    return if (style.live) this else background(LocalClintColors.current.background, shape)
}

@Composable
fun Modifier.glassPanel(
    style: GlassStyle,
    shape: Shape,
    tint: Color,
    castShadow: Boolean = true,
    backing: Color = Color.Transparent,
    foreground: Color? = null
): Modifier {
    val backdrops = LocalGlassBackdrops.current?.takeIf { style.live }
    val needsBlur = backdrops?.needsBlur == true
    val bounds = remember { mutableStateOf(Rect.Zero) }
    val strength = rememberTintStrength(style, tint, foreground, backdrops, bounds)
    val shapeBlock = remember(shape) { { shape } }
    val effects: BackdropEffectScope.() -> Unit = remember(style, needsBlur) {
        {
            if (style.live) {
                if (style.glossy) vibrancy()
                if (needsBlur && style.blur > 0.dp) blur(style.blur.toPx())
                if (style.lens) refract(style)
            }
        }
    }
    val highlight: () -> Highlight? = remember(style) {
        {
            if (style.highlight <= 0f) {
                null
            } else {
                Highlight(
                    width = HighlightWidth,
                    alpha = style.highlight,
                    style = if (style.glossy) HighlightStyle.Default() else HighlightStyle.Plain()
                )
            }
        }
    }
    val shadow: (() -> Shadow?)? = remember(style, castShadow) {
        if (!castShadow || style.shadow <= 0f || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            null
        } else {
            { Shadow(radius = ShadowRadius, color = ShadowColor, alpha = style.shadow) }
        }
    }
    val surface: DrawScope.() -> Unit = remember(tint, strength, backing, backdrops) {
        {
            if (backdrops == null) drawRect(backing)
            drawRect(tint, alpha = strength())
        }
    }
    val tracked = if (backdrops?.tones == null) this else onGloballyPositioned { bounds.value = Rect(it.positionOnScreen(), it.size.toSize()) }
    return tracked.drawBackdrop(
        backdrop = backdrops?.source ?: emptyBackdrop(),
        shape = shapeBlock,
        effects = effects,
        highlight = highlight,
        shadow = shadow,
        onDrawSurface = surface
    )
}

@Composable
private fun rememberTintStrength(
    style: GlassStyle,
    tint: Color,
    foreground: Color?,
    backdrops: GlassBackdrops?,
    bounds: State<Rect>
): () -> Float {
    val floor = style.tintAlpha(sampling = backdrops != null)
    val tones = backdrops?.tones ?: return remember(floor) { { floor } }
    val colors = LocalClintColors.current
    val demands = remember(colors, tint, foreground) { readingDemands(colors, tint, foreground) }
    val strength = remember { Animatable(1f) }
    LaunchedEffect(tones, demands, tint, floor) {
        snapshotFlow { tones.at(bounds.value)?.let { readableTint(demands, tint, floor, it) } ?: 1f }
            .collectLatest { strength.animateTo(it, tween(TINT_SETTLE_MS)) }
    }
    return remember(strength) { { strength.value } }
}

private fun BackdropEffectScope.refract(style: GlassStyle) {
    if (shape !is CornerBasedShape) return
    val maxHeight = size.minDimension / 2f
    if (maxHeight <= 0f) return
    val height = lerp(LensMinHeight.toPx(), LensMaxHeight.toPx(), style.refraction).coerceAtMost(maxHeight)
    val amount = lerp(LensMinAmount.toPx(), LensMaxAmount.toPx(), style.refraction)
    lens(height, amount, depthEffect = style.depth, chromaticAberration = style.fringe)
}

private const val NESTED_ALPHA = 0.5f
private const val SELECTED_ALPHA = 0.22f
private const val TINT_SETTLE_MS = 250
private val HighlightWidth = 1.dp
private val ShadowRadius = 18.dp
private val ShadowColor = Color.Black.copy(alpha = 0.3f)
private val LensMinHeight = 8.dp
private val LensMaxHeight = 28.dp
private val LensMinAmount = 12.dp
private val LensMaxAmount = 64.dp
