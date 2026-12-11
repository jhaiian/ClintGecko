package com.jhaiian.clint.shortcuts

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp

private const val ADAPTIVE_VISIBLE_SCALE = 108f / 72f

@Composable
fun ShortcutIconImage(icon: ShortcutIcon, size: Dp, modifier: Modifier = Modifier) {
    val bitmap = icon.bitmap.asImageBitmap()
    when {
        icon.shaped -> Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier.size(size),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High
        )
        icon.adaptive -> Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.size(size).scale(ADAPTIVE_VISIBLE_SCALE),
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High
            )
        }
        else -> Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier.size(size).clip(CircleShape),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    }
}
