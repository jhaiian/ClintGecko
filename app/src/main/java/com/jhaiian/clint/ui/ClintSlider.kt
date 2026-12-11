package com.jhaiian.clint.ui

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
fun ClintSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val colors = LocalClintColors.current
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value
    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = colors.primary,
            activeTrackColor = colors.primary,
            activeTickColor = colors.background,
            inactiveTrackColor = colors.surfaceVariant,
            inactiveTickColor = colors.secondaryText,
            disabledThumbColor = colors.primary.copy(alpha = 0.38f),
            disabledActiveTrackColor = colors.primary.copy(alpha = 0.38f),
            disabledActiveTickColor = colors.background.copy(alpha = 0.38f),
            disabledInactiveTrackColor = colors.surfaceVariant.copy(alpha = 0.38f),
            disabledInactiveTickColor = colors.secondaryText.copy(alpha = 0.38f)
        )
    )
}
