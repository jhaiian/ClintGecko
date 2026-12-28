package com.jhaiian.clint.browser.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.jhaiian.clint.ui.ClintColorPickerDialog
import java.util.Locale

class ColorPickerRequest(
    val value: String,
    private var onResult: ((String?) -> Unit)?
) {
    fun finish(picked: String?) {
        onResult?.invoke(picked)
        onResult = null
    }
}

private fun parseColorValue(value: String): Color {
    val match = Regex("^#([0-9a-fA-F]{6})$").matchEntire(value.trim())
    val rgb = match?.groupValues?.get(1)?.toLong(16) ?: 0L
    return Color(0xFF000000L or rgb)
}

private fun formatColorValue(color: Color): String =
    String.format(Locale.ROOT, "#%06x", color.toArgb() and 0xFFFFFF)

@Composable
internal fun ColorPickerDialog(request: ColorPickerRequest, onDismiss: () -> Unit) {
    val initial = remember(request) { parseColorValue(request.value) }

    ClintColorPickerDialog(
        initial = initial,
        onDismiss = {
            request.finish(null)
            onDismiss()
        }
    ) { picked ->
        request.finish(formatColorValue(picked))
    }
}
