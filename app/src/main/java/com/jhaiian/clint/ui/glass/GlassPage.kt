package com.jhaiian.clint.ui.glass

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private val LocalGlassPageView = staticCompositionLocalOf<View?> { null }

@Composable
fun GlassPage(
    modifier: Modifier = Modifier.fillMaxSize(),
    color: Color = LocalClintColors.current.background,
    behind: GlassBackdrops? = null,
    content: @Composable () -> Unit
) {
    val style = LocalGlassStyle.current
    val view = LocalView.current
    val nested = style != null && LocalGlassPageView.current === view
    val scene = rememberLayerBackdrop()
    val own = remember(scene) { GlassBackdrops(scene, needsBlur = false) }
    val backdrops = if (nested) LocalGlassBackdrops.current else own.takeIf { style?.live == true }
    RegisterGlassOverlay(backdrops.takeIf { !nested })
    Surface(color = if (nested) Color.Transparent else color, contentColor = contentColorFor(color), modifier = modifier) {
        if (style != null && !nested) {
            Box(Modifier.fillMaxSize().then(if (style.live) Modifier.layerBackdrop(scene) else Modifier).background(color)) {
                if (behind == null) GlassGlow() else PageBehind(style, color, behind)
            }
        }
        CompositionLocalProvider(
            LocalGlassBackdrops provides backdrops,
            LocalGlassPageView provides view.takeIf { style != null },
            LocalInsideGlass provides false,
            content = content
        )
    }
}

@Composable
private fun PageBehind(style: GlassStyle, color: Color, behind: GlassBackdrops) {
    val pane = remember(style) { style.copy(highlight = 0f, shadow = 0f, refraction = 0f) }
    CompositionLocalProvider(LocalGlassBackdrops provides behind) {
        Spacer(Modifier.fillMaxSize().glassPanel(pane, GlassBarShape, color, foreground = LocalClintColors.current.secondaryText))
    }
}

@Composable
@ReadOnlyComposable
fun pageFill(color: Color): Color = if (LocalGlassStyle.current == null) color else Color.Transparent

@Composable
fun GlassGlow(modifier: Modifier = Modifier) {
    val strength = LocalGlassStyle.current?.ambient ?: 0f
    if (strength <= 0f) return
    val colors = LocalClintColors.current
    val alpha = (if (colors.isLight) GLOW_LIGHT_ALPHA else GLOW_DARK_ALPHA) * strength
    val first = colors.primary.copy(alpha = alpha)
    val second = colors.buttonBackground.copy(alpha = alpha * 0.85f)
    val third = lerp(colors.primary, colors.buttonBackground, 0.5f).copy(alpha = alpha * 0.7f)
    Spacer(
        modifier
            .fillMaxSize()
            .drawBehind {
                val span = size.maxDimension
                if (span <= 0f) return@drawBehind
                drawRect(Brush.radialGradient(listOf(first, Color.Transparent), Offset(size.width * 0.12f, size.height * 0.08f), span * 0.7f))
                drawRect(Brush.radialGradient(listOf(second, Color.Transparent), Offset(size.width * 0.96f, size.height * 0.5f), span * 0.6f))
                drawRect(Brush.radialGradient(listOf(third, Color.Transparent), Offset(size.width * 0.3f, size.height * 0.96f), span * 0.65f))
            }
    )
}

@Composable
fun GlassTopBarScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    tones: GlassTones? = null,
    floating: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable (topInset: Dp) -> Unit
) {
    GlassBarsScaffold(topBar, bottomBar = {}, modifier = modifier, tones = tones, floating = floating) { insets ->
        content(insets.calculateTopPadding())
    }
}

