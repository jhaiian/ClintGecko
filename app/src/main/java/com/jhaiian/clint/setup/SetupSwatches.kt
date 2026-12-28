package com.jhaiian.clint.setup
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.getValue

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import com.jhaiian.clint.R
import com.jhaiian.clint.extensions.ExtensionPopupStyle

val AccelerateDecelerateEasing = Easing { fraction ->
    (cos((fraction + 1) * PI) / 2.0 + 0.5).toFloat()
}

private fun loopSpec(): InfiniteRepeatableSpec<Float> = infiniteRepeatable(
    animation = tween(durationMillis = 1100, easing = AccelerateDecelerateEasing),
    repeatMode = RepeatMode.Reverse
)

@Composable
fun AccentSwatch(bg: Color, surface: Color, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = 22.dp)
                .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                .background(surface)
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 6.dp, top = 6.dp, end = 14.dp, bottom = 24.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent)
        )
    }
}

private val PreviewWidth = 52.dp
private val PreviewHeight = 64.dp
private val BarHeight = 14.dp

@Composable
private fun BoxScope.ContentLinesStack(onSurface: Color, topPad: Dp, bottomPad: Dp) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(start = 6.dp, end = 6.dp, top = topPad, bottom = bottomPad),
        contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(3.dp).alpha(0.15f).background(onSurface))
            Box(Modifier.padding(top = 4.dp).width(22.dp).height(3.dp).alpha(0.15f).background(onSurface))
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(3.dp).alpha(0.15f).background(onSurface))
        }
    }
}

private fun Modifier.translateYByBarHeight(translationFraction: Float): Modifier =
    this.graphicsLayer { translationY = translationFraction * BarHeight.toPx() }

@Composable
private fun BoxScope.Pill(color: Color, atTop: Boolean, translationFraction: Float = 0f) {
    Box(
        Modifier
            .align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter)
            .padding(top = if (atTop) 4.dp else 0.dp, bottom = if (atTop) 0.dp else 4.dp)
            .translateYByBarHeight(translationFraction)
            .width(28.dp)
            .height(5.dp)
            .alpha(0.35f)
            .clip(RoundedCornerShape(3.dp))
            .background(color)
    )
}

@Composable
private fun BoxScope.NavDotsRow(onSurface: Color, translationFraction: Float = 0f) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(BarHeight)
            .translateYByBarHeight(translationFraction),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(4) { i ->
            Box(
                Modifier
                    .padding(end = if (i < 3) 3.dp else 0.dp)
                    .size(5.dp)
                    .alpha(0.25f)
                    .background(onSurface, RectangleShape)
            )
        }
    }
}

fun topBarColorFor(position: String, surface: Color, bg: Color) = if (position != "bottom") surface else bg
fun bottomBarColorFor(position: String, surface: Color, bg: Color) = if (position != "top") surface else bg

@Composable
fun AddressBarPreview(position: String, bg: Color, surface: Color, onSurface: Color) {
    Box(
        Modifier
            .size(PreviewWidth, PreviewHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
    ) {
        when (position) {
            "top" -> {
                Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.TopCenter).background(surface))
                Pill(onSurface, atTop = true)
                ContentLinesStack(onSurface, topPad = 20.dp, bottomPad = 8.dp)
            }
            "bottom" -> {
                ContentLinesStack(onSurface, topPad = 8.dp, bottomPad = 20.dp)
                Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.BottomCenter).background(surface))
                Pill(onSurface, atTop = false)
            }
            else -> {
                Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.TopCenter).background(surface))
                Pill(onSurface, atTop = true)
                ContentLinesStack(onSurface, topPad = 20.dp, bottomPad = 20.dp)
                Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.BottomCenter).background(surface))
                NavDotsRow(onSurface)
            }
        }
    }
}

@Composable
fun MenuStylePreview(
    variant: String,
    addressBarPosition: String,
    bg: Color,
    surface: Color,
    onSurface: Color,
    panelBg: Color
) {
    val topColor = topBarColorFor(addressBarPosition, surface, bg)
    val bottomColor = bottomBarColorFor(addressBarPosition, surface, bg)
    val bottomVisible = addressBarPosition != "top"
    val navDotsVisible = addressBarPosition == "split"
    val pillAtTop = addressBarPosition != "bottom"
    val cardAtTop = addressBarPosition != "bottom"

    Box(
        Modifier
            .size(PreviewWidth, PreviewHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
    ) {
        Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.TopCenter).background(topColor))
        Pill(onSurface, atTop = pillAtTop)

        if (variant == "popup") {
            ContentLinesStack(onSurface, topPad = 24.dp, bottomPad = 8.dp)
            Box(
                Modifier
                    .align(if (cardAtTop) Alignment.TopEnd else Alignment.BottomEnd)
                    .padding(
                        end = 2.dp,
                        top = if (cardAtTop) 14.dp else 0.dp,
                        bottom = if (cardAtTop) 0.dp else 14.dp
                    )
                    .size(28.dp, 30.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(panelBg)
            ) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 5.dp).width(18.dp).height(2.dp).alpha(0.20f).background(onSurface))
                Box(Modifier.align(Alignment.Center).width(14.dp).height(2.dp).alpha(0.20f).background(onSurface))
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).width(18.dp).height(2.dp).alpha(0.20f).background(onSurface))
            }
        } else {
            ContentLinesStack(onSurface, topPad = 24.dp, bottomPad = 34.dp)
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(panelBg)
            ) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 4.dp).width(10.dp).height(2.dp).alpha(0.30f).background(onSurface))
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.weight(1f).height(8.dp).alpha(0.12f).background(onSurface))
                    Box(Modifier.weight(1f).height(8.dp).alpha(0.12f).background(onSurface))
                }
            }
        }

        if (bottomVisible) {
            Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.BottomCenter).background(bottomColor))
        }
        if (navDotsVisible) NavDotsRow(onSurface)
    }
}

