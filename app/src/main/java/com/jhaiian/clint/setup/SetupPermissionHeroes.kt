package com.jhaiian.clint.setup

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Sms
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.geometry.Rect

@Composable
internal fun PrivacyHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val parts = rememberEntrances(2)
    val clock = rememberLoopClock(3000, "privacy_clock")
    val breathe = rememberLoopClock(4200, "privacy_breathe")
    LaunchedEffect(Unit) {
        if (parts.all { it.value >= 1f }) return@LaunchedEffect
        launch { parts[0].animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 190f)) }
        delay(320)
        parts[1].animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }
    val trackers = remember {
        List(8) { i ->
            val random = Random(i * 31 + 7)
            Triple(i * TAU / 8f + (random.nextFloat() - 0.5f) * 0.5f, random.nextFloat(), 0.8f + random.nextFloat() * 0.5f)
        }
    }
    val primary = colors.primary
    val onPrimary = colors.onPrimary
    val danger = colors.colorError
    Canvas(modifier) {
        val s = size.minDimension * 0.2f
        val c = center
        val shield = parts[0].value
        val check = parts[1].value
        val dp = 1.dp.toPx()
        drawCircle(primary.copy(alpha = 0.08f), s * 2.1f * shield, c)
        var hit = 0f
        trackers.forEach { (angle, offset, speed) ->
            val p = (clock.value * speed + offset) % 1f
            val dir = Offset(cos(angle), sin(angle))
            val far = s * 2.4f
            val near = s * 1.42f
            val approach = window(p, 0f, 0.55f)
            val bounce = window(p, 0.55f, 1f)
            val r = if (p < 0.55f) lerp(far, near, approach * approach) else lerp(near, near + s * 0.9f, LinearOutSlowInEasing.transform(bounce))
            val alpha = if (p < 0.55f) ease(window(p, 0f, 0.15f)) else 1f - bounce
            if (p in 0.55f..0.7f) hit = maxOf(hit, 1f - window(p, 0.55f, 0.7f))
            val pos = c + dir * r
            drawCircle(danger.copy(alpha = alpha * check), 4.2f * dp, pos)
            if (p > 0.55f) {
                drawCircle(danger.copy(alpha = (1f - bounce) * 0.4f * check), 4.2f * dp + bounce * 9f * dp, c + dir * near, style = Stroke(1.2f * dp))
            }
        }
        val ringScale = 1.42f + 0.04f * sin(breathe.value * TAU)
        drawCircle(primary.copy(alpha = (0.25f + 0.45f * hit) * check), s * ringScale, c, style = Stroke((1.5f + 1.5f * hit) * dp))
        scale(shield, c) {
            val path = Path().apply {
                moveTo(c.x, c.y - 1.15f * s)
                cubicTo(c.x + 0.35f * s, c.y - 0.92f * s, c.x + 0.7f * s, c.y - 0.85f * s, c.x + 1.0f * s, c.y - 0.82f * s)
                lineTo(c.x + 1.0f * s, c.y)
                cubicTo(c.x + 1.0f * s, c.y + 0.65f * s, c.x + 0.55f * s, c.y + 1.0f * s, c.x, c.y + 1.22f * s)
                cubicTo(c.x - 0.55f * s, c.y + 1.0f * s, c.x - 1.0f * s, c.y + 0.65f * s, c.x - 1.0f * s, c.y)
                lineTo(c.x - 1.0f * s, c.y - 0.82f * s)
                cubicTo(c.x - 0.7f * s, c.y - 0.85f * s, c.x - 0.35f * s, c.y - 0.92f * s, c.x, c.y - 1.15f * s)
                close()
            }
            drawPath(path, primary)
            if (check > 0f) {
                val tick = Path().apply {
                    moveTo(c.x - 0.42f * s, c.y + 0.02f * s)
                    lineTo(c.x - 0.1f * s, c.y + 0.34f * s)
                    lineTo(c.x + 0.46f * s, c.y - 0.3f * s)
                }
                val measure = PathMeasure()
                measure.setPath(tick, false)
                val segment = Path()
                measure.getSegment(0f, measure.length * check, segment, true)
                drawPath(segment, onPrimary, style = Stroke(0.16f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

private val PartSpeeds = listOf(1.25f, 1.05f, 1.4f, 1.15f)

@Composable
internal fun NotificationHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val progress = rememberLoopClock(7000, "notif_progress")
    val drop = rememberEntrances(1)[0]
    LaunchedEffect(Unit) {
        if (drop.value < 1f) {
            delay(150)
            drop.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 140f))
        }
    }
    val percent by remember { derivedStateOf { (PartSpeeds.sumOf { (progress.value * it).coerceIn(0f, 1f).toDouble() } / PartSpeeds.size * 100).toInt().coerceIn(0, 100) } }
    val primary = colors.primary
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val cardWidth = (maxWidth * 0.86f).coerceIn(220.dp, 360.dp)
        Column(
            modifier = Modifier
                .widthIn(max = cardWidth)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    val v = drop.value
                    translationY = (1f - v) * -size.height
                    alpha = v.coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(24.dp))
                .background(colors.cardBackground)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClintMarkSmall(Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText
                )
                Box(
                    Modifier
                        .padding(horizontal = 6.dp)
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(colors.secondaryText)
                )
                Text(
                    text = stringResource(R.string.downloads_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(primary.copy(alpha = 0.18f))
                ) {
                    Icon(Icons.Outlined.Movie, null, tint = primary, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setup_preview_download_name),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.setup_preview_download_progress, percent),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(primary)
                ) {
                    Icon(Icons.Outlined.Pause, null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(colors.divider)
                    .drawBehind {
                        val gap = 2.dp.toPx()
                        val segment = (size.width - gap * (PartSpeeds.size - 1)) / PartSpeeds.size
                        PartSpeeds.forEachIndexed { i, speed ->
                            val fill = (progress.value * speed).coerceIn(0f, 1f)
                            drawRoundRect(
                                primary,
                                topLeft = Offset(i * (segment + gap), 0f),
                                size = Size(segment * fill, size.height),
                                cornerRadius = CornerRadius(size.height / 2f)
                            )
                        }
                    }
            )
        }
    }
}

@Composable
internal fun DefaultBrowserHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val clock = rememberLoopClock(4800, "default_links")
    val pulse = rememberLoopClock(2400, "default_pulse")
    val pop = rememberEntrances(1)[0]
    LaunchedEffect(Unit) { if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 170f)) }
    val apps = listOf(
        Icons.Outlined.Email,
        Icons.AutoMirrored.Outlined.Chat,
        Icons.Outlined.QrCode2,
        Icons.AutoMirrored.Outlined.Article,
        Icons.Outlined.Forum,
        Icons.Outlined.Sms
    )
    val primary = colors.primary
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val tile = (minOf(maxWidth, maxHeight) * 0.3f).coerceIn(64.dp, 130.dp)
        val orbit = tile * 1.35f
        val bubble = tile * 0.5f
        Canvas(Modifier.fillMaxSize()) {
            val r = orbit.toPx()
            apps.indices.forEach { i ->
                val angle = i * TAU / apps.size - PI.toFloat() / 2f
                val end = center + Offset(cos(angle), sin(angle)) * r * pop.value
                drawLine(
                    primary.copy(alpha = 0.25f * pop.value),
                    center,
                    end,
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx()), -clock.value * 22.dp.toPx())
                )
            }
            val p = pulse.value
            drawCircle(primary.copy(alpha = (1f - p) * 0.3f * pop.value), tile.toPx() / 2f * (1f + 0.6f * p), center, style = Stroke(2.dp.toPx()))
        }
        apps.forEachIndexed { i, vector ->
            val angle = i * TAU / apps.size - PI.toFloat() / 2f
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(bubble)
                    .graphicsLayer {
                        val d = orbit.toPx() * pop.value
                        translationX = cos(angle) * d
                        translationY = sin(angle) * d
                        alpha = pop.value.coerceIn(0f, 1f)
                    }
                    .clip(CircleShape)
                    .background(colors.cardBackground)
            ) {
                Icon(vector, null, tint = colors.secondaryText, modifier = Modifier.size(bubble * 0.5f))
            }
        }
        apps.indices.forEach { i ->
            val angle = i * TAU / apps.size - PI.toFloat() / 2f
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(bubble * 0.62f)
                    .graphicsLayer {
                        val p = (clock.value + i.toFloat() / apps.size) % 1f
                        val travel = FastOutSlowInEasing.transform(p)
                        val d = orbit.toPx() * (1f - travel)
                        translationX = cos(angle) * d
                        translationY = sin(angle) * d
                        alpha = sin(p * PI.toFloat()).coerceAtLeast(0f) * pop.value.coerceIn(0f, 1f)
                        val s = 1f - 0.4f * travel
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(primary)
            ) {
                Icon(Icons.Outlined.Link, null, tint = colors.onPrimary, modifier = Modifier.size(bubble * 0.36f))
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(tile)
                .graphicsLayer {
                    val beat = 1f + 0.04f * sin(pulse.value * TAU)
                    scaleX = pop.value * beat
                    scaleY = pop.value * beat
                }
                .clip(CircleShape)
                .background(primary)
        ) {
            ClintMarkSmall(Modifier.fillMaxSize(0.72f), color = colors.onPrimary)
        }
    }
}

