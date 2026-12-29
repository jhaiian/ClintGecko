package com.jhaiian.clint.ui.glass

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

@Immutable
data class GlassStyle(
    val level: GlassLevel,
    val surfaces: Set<GlassSurface>,
    val live: Boolean,
    val blur: Dp,
    val tint: Float,
    val highlight: Float,
    val shadow: Float,
    val refraction: Float,
    val depth: Boolean,
    val fringe: Boolean,
    val ambient: Float
) {
    val glossy: Boolean get() = level != GlassLevel.FROSTED

    val lens: Boolean
        get() = live && level == GlassLevel.LIQUID && refraction > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun tintAlpha(sampling: Boolean): Float = if (sampling) tint else tint + (1f - tint) * FROSTED_BOOST

    private companion object {
        const val FROSTED_BOOST = 0.6f
    }
}

val LocalGlassStyle = compositionLocalOf<GlassStyle?> { null }

@Composable
@ReadOnlyComposable
fun glassStyleFor(surface: GlassSurface): GlassStyle? = LocalGlassStyle.current?.takeIf { surface in it.surfaces }

@Composable
fun rememberGlassStyle(look: GlassLook): GlassStyle? {
    if (!look.enabled) return null
    val constrained = rememberPowerConstrained()
    val live = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !(look.saver && constrained)
    return remember(look, live) {
        GlassStyle(
            level = look.level,
            surfaces = look.surfaces,
            live = live,
            blur = look.blur.dp,
            tint = look.tint.fraction,
            highlight = look.highlight.fraction,
            shadow = look.shadow.fraction,
            refraction = look.refraction.fraction,
            depth = look.depth,
            fringe = look.fringe,
            ambient = if (look.ambient) look.ambientStrength.fraction else 0f
        )
    }
}

private val Int.fraction: Float get() = this / GlassPrefs.MAX_PERCENT.toFloat()

@Composable
private fun rememberPowerConstrained(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    val lowRam = remember(context) { context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true }
    var powerSave by remember { mutableStateOf(power?.isPowerSaveMode == true) }
    var animated by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                powerSave = power?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        powerSave = power?.isPowerSaveMode == true
        onDispose { context.unregisterReceiver(receiver) }
    }
    LifecycleResumeEffect(Unit) {
        animated = ValueAnimator.areAnimatorsEnabled()
        onPauseOrDispose { }
    }
    return powerSave || lowRam || !animated
}
