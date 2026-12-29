package com.jhaiian.clint.browser.sheets
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.graphics.asAndroidBitmap

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.preference.PreferenceManager
import com.caverock.androidsvg.SVG
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.lucky.luckyIcon
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.DataUri
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.annotation.RequiresApi
import androidx.compose.material.icons.Icons
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import com.jhaiian.clint.browser.webview.ClintGecko

data class ImageLongPressRequest(
    val imageUrl: String,
    val pageTitle: String,
    val isStandalone: Boolean,
    val referer: String = "",
    val isPreviewContext: Boolean = false
)

@Composable
internal fun ImageLongPressSheet(request: ImageLongPressRequest, activity: MainActivity, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val layout = remember { HoldMenuStore.read(PreferenceManager.getDefaultSharedPreferences(context)) }

    fun dismissAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    val isDataUri = request.imageUrl.startsWith("data:")
    val urlFilename = if (!isDataUri) {
        request.imageUrl.substringAfterLast("/").substringBefore("?")
            .takeIf { it.length > 4 && it.contains(".") }
            ?: runCatching {
                val uri = Uri.parse(request.imageUrl)
                listOf("u", "url", "src", "img", "imgurl").firstNotNullOfOrNull { key ->
                    uri.getQueryParameter(key)?.let { param ->
                        URLDecoder.decode(param, "UTF-8")
                            .substringAfterLast("/").substringBefore("?")
                            .takeIf { it.contains(".") }
                    }
                }
            }.getOrNull()
    } else null
    val displayTitle = request.pageTitle.ifEmpty {
        if (isDataUri) stringResource(R.string.image_embedded_title) else urlFilename ?: request.imageUrl
    }

    val showTabActions = !request.isStandalone || request.isPreviewContext
    val incognito = remember { activity.isIncognitoActive() }
    val actions = layout.arrange(
        HoldAction(HoldMenuItem.IMAGE_NEW_TAB) { activity.onImageOpenInNewTab(request.imageUrl) }.takeIf { showTabActions },
        when {
            !showTabActions -> null
            incognito -> HoldAction(HoldMenuItem.IMAGE_PRIVATE, R.string.image_open_in_normal_tab, Icons.Filled.Visibility) {
                activity.onImageOpenInNormalTab(request.imageUrl)
            }
            else -> HoldAction(HoldMenuItem.IMAGE_PRIVATE) { activity.onImageOpenIncognito(request.imageUrl) }
        },
        HoldAction(HoldMenuItem.IMAGE_DOWNLOAD) { activity.onImageDownload(request.imageUrl, request.pageTitle) },
        HoldAction(HoldMenuItem.IMAGE_CURRENT_TAB) { activity.onImageOpenInCurrentTab(request.imageUrl) }
            .takeIf { request.isPreviewContext },
        HoldAction(HoldMenuItem.IMAGE_PREVIEW) { activity.onImagePreview(request.imageUrl) }
            .takeIf { showTabActions && !request.isPreviewContext },
        HoldAction(HoldMenuItem.IMAGE_COPY) { activity.onImageCopy(request.imageUrl) },
        HoldAction(HoldMenuItem.IMAGE_SHARE) { activity.onImageShare(request.imageUrl) }
    )

    HoldMenuContainer(centered = layout.centered, onDismiss = onDismiss) {
        ImageThumbnail(request.imageUrl, request.referer)

        Text(
            displayTitle,
            color = colors.secondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        )

        LongPressSheetDivider()

        actions.forEach { action ->
            LongPressActionRow(action.icon ?: luckyIcon(), stringResource(action.titleRes)) { dismissAnd(action.onClick) }
        }
    }
}