@Composable
internal fun SecurityHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val parts = rememberEntrances(2)
    val flow = rememberLoopClock(4200, "security_flow")
    val glow = rememberLoopClock(3600, "security_glow")
    LaunchedEffect(Unit) {
        if (parts.all { it.value >= 1f }) return@LaunchedEffect
        launch { parts[0].animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 190f)) }
        delay(380)
        parts[1].animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 260f))
    }
    val primary = colors.primary
    val onPrimary = colors.onPrimary
    val plain = colors.secondaryText
    val lane = colors.divider
    Canvas(modifier) {
        val s = size.minDimension * 0.2f
        val c = Offset(center.x, center.y + s * 0.2f)
        val dp = 1.dp.toPx()
        val lock = parts[0].value
        val shackle = parts[1].value
        val bodyW = s * 1.5f
        val bodyH = s * 1.15f
        val bodyTop = c.y - bodyH * 0.35f
        val half = bodyW / 2f
        val span = size.width * 0.5f
        drawCircle(primary.copy(alpha = 0.08f), s * 2.2f * lock, c)
        val lanes = listOf(-0.32f, 0f, 0.32f)
        lanes.forEachIndexed { li, ly ->
            val y = bodyTop + bodyH * 0.5f + ly * bodyH
            drawLine(
                lane.copy(alpha = lane.alpha * lock),
                Offset(c.x - span, y),
                Offset(c.x + span, y),
                strokeWidth = 1.2f * dp,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * dp, 6f * dp), -flow.value * 20f * dp)
            )
            for (k in 0 until 4) {
                val p = (flow.value + k / 4f + li * 0.13f) % 1f
                val x = c.x - span + p * span * 2f
                val edgeFade = (1f - abs(p - 0.5f) * 2f).coerceIn(0f, 1f).pow(0.4f) * lock
                if (x < c.x - half) {
                    drawRoundRect(
                        plain.copy(alpha = 0.7f * edgeFade),
                        topLeft = Offset(x - 9f * dp, y - 3.5f * dp),
                        size = Size(18f * dp, 7f * dp),
                        cornerRadius = CornerRadius(3.5f * dp)
                    )
                } else if (x > c.x + half) {
                    drawCircle(primary.copy(alpha = edgeFade), 4.5f * dp, Offset(x, y))
                    drawCircle(primary.copy(alpha = 0.25f * edgeFade), 8f * dp, Offset(x, y))
                }
            }
        }
        scale(lock, c) {
            val shackleR = bodyW * 0.3f
            val lift = (1f - shackle) * s * 0.45f
            val shackleTop = bodyTop - shackleR * 1.1f - lift
            val arc = Path().apply {
                moveTo(c.x - shackleR, bodyTop + 2f * dp)
                lineTo(c.x - shackleR, shackleTop + shackleR)
                arcTo(
                    Rect(c.x - shackleR, shackleTop, c.x + shackleR, shackleTop + shackleR * 2f),
                    180f,
                    180f,
                    false
                )
                lineTo(c.x + shackleR, bodyTop + 2f * dp - lift * 0.4f)
            }
            drawPath(arc, primary, style = Stroke(s * 0.2f, cap = StrokeCap.Round))
            val pulse = 0.5f + 0.5f * sin(glow.value * TAU)
            drawRoundRect(
                primary.copy(alpha = 0.25f * pulse),
                topLeft = Offset(c.x - half - 6f * dp, bodyTop - 6f * dp),
                size = Size(bodyW + 12f * dp, bodyH + 12f * dp),
                cornerRadius = CornerRadius(s * 0.36f)
            )
            drawRoundRect(primary, topLeft = Offset(c.x - half, bodyTop), size = Size(bodyW, bodyH), cornerRadius = CornerRadius(s * 0.3f))
            val keyY = bodyTop + bodyH * 0.45f
            drawCircle(onPrimary, s * 0.15f, Offset(c.x, keyY))
            drawRoundRect(onPrimary, topLeft = Offset(c.x - s * 0.06f, keyY), size = Size(s * 0.12f, s * 0.3f), cornerRadius = CornerRadius(s * 0.06f))
        }
    }
}

