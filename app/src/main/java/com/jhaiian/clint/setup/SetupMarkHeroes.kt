package com.jhaiian.clint.setup

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private fun DrawScope.drawClintMark(
    center: Offset,
    radius: Float,
    color: Color,
    circle: Float = 1f,
    axis: Float = 1f,
    equator: Float = 1f,
    meridians: Float = 1f,
    pointer: Float = 1f,
    chevron: Float = 1f,
    spin: Float = 0f
) {
    val u = radius / 22f
    if (circle > 0f) {
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * circle,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 3.8f * u, cap = StrokeCap.Round)
        )
    }
    if (equator > 0f) {
        drawLine(color, Offset(center.x - radius * equator, center.y), Offset(center.x + radius * equator, center.y), 2.7f * u, StrokeCap.Round)
    }
    if (meridians > 0f) {
        for (k in 0 until 3) {
            val raw = spin * TAU + k * TAU / 3f + PI.toFloat() / 5f
            val lambda = ((raw + PI.toFloat()) % TAU + TAU) % TAU - PI.toFloat()
            val facing = cos(lambda)
            if (facing <= 0f) continue
            val offset = 2f * radius * sin(lambda)
            val path = Path().apply {
                moveTo(center.x, center.y - radius)
                quadraticTo(center.x + offset, center.y, center.x, center.y + radius)
            }
            drawPath(path, color.copy(alpha = color.alpha * meridians * facing.pow(0.6f)), style = Stroke(width = 2.7f * u, cap = StrokeCap.Round))
        }
    }
    if (axis > 0f) {
        drawLine(color, Offset(center.x, center.y - 22f * u * axis), Offset(center.x, center.y + 26f * u * axis), 2.7f * u, StrokeCap.Round)
    }
    if (pointer > 0f) {
        scale(pointer, Offset(center.x, center.y - 24f * u)) {
            val tri = Path().apply {
                moveTo(center.x, center.y - 32f * u)
                lineTo(center.x - 9f * u, center.y - 22f * u)
                lineTo(center.x + 9f * u, center.y - 22f * u)
                close()
            }
            drawPath(tri, color)
        }
    }
    if (chevron > 0f) {
        val path = Path().apply {
            moveTo(center.x - 4f * u, center.y + 26f * u)
            lineTo(center.x, center.y + 30f * u)
            lineTo(center.x + 4f * u, center.y + 26f * u)
        }
        val measure = PathMeasure()
        measure.setPath(path, false)
        val segment = Path()
        measure.getSegment(0f, measure.length * chevron.coerceIn(0f, 1f), segment, true)
        drawPath(segment, color, style = Stroke(width = 2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ClintMarkHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val parts = rememberEntrances(8)
    val spin = rememberLoopClock(14000, "mark_spin")
    val pulse = rememberLoopClock(3200, "mark_pulse")
    val orbit = rememberLoopClock(9000, "mark_orbit")
    val float = rememberLoopClock(5200, "mark_float")
    LaunchedEffect(Unit) {
        if (parts.all { it.value >= 1f }) return@LaunchedEffect
        launch { parts[0].animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 160f)) }
        launch { parts[1].animateTo(1f, tween(760, easing = FastOutSlowInEasing)) }
        launch { delay(360); parts[2].animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
        launch { delay(520); parts[3].animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        launch { delay(660); parts[4].animateTo(1f, tween(520)) }
        launch { delay(820); parts[5].animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 320f)) }
        launch { delay(940); parts[6].animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { delay(1040); parts[7].animateTo(1f, tween(640, easing = LinearOutSlowInEasing)) }
    }
    val primary = colors.primary
    Canvas(modifier) {
        val radius = size.minDimension * 0.24f
        val bob = sin(float.value * TAU) * radius * 0.05f
        val c = Offset(center.x, center.y + radius * 0.12f + bob)
        val glow = parts[0].value
        val orbitIn = parts[7].value
        drawCircle(primary.copy(alpha = 0.10f), radius * 1.6f * glow, c)
        drawCircle(primary.copy(alpha = 0.06f), radius * 2.1f * glow, c)
        for (i in 0 until 2) {
            val p = (pulse.value + i * 0.5f) % 1f
            val alpha = (1f - p) * 0.35f * orbitIn
            if (alpha > 0f) drawCircle(primary.copy(alpha = alpha), radius * (1.1f + 0.9f * p), c, style = Stroke(1.5.dp.toPx()))
        }
        val rx = radius * 1.62f
        val ry = radius * 0.46f
        val tilt = -18f
        val satellites = List(2) { i -> orbit.value * TAU + i * PI.toFloat() }
        fun satellite(angle: Float, front: Boolean) {
            val behind = sin(angle) < 0f
            if (behind == front) return
            val x = cos(angle) * rx
            val y = sin(angle) * ry
            rotate(tilt, c) {
                drawCircle(primary.copy(alpha = orbitIn * if (front) 1f else 0.45f), radius * (if (front) 0.11f else 0.08f), Offset(c.x + x, c.y + y))
            }
        }
        if (orbitIn > 0f) {
            rotate(tilt, c) {
                drawOval(
                    color = primary.copy(alpha = 0.22f * orbitIn),
                    topLeft = Offset(c.x - rx, c.y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())))
                )
            }
            satellites.forEach { satellite(it, front = false) }
        }
        drawClintMark(
            center = c,
            radius = radius,
            color = primary,
            circle = parts[1].value,
            axis = parts[2].value,
            equator = parts[3].value,
            meridians = parts[4].value,
            pointer = parts[5].value,
            chevron = parts[6].value,
            spin = spin.value
        )
        if (orbitIn > 0f) satellites.forEach { satellite(it, front = true) }
    }
}

