package com.jhaiian.clint.browser.sheets
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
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
import com.jhaiian.clint.ui.ClintSheetWindowInsets
import com.jhaiian.clint.ui.rememberClintSheetState
import com.jhaiian.clint.ui.rememberSheetFlingConnection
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
import android.content.res.Configuration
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
import com.jhaiian.clint.ui.ClintDialogStatusBarEffect

data class ImageLongPressRequest(
    val imageUrl: String,
    val pageTitle: String,
    val isStandalone: Boolean,
    val referer: String = "",
    val isPreviewContext: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImageLongPressSheet(request: ImageLongPressRequest, activity: MainActivity, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val sheetState = rememberClintSheetState()
    val flingBoundaryConnection = rememberSheetFlingConnection(sheetState, consumeFling = false)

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
    val listState = rememberLazyListState()
    val configuration = LocalConfiguration.current

    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val maxSheetHeight = if (isPortrait) {
        (configuration.screenHeightDp.dp * 0.8f).coerceAtLeast(320.dp)
    } else {
        (configuration.screenHeightDp.dp - 96.dp).coerceAtLeast(320.dp)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { ClintSheetWindowInsets },
        containerColor = colors.popupBackground,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        ClintDialogStatusBarEffect()
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = maxSheetHeight).nestedScroll(flingBoundaryConnection), state = listState) {
        item {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxWidth().widthIn(max = LongPressContentMaxWidth).padding(bottom = 8.dp)) {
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

            if (showTabActions) {
                LongPressActionRow(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.image_open_in_new_tab)) {
                    dismissAnd { activity.onImageOpenInNewTab(request.imageUrl) }
                }
                if (activity.isIncognitoActive()) {
                    LongPressActionRow(Icons.Filled.Visibility, stringResource(R.string.image_open_in_normal_tab)) {
                        dismissAnd { activity.onImageOpenInNormalTab(request.imageUrl) }
                    }
                } else {
                    LongPressActionRow(Icons.Filled.VisibilityOff, stringResource(R.string.image_open_incognito)) {
                        dismissAnd { activity.onImageOpenIncognito(request.imageUrl) }
                    }
                }
            }
            LongPressActionRow(Icons.Filled.Download, stringResource(R.string.image_download)) {
                dismissAnd { activity.onImageDownload(request.imageUrl, request.pageTitle) }
            }
            if (request.isPreviewContext) {
                LongPressActionRow(Icons.Filled.Tab, stringResource(R.string.image_open_in_current_tab)) {
                    dismissAnd { activity.onImageOpenInCurrentTab(request.imageUrl) }
                }
            }
            if (showTabActions && !request.isPreviewContext) {
                LongPressActionRow(Icons.Filled.ZoomIn, stringResource(R.string.image_preview)) {
                    dismissAnd { activity.onImagePreview(request.imageUrl) }
                }
            }
            LongPressActionRow(Icons.Filled.ContentCopy, stringResource(R.string.image_copy)) {
                dismissAnd { activity.onImageCopy(request.imageUrl) }
            }
            LongPressActionRow(Icons.Filled.Share, stringResource(R.string.image_share)) {
                dismissAnd { activity.onImageShare(request.imageUrl) }
            }
        }
        }
        }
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
            .background(colors.surfaceVariant)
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