private class Confetti(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val spin: Float,
    val tone: Int,
    val round: Boolean
)

@Composable
internal fun CelebrationHero(modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    val parts = rememberEntrances(3)
    val badge = parts[0]
    val check = parts[1]
    val burst = parts[2]
    val float = rememberLoopClock(5200, "celebrate_float")
    LaunchedEffect(Unit) {
        if (parts.all { it.value >= 1f }) return@LaunchedEffect
        launch { badge.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 200f)) }
        launch { burst.animateTo(1f, tween(2400, easing = LinearOutSlowInEasing)) }
        delay(240)
        check.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }
    val pieces = remember {
        List(64) { i ->
            val random = Random(i * 17 + 3)
            Confetti(
                angle = random.nextFloat() * TAU,
                speed = 0.35f + random.nextFloat() * 0.7f,
                size = 3f + random.nextFloat() * 4f,
                spin = (random.nextFloat() - 0.5f) * 4f,
                tone = random.nextInt(3),
                round = random.nextBoolean()
            )
        }
    }
    val primary = colors.primary
    val onPrimary = colors.onPrimary
    val tones = listOf(primary, colors.secondaryText, colors.onSurface.copy(alpha = 0.7f))
    Canvas(modifier) {
        val s = size.minDimension
        val bob = sin(float.value * TAU) * s * 0.012f
        val c = Offset(center.x, center.y + bob)
        val r = s * 0.2f
        val b = burst.value
        val dp = 1.dp.toPx()
        drawCircle(primary.copy(alpha = 0.10f), r * 1.7f * badge.value.coerceIn(0f, 1.2f), c)
        pieces.forEach { piece ->
            val distance = piece.speed * b * s * 0.6f
            val x = c.x + cos(piece.angle) * distance
            val y = c.y + sin(piece.angle) * distance + b * b * s * 0.25f
            val alpha = if (b > 0.01f && b < 1f) (1f - b.pow(1.6f)).coerceIn(0f, 1f) else 0f
            if (alpha > 0f) {
                val tint = tones[piece.tone].copy(alpha = alpha)
                rotate(piece.spin * b * 540f, Offset(x, y)) {
                    if (piece.round) {
                        drawCircle(tint, piece.size * dp * 0.6f, Offset(x, y))
                    } else {
                        drawRect(
                            tint,
                            topLeft = Offset(x - piece.size * dp / 2f, y - piece.size * dp * 0.3f),
                            size = Size(piece.size * dp, piece.size * dp * 0.6f)
                        )
                    }
                }
            }
        }
        val badgeRadius = r * badge.value
        if (badgeRadius > 0f) drawCircle(primary, badgeRadius, c)
        if (check.value > 0f) {
            scale(badge.value.coerceIn(0f, 1.2f), c) {
                val path = Path().apply {
                    moveTo(c.x - r * 0.42f, c.y + r * 0.02f)
                    lineTo(c.x - r * 0.12f, c.y + r * 0.32f)
                    lineTo(c.x + r * 0.46f, c.y - r * 0.3f)
                }
                val measure = PathMeasure()
                measure.setPath(path, false)
                val segment = Path()
                measure.getSegment(0f, measure.length * check.value, segment, true)
                drawPath(segment, onPrimary, style = Stroke(r * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