@Composable
internal fun ClintMarkSmall(modifier: Modifier = Modifier, color: Color = LocalClintColors.current.primary) {
    val spin = rememberLoopClock(14000, "mark_small_spin")
    Canvas(modifier) {
        val radius = size.minDimension / 2f * (22f / 32f)
        drawClintMark(center = Offset(center.x, center.y + radius * 0.06f), radius = radius, color = color, spin = spin.value)
    }
}

@Composable
internal fun FloatingIconsHero(icon: ImageVector, satellites: List<ImageVector>, modifier: Modifier = Modifier, inward: Boolean = true) {
    val colors = LocalClintColors.current
    val clock = rememberLoopClock(6400, "floating_icons")
    val ring = rememberLoopClock(2600, "floating_ring")
    val pop = rememberEntrances(1)[0]
    LaunchedEffect(Unit) { if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 180f)) }
    val primary = colors.primary
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val tile = (minOf(maxWidth, maxHeight) * 0.34f).coerceIn(72.dp, 150.dp)
        satellites.forEachIndexed { index, vector ->
            val angle = index * TAU / satellites.size - PI.toFloat() / 2f
            Icon(
                imageVector = vector,
                contentDescription = null,
                tint = if (index % 2 == 0) colors.primary else colors.secondaryText,
                modifier = Modifier
                    .size(tile * 0.26f)
                    .graphicsLayer {
                        val p = (clock.value + index.toFloat() / satellites.size) % 1f
                        val travel = if (inward) 1f - p else p
                        val distance = tile.toPx() * (0.62f + 0.95f * travel)
                        val swirl = angle + (if (inward) p else -p) * 0.9f
                        translationX = cos(swirl) * distance
                        translationY = sin(swirl) * distance
                        alpha = sin(p * PI.toFloat()).coerceAtLeast(0f).pow(0.8f) * pop.value.coerceIn(0f, 1f)
                        val s = if (inward) 1.1f - 0.45f * p else 0.7f + 0.4f * p
                        scaleX = s
                        scaleY = s
                    }
            )
        }
        Box(
            Modifier
                .size(tile * 1.28f)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                    rotationZ = ring.value * 360f
                }
                .drawBehind {
                    drawArc(
                        color = primary.copy(alpha = 0.55f),
                        startAngle = 0f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = primary.copy(alpha = 0.25f),
                        startAngle = 180f,
                        sweepAngle = 70f,
                        useCenter = false,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(tile)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .clip(RoundedCornerShape(tile * 0.3f))
                .background(colors.primary)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(tile * 0.48f)
            )
        }
    }
}

internal val RestoreSatellites = listOf(
    Icons.Outlined.Bookmark,
    Icons.Outlined.History,
    Icons.Outlined.Tab,
    Icons.Outlined.Password,
    Icons.Outlined.Download,
    Icons.Outlined.Settings
)