@Composable
private fun ImageThumbnail(imageUrl: String, referer: String) {
    val colors = LocalClintColors.current
    var drawable by remember(imageUrl) { mutableStateOf<Drawable?>(null) }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isEmpty()) return@LaunchedEffect
        val userAgent = ClintGecko.defaultUserAgent()
        val bytes = withContext(Dispatchers.IO) { fetchImageBytes(imageUrl, referer, userAgent) } ?: return@LaunchedEffect
        drawable = withContext(Dispatchers.IO) { decodeThumbnailDrawable(bytes) }
    }

    val placeholderDrawable = rememberVectorDrawable(Icons.Filled.Public, 48)
    val cardShape = RoundedCornerShape(LongPressCardCorner)

    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(placeholderDrawable)
                imageTintList = ColorStateList.valueOf(colors.iconTint.toArgbCompat())
                setPadding(dpToPx(ctx, 48), dpToPx(ctx, 48), dpToPx(ctx, 48), dpToPx(ctx, 48))
            }
        },
        update = { imageView ->
            val d = drawable
            if (d != null) {
                imageView.setPadding(0, 0, 0, 0)
                imageView.imageTintList = null
                imageView.setImageDrawable(d)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) startIfAnimated(d)
            } else {
                imageView.imageTintList = ColorStateList.valueOf(colors.iconTint.toArgbCompat())
            }
        },
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp)
            .height(180.dp)
            .clip(cardShape)
            .background(insideGlass(colors.surfaceVariant))
            .border(1.dp, colors.popupStroke, cardShape)
    )
}

@Composable
private fun rememberVectorDrawable(image: ImageVector, sizeDp: Int): Drawable {
    val density = LocalDensity.current
    val painter = rememberVectorPainter(image)
    val resources = LocalContext.current.resources
    return remember(image, sizeDp, density) {
        val sizePx = with(density) { sizeDp.dp.roundToPx() }
        val imageBitmap = ImageBitmap(sizePx, sizePx)
        val canvas = androidx.compose.ui.graphics.Canvas(imageBitmap)
        CanvasDrawScope().draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(sizePx.toFloat(), sizePx.toFloat())
        ) {
            with(painter) {
                draw(Size(sizePx.toFloat(), sizePx.toFloat()))
            }
        }
        BitmapDrawable(resources, imageBitmap.asAndroidBitmap())
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private fun startIfAnimated(d: Drawable) {
    (d as? AnimatedImageDrawable)?.start()
}

private fun dpToPx(context: Context, dp: Int): Int =
    (dp * context.resources.displayMetrics.density).toInt()

private fun androidx.compose.ui.graphics.Color.toArgbCompat(): Int =
    android.graphics.Color.argb(
        (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
    )

private val thumbnailClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
}

private fun fetchImageBytes(url: String, referer: String, userAgent: String): ByteArray? {
    if (url.startsWith("data:")) return DataUri.parse(url)?.bytes()
    return runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .apply { if (referer.isNotEmpty()) header("Referer", referer) }
            .build()
        thumbnailClient.newCall(request).execute().use { it.body.bytes() }
    }.getOrNull()
}

private fun decodeThumbnailDrawable(bytes: ByteArray): Drawable? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ignoreErrors {
            val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
            return ImageDecoder.decodeDrawable(source)
        }
    } else {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        if (bitmap != null) return BitmapDrawable(null, bitmap)
    }
    return decodeSvgDrawable(bytes)
}

private fun decodeSvgDrawable(bytes: ByteArray): Drawable? = runCatching {
    val svg = SVG.getFromString(bytes.toString(Charsets.UTF_8))
    val vb = svg.documentViewBox
    val rawW = vb?.width()?.toInt()?.takeIf { it > 0 } ?: svg.documentWidth.toInt().takeIf { it > 0 } ?: 512
    val rawH = vb?.height()?.toInt()?.takeIf { it > 0 } ?: svg.documentHeight.toInt().takeIf { it > 0 } ?: 512
    val scale = 512f / maxOf(rawW, rawH).toFloat()
    val bw = (rawW * scale).toInt().coerceAtLeast(1)
    val bh = (rawH * scale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    svg.renderToCanvas(Canvas(bitmap))
    BitmapDrawable(null, bitmap)
}.getOrNull()