@Composable
fun ExtensionPopupStylePreview(
    style: ExtensionPopupStyle,
    addressBarPosition: String,
    bg: Color,
    surface: Color,
    onSurface: Color,
    panelBg: Color
) {
    Box(Modifier.clip(RoundedCornerShape(8.dp))) {
        AddressBarPreview(addressBarPosition, bg, surface, onSurface)
        when (style) {
            ExtensionPopupStyle.DIALOG ->
                PopupPreviewPanel(onSurface, panelBg, RoundedCornerShape(6.dp), Modifier.align(Alignment.Center).size(38.dp, 44.dp))
            ExtensionPopupStyle.BOTTOM_SHEET -> PopupPreviewPanel(
                onSurface, panelBg, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                Modifier.align(Alignment.BottomCenter).size(PreviewWidth, 48.dp)
            )
            ExtensionPopupStyle.FULL_SCREEN ->
                PopupPreviewPanel(onSurface, panelBg, RoundedCornerShape(8.dp), Modifier.size(PreviewWidth, PreviewHeight))
            ExtensionPopupStyle.COMPACT -> {
                val atBottom = addressBarPosition == "bottom"
                PopupPreviewPanel(
                    onSurface, panelBg, RoundedCornerShape(4.dp),
                    Modifier
                        .align(if (atBottom) Alignment.BottomEnd else Alignment.TopEnd)
                        .padding(end = 2.dp, top = if (atBottom) 0.dp else BarHeight, bottom = if (atBottom) BarHeight else 0.dp)
                        .size(30.dp, 32.dp)
                )
            }
        }
    }
}

@Composable
private fun PopupPreviewPanel(onSurface: Color, panelBg: Color, shape: Shape, modifier: Modifier) {
    Column(
        modifier
            .clip(shape)
            .background(panelBg)
            .border(1.dp, onSurface.copy(alpha = 0.15f), shape)
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(12.dp).height(3.dp).background(onSurface.copy(alpha = 0.35f)))
            Box(Modifier.size(3.dp).background(onSurface.copy(alpha = 0.35f), CircleShape))
        }
        repeat(2) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(onSurface.copy(alpha = 0.15f)))
        }
    }
}

fun navBarSlotTitleRes(position: String) =
    if (position == "bottom") R.string.nested_scroll_search_bar
    else R.string.nested_scroll_nav_bar

fun navBarSlotDescRes(position: String) =
    if (position == "bottom") R.string.nested_scroll_search_bar_desc
    else R.string.nested_scroll_nav_bar_desc

fun scrollCardVisible(kind: String, position: String): Boolean = when (kind) {
    "off" -> true
    "search_bar" -> position != "bottom"
    "navigation_bar" -> position != "top"
    "both" -> position == "split"
    else -> true
}

@Composable
fun ScrollHidePreview(
    kind: String,
    addressBarPosition: String,
    bg: Color,
    surface: Color,
    onSurface: Color,
    animate: Boolean
) {
    val topColor = topBarColorFor(addressBarPosition, surface, bg)
    val bottomColor = bottomBarColorFor(addressBarPosition, surface, bg)
    val pillAtTop = addressBarPosition != "bottom"
    val navDotsVisible = addressBarPosition == "split"

    val transition = rememberInfiniteTransition(label = "scrollHide")
    val f = if (animate) {
        transition.animateFloat(initialValue = 0f, targetValue = 1f, animationSpec = loopSpec(), label = "f").value
    } else 0f

    val topFraction = if (kind == "search_bar" || kind == "both") -f else 0f
    val bottomFraction = if (kind == "navigation_bar" || kind == "both") f else 0f
    val pillFraction = if (pillAtTop) topFraction else bottomFraction
    val dotsFraction = if (kind == "navigation_bar" || kind == "both") bottomFraction else 0f

    Box(
        Modifier
            .size(PreviewWidth, PreviewHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .align(Alignment.TopCenter)
                .translateYByBarHeight(topFraction)
                .background(topColor)
        )
        Pill(onSurface, atTop = pillAtTop, translationFraction = pillFraction)
        ContentLinesStack(onSurface, topPad = 20.dp, bottomPad = 20.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .align(Alignment.BottomCenter)
                .translateYByBarHeight(bottomFraction)
                .background(bottomColor)
        )
        if (navDotsVisible) NavDotsRow(onSurface, translationFraction = dotsFraction)
    }
}
