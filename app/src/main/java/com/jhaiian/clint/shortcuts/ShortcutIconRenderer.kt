package com.jhaiian.clint.shortcuts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.IconCompat
import com.jhaiian.clint.profiles.ProfileRepository
import java.util.Locale

class ShortcutIcon(val bitmap: Bitmap, val adaptive: Boolean, val shaped: Boolean) {
    fun toIconCompat(): IconCompat =
        if (adaptive) IconCompat.createWithAdaptiveBitmap(bitmap) else IconCompat.createWithBitmap(bitmap)

    fun toDisplayBitmap(size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val bounds = Rect(0, 0, size, size)
        if (shaped) {
            canvas.drawBitmap(bitmap, null, bounds, paint)
            return output
        }
        canvas.clipPath(Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) })
        val side = minOf(bitmap.width, bitmap.height)
        val inset = if (adaptive) side / 6 else 0
        val left = (bitmap.width - side) / 2 + inset
        val top = (bitmap.height - side) / 2 + inset
        canvas.drawBitmap(bitmap, Rect(left, top, left + side - inset * 2, top + side - inset * 2), bounds, paint)
        return output
    }
}

object ShortcutIconRenderer {

    private const val PLAIN_SIZE = 256
    private const val ADAPTIVE_SIZE = 432
    private const val ADAPTIVE_SAFE_ZONE = 72f / 108f
    private const val MIN_USABLE_SIZE = 48
    private const val SQUARE_CORNER = 0.22f
    private const val LETTER_SCALE = 0.5f
    private const val DARK_TEXT = 0xFF1B1B1F.toInt()

    fun isUsable(source: Bitmap?): Boolean =
        source != null && minOf(source.width, source.height) >= MIN_USABLE_SIZE

    fun usesLetter(source: Bitmap?, style: ShortcutIconStyle): Boolean = style.letter || !isUsable(source)

    fun render(context: Context, shortcut: WebAppShortcut): ShortcutIcon = render(
        context,
        ShortcutIconStore.load(shortcut.iconPath),
        shortcut.iconStyle,
        shortcut.name,
        shortcut.themeColor,
        shortcut.profileId,
        shortcut.iconMaskable
    )

    fun render(
        context: Context,
        source: Bitmap?,
        style: ShortcutIconStyle,
        name: String,
        themeColor: Int?,
        profileId: String,
        maskable: Boolean
    ): ShortcutIcon {
        val letter = usesLetter(source, style)
        if (!letter && source != null && style == ShortcutIconStyle()) return ShortcutIcon(source, maskable, false)
        val adaptive = style.shape == ShortcutIconShape.AUTO
        val size = if (adaptive) ADAPTIVE_SIZE else PLAIN_SIZE
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bounds = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.save()
        shapePath(style.shape, bounds)?.let { canvas.clipPath(it) }
        val background = style.background ?: when {
            letter -> themeColor?.let { ColorUtils.setAlphaComponent(it, 255) } ?: letterColor(name)
            adaptive -> Color.WHITE
            else -> null
        }
        background?.let { canvas.drawColor(it) }
        val area = if (adaptive) size * ADAPTIVE_SAFE_ZONE else size.toFloat()
        val content = area * (1f - 2f * style.padding / 100f)
        if (letter || source == null) {
            drawLetter(canvas, name, size, content, background ?: Color.WHITE)
        } else {
            drawImage(canvas, source, size, content)
        }
        canvas.restore()
        if (style.profileBadge) drawBadge(canvas, size, adaptive, profileColor(context, profileId))
        return ShortcutIcon(bitmap, adaptive, !adaptive)
    }

    private fun shapePath(shape: ShortcutIconShape, bounds: RectF): Path? = when (shape) {
        ShortcutIconShape.AUTO -> null
        ShortcutIconShape.CIRCLE -> Path().apply { addOval(bounds, Path.Direction.CW) }
        ShortcutIconShape.SQUARE -> Path().apply {
            val radius = bounds.width() * SQUARE_CORNER
            addRoundRect(bounds, radius, radius, Path.Direction.CW)
        }
    }

    private fun drawImage(canvas: Canvas, source: Bitmap, size: Int, content: Float) {
        val scale = content / maxOf(source.width, source.height)
        val width = source.width * scale
        val height = source.height * scale
        val left = (size - width) / 2f
        val top = (size - height) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, null, RectF(left, top, left + width, top + height), paint)
    }

    private fun drawLetter(canvas: Canvas, name: String, size: Int, content: Float, background: Int) {
        val text = initialOf(name)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = contentColorFor(background)
            textSize = content * LETTER_SCALE
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val textBounds = Rect()
        paint.getTextBounds(text, 0, text.length, textBounds)
        canvas.drawText(text, size / 2f, size / 2f - textBounds.exactCenterY(), paint)
    }

    private fun drawBadge(canvas: Canvas, size: Int, adaptive: Boolean, color: Int) {
        val radius = size * if (adaptive) 0.075f else 0.12f
        val center = size * if (adaptive) 0.67f else 0.8f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        canvas.drawCircle(center, center, radius, paint)
        paint.color = color
        canvas.drawCircle(center, center, radius * 0.76f, paint)
    }

    private fun profileColor(context: Context, profileId: String): Int =
        ProfileRepository.get(context, profileId)?.color ?: ProfileRepository.defaultColor

    private fun letterColor(name: String): Int {
        val palette = ProfileRepository.palette
        return palette[(name.trim().lowercase(Locale.ROOT).hashCode() and Int.MAX_VALUE) % palette.size]
    }

    private fun contentColorFor(background: Int): Int =
        if (ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(background, 255)) > 0.5) DARK_TEXT else Color.WHITE

    private fun initialOf(name: String): String {
        val codePoint = name.codePoints().filter { Character.isLetterOrDigit(it) }.findFirst()
        return if (codePoint.isPresent) String(Character.toChars(codePoint.asInt)).uppercase(Locale.getDefault()) else "#"
    }
}
