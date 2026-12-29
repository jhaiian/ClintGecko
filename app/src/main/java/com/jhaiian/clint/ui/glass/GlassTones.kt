package com.jhaiian.clint.ui.glass

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.jhaiian.clint.customtheme.contrastRatio
import com.jhaiian.clint.ui.theme.ClintColors

@Stable
fun interface GlassTones {
    fun at(bounds: Rect): ToneRange?
}

@Immutable
class ToneRange(val lightest: Color, val darkest: Color) {
    operator fun plus(other: ToneRange) = ToneRange(
        lightest = if (other.lightest.luminance() > lightest.luminance()) other.lightest else lightest,
        darkest = if (other.darkest.luminance() < darkest.luminance()) other.darkest else darkest
    )
}

internal class ToneGrid(bitmap: Bitmap) {
    private val cells = IntArray(COLUMNS * ROWS)

    init {
        val width = bitmap.width
        val line = IntArray(width)
        for (row in 0 until ROWS) {
            val sums = IntArray(COLUMNS * SLOTS)
            repeat(LINES_PER_ROW) { index ->
                val y = ((row + (index + 0.5f) / LINES_PER_ROW) * bitmap.height / ROWS).toInt().coerceAtMost(bitmap.height - 1)
                bitmap.getPixels(line, 0, width, 0, y, width, 1)
                for (x in 0 until width) {
                    val pixel = line[x]
                    val slot = x * COLUMNS / width * SLOTS
                    sums[slot] += 1
                    sums[slot + 1] += pixel ushr 24
                    sums[slot + 2] += pixel shr 16 and 0xFF
                    sums[slot + 3] += pixel shr 8 and 0xFF
                    sums[slot + 4] += pixel and 0xFF
                }
            }
            for (column in 0 until COLUMNS) {
                val slot = column * SLOTS
                val count = sums[slot].coerceAtLeast(1)
                if (sums[slot + 1] / count < OPAQUE_ENOUGH) continue
                cells[row * COLUMNS + column] = (0xFF shl 24) or
                    (sums[slot + 2] / count shl 16) or
                    (sums[slot + 3] / count shl 8) or
                    (sums[slot + 4] / count)
            }
        }
    }

    fun range(area: Rect): ToneRange? {
        if (area.isEmpty) return null
        var lightest: Color? = null
        var darkest: Color? = null
        for (row in span(area.top, area.bottom, ROWS)) {
            for (column in span(area.left, area.right, COLUMNS)) {
                val cell = cells[row * COLUMNS + column]
                if (cell == 0) continue
                val color = Color(cell)
                val luminance = color.luminance()
                if (lightest == null || luminance > lightest.luminance()) lightest = color
                if (darkest == null || luminance < darkest.luminance()) darkest = color
            }
        }
        return if (lightest == null || darkest == null) null else ToneRange(lightest, darkest)
    }

    private fun span(start: Float, end: Float, count: Int): IntRange {
        val first = (start * count).toInt().coerceIn(0, count - 1)
        val last = (end * count).toInt().coerceIn(first, count - 1)
        return first..last
    }

    private companion object {
        const val COLUMNS = 8
        const val ROWS = 24
        const val SLOTS = 5
        const val LINES_PER_ROW = 3
        const val OPAQUE_ENOUGH = 128
    }
}

internal class ReadingDemand(val color: Color, val contrast: Float)

internal fun readingDemands(colors: ClintColors, tint: Color, foreground: Color?): List<ReadingDemand> {
    val solid = tint.copy(alpha = 1f)
    val wanted = if (foreground != null) {
        listOf(foreground to TEXT_CONTRAST)
    } else {
        listOf(
            colors.onSurface to TEXT_CONTRAST,
            colors.popupText to TEXT_CONTRAST,
            colors.iconTint to ICON_CONTRAST,
            colors.primary to ICON_CONTRAST
        )
    }
    return wanted.map { (color, contrast) -> ReadingDemand(color, minOf(contrast, contrastOn(color, solid) * THEME_CONTRAST_SHARE)) }
}

internal fun readableTint(demands: List<ReadingDemand>, tint: Color, floor: Float, tones: ToneRange): Float {
    var alpha = floor
    while (alpha < 1f) {
        val veil = tint.copy(alpha = alpha)
        val light = veil.compositeOver(tones.lightest)
        val dark = veil.compositeOver(tones.darkest)
        if (demands.all { contrastOn(it.color, light) >= it.contrast && contrastOn(it.color, dark) >= it.contrast }) return alpha
        alpha += TINT_STEP
    }
    return 1f
}

private fun contrastOn(foreground: Color, background: Color): Float =
    contrastRatio(foreground.compositeOver(background), background)

private const val TEXT_CONTRAST = 4.5f
private const val ICON_CONTRAST = 3f
private const val THEME_CONTRAST_SHARE = 0.9f
private const val TINT_STEP = 0.05f
