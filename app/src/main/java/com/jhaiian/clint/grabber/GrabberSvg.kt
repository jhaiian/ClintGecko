package com.jhaiian.clint.grabber

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.caverock.androidsvg.SVG
import java.io.ByteArrayInputStream

internal object GrabberSvg {

    fun render(bytes: ByteArray, edge: Int): Bitmap? = try {
        val svg = SVG.getFromInputStream(ByteArrayInputStream(bytes))
        val viewBox = svg.documentViewBox
        val rawWidth = viewBox?.width()?.takeIf { it > 0f } ?: svg.documentWidth.takeIf { it > 0f } ?: edge.toFloat()
        val rawHeight = viewBox?.height()?.takeIf { it > 0f } ?: svg.documentHeight.takeIf { it > 0f } ?: edge.toFloat()
        if (viewBox == null) svg.setDocumentViewBox(0f, 0f, rawWidth, rawHeight)
        val scale = edge / maxOf(rawWidth, rawHeight)
        val width = (rawWidth * scale).toInt().coerceAtLeast(1)
        val height = (rawHeight * scale).toInt().coerceAtLeast(1)
        svg.setDocumentWidth(width.toFloat())
        svg.setDocumentHeight(height.toFloat())
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            svg.renderToCanvas(canvas)
        }
    } catch (_: Exception) {
        null
    }
}
