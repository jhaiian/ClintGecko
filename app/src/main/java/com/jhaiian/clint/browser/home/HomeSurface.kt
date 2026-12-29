package com.jhaiian.clint.browser.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.jhaiian.clint.ui.glass.GlassBackdrops
import com.jhaiian.clint.ui.glass.GlassGlow
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.GlassTones
import com.jhaiian.clint.ui.glass.LocalGlassBackdrops
import com.jhaiian.clint.ui.glass.LocalGlassStyle
import com.jhaiian.clint.ui.glass.ToneGrid
import com.jhaiian.clint.ui.glass.ToneRange
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.glass.glassStyleFor
import com.jhaiian.clint.ui.theme.ClintColors
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Stable
internal class HomeGlass(val scene: LayerBackdrop) : GlassTones {
    val backdrops = GlassBackdrops(scene, tones = this)
    val behindPage = GlassBackdrops(scene, tones = GlassTones { bounds -> at(bounds)?.plus(BlurredIconTones) })

    var tones: GlassTones? by mutableStateOf(null)

    override fun at(bounds: Rect): ToneRange? = tones?.at(bounds)
}

@Composable
internal fun rememberHomeGlass(): HomeGlass {
    val scene = rememberLayerBackdrop()
    return remember(scene) { HomeGlass(scene) }
}

@Composable
internal fun Modifier.homeCard(shape: Shape, share: Float = 1f): Modifier {
    val color = LocalClintColors.current.cardBackground
    return glassCard(GlassSurface.HOMEPAGE, shape, color.copy(alpha = LocalHomeCardAlpha.current * share))
}

@Composable
internal fun HomeSurface(
    layout: HomepageLayout,
    design: String,
    image: ImageBitmap?,
    modifier: Modifier = Modifier,
    glass: HomeGlass? = null,
    imageAlpha: () -> Float = { 1f },
    scroll: (() -> Int)? = null,
    content: @Composable () -> Unit
) {
    val live = LocalGlassStyle.current?.live == true
    val cardGlass = glassStyleFor(GlassSurface.HOMEPAGE)
    val background = rememberLayerBackdrop()
    var area by remember { mutableStateOf(Rect.Zero) }
    val tones = rememberHomeTones(layout, design, image, live) { area }
    val cards = remember(background, design, tones) {
        GlassBackdrops(
            source = background,
            needsBlur = design == HOMEPAGE_DESIGN_IMAGE,
            tones = tones.takeIf { design != HOMEPAGE_DESIGN_PLAIN && design != HOMEPAGE_DESIGN_GRADIENT }
        )
    }
    val solidity = if (design == HOMEPAGE_DESIGN_IMAGE && cardGlass == null) SOLID_CARD_ON_IMAGE else 1f
    val tileStyle = HomeTileStyle(layout.tileShape, layout.tileScale / 100f, layout.showTileLabels, layout.folderStyle == HOMEPAGE_FOLDER_PLAIN)
    if (glass != null) SideEffect { glass.tones = tones }
    Box(if (live) modifier.onGloballyPositioned { area = Rect(it.positionOnScreen(), it.size.toSize()) } else modifier) {
        HomeBackground(layout, design, image, imageAlpha, scroll, if (live) Modifier.layerBackdrop(background) else Modifier)
        CompositionLocalProvider(
            LocalHomeCardAlpha provides solidity * layout.cardOpacity / 100f,
            LocalHomeCardCorner provides layout.cardCorner.dp,
            LocalHomeTileStyle provides tileStyle,
            LocalGlassBackdrops provides cards.takeIf { live },
            content = content
        )
    }
}

@Composable
private fun HomeBackground(
    layout: HomepageLayout,
    design: String,
    image: ImageBitmap?,
    imageAlpha: () -> Float,
    scroll: (() -> Int)?,
    modifier: Modifier
) {
    val colors = LocalClintColors.current
    Box(
        modifier
            .fillMaxSize()
            .background(colors.background)
            .homeDesign(layout, design, colors)
            .clipToBounds()
    ) {
        if (design == HOMEPAGE_DESIGN_PLAIN) GlassGlow()
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = imageAlpha()
                        if (layout.imageParallax && scroll != null) {
                            scaleX = 1.15f
                            scaleY = 1.15f
                            translationY = -(scroll() * 0.15f).coerceAtMost(size.height * 0.07f)
                        }
                    }
            )
            if (layout.hasImageScrim) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = imageAlpha() }
                        .background(Brush.verticalGradient(listOf(layout.imageScrim(colors, 0f), layout.imageScrim(colors, 1f))))
                )
            }
        }
    }
}

