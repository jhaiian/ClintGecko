package com.jhaiian.clint.setup

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.rememberClintFavicon
import com.jhaiian.clint.ui.theme.LocalClintColors
import java.text.BreakIterator
import androidx.compose.ui.geometry.RoundRect

@Composable
internal fun BrowserPreviewHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val loading = rememberLoopClock(3600, "preview_loading")
    val shimmer = rememberLoopClock(2400, "preview_shimmer")
    val pop = rememberEntrances(1)[0]
    LaunchedEffect(Unit) { if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 160f)) }
    val primary = colors.primary
    val line = colors.onSurface.copy(alpha = 0.12f)
    FittedBox(270.dp, 300.dp, modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val v = pop.value
                    scaleX = 0.9f + 0.1f * v
                    scaleY = 0.9f + 0.1f * v
                    alpha = v.coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(28.dp))
                .background(colors.cardBackground)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceVariant)
                        .padding(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.Lock, null, tint = primary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    SkeletonLine(0.7f, line, shimmer.value)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(22.dp)
                        .border(2.dp, colors.secondaryText, RoundedCornerShape(6.dp))
                )
                Icon(Icons.Outlined.MoreVert, null, tint = colors.secondaryText, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        val t = loading.value
                        val w = size.width * ease(window(t, 0f, 0.7f))
                        val fade = 1f - window(t, 0.75f, 0.95f)
                        drawRoundRect(primary.copy(alpha = fade), size = Size(w, size.height), cornerRadius = CornerRadius(size.height / 2f))
                    }
            )
            Spacer(Modifier.height(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2.1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(primary.copy(alpha = 0.16f))
            ) {
                ClintMarkSmall(Modifier.fillMaxSize(0.62f))
            }
            Spacer(Modifier.height(12.dp))
            SkeletonLine(0.85f, colors.onSurface.copy(alpha = 0.2f), shimmer.value, height = 10.dp)
            Spacer(Modifier.height(8.dp))
            SkeletonLine(1f, line, shimmer.value)
            Spacer(Modifier.height(6.dp))
            SkeletonLine(0.6f, line, shimmer.value)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                repeat(2) { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (i == 0) primary.copy(alpha = 0.22f) else colors.surfaceVariant)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = colors.secondaryText.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(primary)
                ) {
                    Icon(Icons.Outlined.Home, null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                }
                Icon(Icons.Outlined.Tab, null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                Icon(Icons.Outlined.Settings, null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun LayoutPreviewHero(addressBarPosition: String, menuStyle: String, hideOnScroll: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val clock = rememberLoopClock(7600, "layout_clock")
    val pop = rememberEntrances(1)[0]
    LaunchedEffect(Unit) { if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 170f)) }
    val springSpec = spring<Float>(dampingRatio = 0.72f, stiffness = 260f)
    val topVisible by animateFloatAsState(if (addressBarPosition != "bottom") 1f else 0f, springSpec, label = "layout_top")
    val bottomAddress by animateFloatAsState(if (addressBarPosition == "bottom") 1f else 0f, springSpec, label = "layout_bottom")
    val bottomNav by animateFloatAsState(if (addressBarPosition == "split") 1f else 0f, springSpec, label = "layout_nav")
    val hideFactor by animateFloatAsState(if (hideOnScroll) 1f else 0f, tween(420), label = "layout_hide")
    val sheet by animateFloatAsState(if (menuStyle == "bottom_sheet") 1f else 0f, tween(360), label = "layout_sheet")
    val background = colors.background
    val bar = colors.cardBackground
    val pill = colors.surfaceVariant
    val line = colors.onSurface.copy(alpha = 0.12f)
    val primary = colors.primary
    val frame = colors.divider
    val popup = colors.popupBackground
    val secondary = colors.secondaryText
    FittedBox(180.dp, 330.dp, modifier, fill = 0.92f) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val v = pop.value
                    alpha = v.coerceIn(0f, 1f)
                    translationY = (1f - v) * 40.dp.toPx()
                }
        ) {
            val dp = 1.dp.toPx()
            val w = size.width
            val h = size.height
            val corner = 30f * dp
            drawRoundRect(frame, size = size, cornerRadius = CornerRadius(corner))
            val inset = 5f * dp
            val sw = w - inset * 2f
            val sh = h - inset * 2f
            val t = clock.value
            val scroll = ease(window(t, 0.02f, 0.30f)) - ease(window(t, 0.38f, 0.62f))
            val hide = scroll * hideFactor
            val menuT = ease(window(t, 0.70f, 0.78f)) - ease(window(t, 0.88f, 0.96f))
            translate(inset, inset) {
                val screenPath = Path().apply {
                    addRoundRect(RoundRect(0f, 0f, sw, sh, CornerRadius(corner - inset)))
                }
                clipPath(screenPath) {
                    drawRect(background, size = Size(sw, sh))
                    val statusH = 18f * dp
                    val barH = 34f * dp
                    val topSpace = statusH + barH * topVisible * (1f - hide)
                    val contentShift = -scroll * 160f * dp
                    clipRect(0f, statusH, sw, sh) {
                        var y = topSpace + 10f * dp + contentShift
                        val pad = 12f * dp
                        repeat(4) { block ->
                            drawRoundRect(
                                if (block % 2 == 0) primary.copy(alpha = 0.16f) else pill,
                                topLeft = Offset(pad, y),
                                size = Size(sw - pad * 2f, 78f * dp),
                                cornerRadius = CornerRadius(14f * dp)
                            )
                            y += 88f * dp
                            listOf(0.8f, 1f, 0.55f).forEach { f ->
                                drawRoundRect(line, topLeft = Offset(pad, y), size = Size((sw - pad * 2f) * f, 7f * dp), cornerRadius = CornerRadius(4f * dp))
                                y += 13f * dp
                            }
                            y += 10f * dp
                        }
                    }
                    fun addressBar(top: Float, alpha: Float) {
                        if (alpha <= 0f) return
                        drawRect(bar.copy(alpha = bar.alpha * alpha), topLeft = Offset(0f, top), size = Size(sw, barH))
                        val pillH = 24f * dp
                        val pillTop = top + (barH - pillH) / 2f
                        drawRoundRect(pill.copy(alpha = pill.alpha * alpha), topLeft = Offset(10f * dp, pillTop), size = Size(sw - 44f * dp, pillH), cornerRadius = CornerRadius(pillH / 2f))
                        drawCircle(primary.copy(alpha = alpha), 4f * dp, Offset(22f * dp, pillTop + pillH / 2f))
                        drawRoundRect(line.copy(alpha = line.alpha * alpha), topLeft = Offset(32f * dp, pillTop + pillH / 2f - 3f * dp), size = Size(sw * 0.38f, 6f * dp), cornerRadius = CornerRadius(3f * dp))
                        for (d in 0 until 3) {
                            drawCircle(secondary.copy(alpha = alpha), 1.8f * dp, Offset(sw - 18f * dp, pillTop + pillH / 2f + (d - 1) * 5f * dp))
                        }
                    }
                    val topBarY = statusH - barH * (1f - topVisible) - barH * hide
                    addressBar(topBarY, topVisible)
                    val bottomBarY = sh - barH + barH * (1f - bottomAddress) + barH * hide
                    addressBar(bottomBarY, bottomAddress)
                    if (bottomNav > 0f) {
                        val navY = sh - barH * bottomNav + barH * hide
                        drawRect(bar, topLeft = Offset(0f, navY), size = Size(sw, barH))
                        for (i in 0 until 4) {
                            val cx = sw * (i + 0.5f) / 4f
                            drawCircle(if (i == 0) primary else secondary.copy(alpha = 0.6f), 5f * dp, Offset(cx, navY + barH / 2f))
                        }
                    }
                    drawRect(background, size = Size(sw, statusH))
                    drawRoundRect(secondary.copy(alpha = 0.5f), topLeft = Offset(14f * dp, 6f * dp), size = Size(22f * dp, 6f * dp), cornerRadius = CornerRadius(3f * dp))
                    drawRoundRect(secondary.copy(alpha = 0.5f), topLeft = Offset(sw - 36f * dp, 6f * dp), size = Size(22f * dp, 6f * dp), cornerRadius = CornerRadius(3f * dp))
                    if (menuT > 0f) {
                        val popupAlpha = (1f - sheet) * menuT
                        if (popupAlpha > 0f) {
                            val atTop = addressBarPosition != "bottom"
                            val mw = sw * 0.56f
                            val mh = 120f * dp
                            val mx = sw - mw - 8f * dp
                            val my = if (atTop) statusH + barH + 4f * dp else sh - barH - mh - 4f * dp
                            val pivot = Offset(sw - 12f * dp, if (atTop) my else my + mh)
                            scale(0.6f + 0.4f * menuT, pivot) {
                                drawRoundRect(popup.copy(alpha = popupAlpha), topLeft = Offset(mx, my), size = Size(mw, mh), cornerRadius = CornerRadius(14f * dp))
                                drawRoundRect(frame.copy(alpha = frame.alpha * popupAlpha), topLeft = Offset(mx, my), size = Size(mw, mh), cornerRadius = CornerRadius(14f * dp), style = Stroke(1f * dp))
                                for (r in 0 until 5) {
                                    val ry = my + 14f * dp + r * 21f * dp
                                    drawCircle(primary.copy(alpha = popupAlpha), 4f * dp, Offset(mx + 14f * dp, ry + 3f * dp))
                                    drawRoundRect(line.copy(alpha = line.alpha * popupAlpha), topLeft = Offset(mx + 26f * dp, ry), size = Size(mw * (0.6f - (r % 2) * 0.15f), 6f * dp), cornerRadius = CornerRadius(3f * dp))
                                }
                            }
                        }
                        val sheetAlpha = sheet * menuT
                        if (sheetAlpha > 0f) {
                            drawRect(Color.Black.copy(alpha = 0.28f * sheetAlpha), size = Size(sw, sh))
                            val sheetH = sh * 0.42f
                            val top = sh - sheetH * menuT
                            drawRoundRect(popup, topLeft = Offset(0f, top), size = Size(sw, sheetH + 30f * dp), cornerRadius = CornerRadius(22f * dp))
                            drawRoundRect(secondary.copy(alpha = 0.5f), topLeft = Offset(sw / 2f - 16f * dp, top + 8f * dp), size = Size(32f * dp, 4f * dp), cornerRadius = CornerRadius(2f * dp))
                            for (row in 0 until 2) {
                                for (col in 0 until 4) {
                                    val cx = sw * (col + 0.5f) / 4f
                                    val cy = top + 40f * dp + row * 52f * dp
                                    drawCircle(if (row == 0 && col == 0) primary else pill, 13f * dp, Offset(cx, cy))
                                    drawRoundRect(line, topLeft = Offset(cx - 12f * dp, cy + 18f * dp), size = Size(24f * dp, 5f * dp), cornerRadius = CornerRadius(2.5f * dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun graphemeList(text: String): List<String> {
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val parts = ArrayList<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        parts.add(text.substring(start, end))
        start = end
        end = iterator.next()
    }
    return parts
}

@Composable
internal fun SearchHero(engineName: String, engineUrl: String, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val clock = rememberLoopClock(6400, "search_clock")
    val blink = rememberLoopClock(900, "search_blink")
    val pop = rememberEntrances(1)[0]
    LaunchedEffect(Unit) { if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 170f)) }
    val query = stringResource(R.string.setup_preview_search_query)
    val glyphs = remember(query) { graphemeList(query) }
    val typed by remember(glyphs) {
        derivedStateOf {
            val t = clock.value
            val shown = (glyphs.size * window(t, 0.05f, 0.38f)).toInt()
            val erase = (glyphs.size * window(t, 0.88f, 0.98f)).toInt()
            glyphs.take((shown - erase).coerceAtLeast(0)).joinToString("")
        }
    }
    val primary = colors.primary
    val initial = engineName.trim().take(1).uppercase()
    val favicon = rememberClintFavicon(engineUrl)
    FittedBox(300.dp, 250.dp, modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val v = pop.value
                    scaleX = 0.9f + 0.1f * v
                    scaleY = 0.9f + 0.1f * v
                    alpha = v.coerceIn(0f, 1f)
                },
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(CircleShape)
                    .background(colors.cardBackground)
                    .border(2.dp, primary, CircleShape)
                    .padding(start = 16.dp, end = 8.dp)
            ) {
                Icon(Icons.Outlined.Search, null, tint = primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = typed,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                    Box(
                        Modifier
                            .padding(start = 2.dp)
                            .width(2.dp)
                            .height(20.dp)
                            .graphicsLayer { alpha = if (blink.value < 0.5f) 1f else 0f }
                            .background(primary)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (favicon != null) colors.surfaceVariant else primary)
                ) {
                    if (favicon != null) {
                        Image(
                            bitmap = favicon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    } else {
                        Text(initial, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onPrimary)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.cardBackground)
                    .padding(vertical = 8.dp)
            ) {
                listOf(0.72f, 0.55f, 0.84f).forEachIndexed { i, fraction ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val v = ease(window(t, 0.22f + i * 0.06f, 0.34f + i * 0.06f)) * (1f - ease(window(t, 0.86f, 0.94f)))
                                alpha = v
                                translationX = (1f - v) * 24.dp.toPx()
                            }
                    ) {
                        Icon(Icons.Outlined.Search, null, tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier
                                .fillMaxWidth(fraction)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(if (i == 0) primary.copy(alpha = 0.5f) else colors.onSurface.copy(alpha = 0.14f))
                        )
                    }
                }
            }
        }
    }
}