@Composable
fun GlassBarsScaffold(
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    tones: GlassTones? = null,
    floating: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable (insets: PaddingValues) -> Unit
) {
    val style = LocalGlassStyle.current
    val page = LocalGlassBackdrops.current
    val body = rememberLayerBackdrop()
    val backdrops = if (page == null) {
        null
    } else {
        val source = rememberCombinedBackdrop(page.source, body)
        remember(source, tones) { GlassBackdrops(source, tones = tones) }
    }
    val underlap = backdrops != null && style != null && GlassSurface.TOP_BARS in style.surfaces
    val recorded = underlap || (backdrops != null && style != null && GlassSurface.FLOATING_BARS in style.surfaces)
    RegisterGlassOverlay(backdrops)
    SubcomposeLayout(modifier) { constraints ->
        fun measureBar(slot: ScaffoldSlot, bar: @Composable () -> Unit) = subcompose(slot) {
            CompositionLocalProvider(LocalGlassBackdrops provides backdrops) {
                Column(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) { bar() }
            }
        }.map { it.measure(constraints.copy(minHeight = 0)) }

        val top = measureBar(ScaffoldSlot.TOP_BAR, topBar)
        val bottom = measureBar(ScaffoldSlot.BOTTOM_BAR, bottomBar)
        val topHeight = top.maxOfOrNull { it.height } ?: 0
        val bottomHeight = bottom.maxOfOrNull { it.height } ?: 0
        val insets = if (underlap) PaddingValues(top = topHeight.toDp(), bottom = bottomHeight.toDp()) else PaddingValues(0.dp)
        val bodyTop = if (underlap) 0 else topHeight
        val bodyBottom = if (underlap) constraints.maxHeight else constraints.maxHeight - bottomHeight
        val bodyHeight = (bodyBottom - bodyTop).coerceAtLeast(0)
        val bodyConstraints = constraints.copy(minHeight = bodyHeight, maxHeight = bodyHeight)
        val main = subcompose(ScaffoldSlot.BODY) {
            Box(
                Modifier
                    .fillMaxSize()
                    .semantics { isTraversalGroup = true }
                    .then(if (recorded) Modifier.layerBackdrop(body) else Modifier)
            ) {
                content(insets)
            }
        }.map { it.measure(bodyConstraints) }
        val over = if (floating == null) {
            emptyList()
        } else {
            subcompose(ScaffoldSlot.FLOATING) {
                CompositionLocalProvider(LocalGlassBackdrops provides backdrops) {
                    Box(Modifier.fillMaxSize(), content = floating)
                }
            }.map { it.measure(bodyConstraints) }
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            val barLayer = if (underlap) 1f else 0f
            top.forEach { it.place(0, 0, barLayer) }
            main.forEach { it.place(0, bodyTop) }
            bottom.forEach { it.place(0, constraints.maxHeight - bottomHeight, barLayer) }
            over.forEach { it.place(0, bodyTop) }
        }
    }
}

@Composable
fun GlassTopBar(color: Color, elevation: Dp = 0.dp, content: @Composable () -> Unit) {
    val grouped = LocalInsideGlass.current
    val style = if (grouped) null else glassStyleFor(GlassSurface.TOP_BARS)
    val solid = style == null && !grouped
    Surface(
        color = if (solid) color else Color.Transparent,
        contentColor = contentColorFor(color),
        shadowElevation = if (solid) elevation else 0.dp,
        modifier = if (style == null) Modifier.statusBarsPadding() else Modifier.glassPanel(style, GlassBarShape, color)
    ) {
        Box(if (style == null) Modifier else Modifier.statusBarsPadding(), propagateMinConstraints = true) {
            CompositionLocalProvider(LocalInsideGlass provides !solid, content = content)
        }
    }
}

@Composable
fun GlassBottomBar(color: Color, content: @Composable () -> Unit) {
    val style = glassStyleFor(GlassSurface.TOP_BARS)
    Surface(
        color = if (style == null) color else Color.Transparent,
        contentColor = contentColorFor(color),
        modifier = if (style == null) Modifier else Modifier.glassPanel(style, GlassBarShape, color)
    ) {
        Box(Modifier.navigationBarsPadding(), propagateMinConstraints = true) {
            CompositionLocalProvider(LocalInsideGlass provides (style != null), content = content)
        }
    }
}

@Composable
fun GlassTopBarGroup(color: Color, content: @Composable ColumnScope.() -> Unit) {
    val style = glassStyleFor(GlassSurface.TOP_BARS)
    Column(Modifier.fillMaxWidth().then(if (style == null) Modifier else Modifier.glassPanel(style, GlassBarShape, color))) {
        CompositionLocalProvider(LocalInsideGlass provides (style != null)) { content() }
    }
}

private enum class ScaffoldSlot { TOP_BAR, BODY, BOTTOM_BAR, FLOATING }

private const val GLOW_DARK_ALPHA = 0.35f
private const val GLOW_LIGHT_ALPHA = 0.27f