private fun Modifier.homeDesign(layout: HomepageLayout, design: String, colors: ClintColors): Modifier = when (design) {
    HOMEPAGE_DESIGN_GRADIENT -> {
        val tint = colors.primary.copy(alpha = if (colors.isLight) 0.10f else 0.18f)
        background(Brush.verticalGradient(listOf(tint, Color.Transparent)))
    }
    HOMEPAGE_DESIGN_SOLID -> background(layout.solidColor(colors))
    HOMEPAGE_DESIGN_CUSTOM_GRADIENT -> drawBehind {
        val radians = Math.toRadians(layout.gradientAngle.toDouble())
        val dx = sin(radians).toFloat()
        val dy = cos(radians).toFloat()
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawRect(
            Brush.linearGradient(
                listOf(layout.gradientStartColor(colors), layout.gradientEndColor(colors)),
                start = Offset(center.x - dx * half, center.y - dy * half),
                end = Offset(center.x + dx * half, center.y + dy * half)
            )
        )
    }
    else -> this
}

private val HomepageLayout.hasImageScrim: Boolean get() = !fullBrightness && imageDim > 0

private fun HomepageLayout.imageScrim(colors: ClintColors, fraction: Float): Color {
    if (!hasImageScrim) return Color.Transparent
    val top = if (colors.isLight) 0.60f else 0.55f
    val bottom = if (colors.isLight) 0.84f else 0.80f
    return colors.background.copy(alpha = lerp(top, bottom, fraction) * imageDim / 100f)
}

@Composable
private fun rememberHomeTones(
    layout: HomepageLayout,
    design: String,
    image: ImageBitmap?,
    live: Boolean,
    area: () -> Rect
): GlassTones {
    val colors = LocalClintColors.current
    val grid by produceState<ToneGrid?>(null, image, live) {
        value = image?.takeIf { live }?.let { withContext(Dispatchers.Default) { ToneGrid(it.asAndroidBitmap()) } }
    }
    return remember(layout, design, colors, image, grid) {
        when {
            image != null -> PictureTones(grid, Size(image.width.toFloat(), image.height.toFloat()), { layout.imageScrim(colors, it) }, area)
            design == HOMEPAGE_DESIGN_SOLID -> flatTones(colors, listOf(layout.solidColor(colors)))
            design == HOMEPAGE_DESIGN_CUSTOM_GRADIENT -> flatTones(colors, listOf(layout.gradientStartColor(colors), layout.gradientEndColor(colors)))
            else -> flatTones(colors, listOf(colors.background))
        }
    }
}

private fun flatTones(colors: ClintColors, shown: List<Color>): GlassTones {
    val range = shown.map { it.compositeOver(colors.background) }.map { ToneRange(it, it) }.reduce(ToneRange::plus)
    return GlassTones { range }
}

private class PictureTones(
    private val grid: ToneGrid?,
    private val picture: Size,
    private val scrim: (Float) -> Color,
    private val area: () -> Rect
) : GlassTones {
    override fun at(bounds: Rect): ToneRange? {
        val box = area()
        if (grid == null || box.isEmpty) return null
        val zoom = maxOf(box.width / picture.width, box.height / picture.height)
        val width = picture.width * zoom
        val height = picture.height * zoom
        val left = box.center.x - width / 2f
        val top = box.center.y - height / 2f
        val place = Rect(
            (bounds.left - left) / width,
            (bounds.top - top) / height,
            (bounds.right - left) / width,
            (bounds.bottom - top) / height
        )
        val range = grid.range(place) ?: return null
        val veil = scrim(((bounds.center.y - box.top) / box.height).coerceIn(0f, 1f))
        return ToneRange(veil.compositeOver(range.lightest), veil.compositeOver(range.darkest))
    }
}

private const val SOLID_CARD_ON_IMAGE = 0.86f
private val BlurredIconTones = Color(0xFF8C8C8C).let { ToneRange(it, it) }
