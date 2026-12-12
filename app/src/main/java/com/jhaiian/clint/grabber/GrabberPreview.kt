package com.jhaiian.clint.grabber

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit

private const val MAX_ZOOM = 6f
private const val DOUBLE_TAP_ZOOM = 2.5f

internal object GrabberPreviewFetch {

    private const val IMAGE_CACHE_ENTRIES = 6
    private const val IMAGE_MAX_BYTES = 25L * 1024 * 1024
    private const val IMAGE_TARGET_EDGE = 2048
    private const val TEXT_MAX_BYTES = 256L * 1024
    private const val CALL_TIMEOUT_SECONDS = 30L

    private val images = LruCache<String, ImageBitmap>(IMAGE_CACHE_ENTRIES)
    private val client = ClintDownloadManager.httpClient.newBuilder()
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    fun cachedImage(url: String): ImageBitmap? = images.get(url)

    suspend fun image(session: GrabberSession, url: String, referer: String): ImageBitmap? {
        images.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            fetch(session, url, referer, "image/*", IMAGE_MAX_BYTES, truncate = false)?.let(::decode)
        }?.also { images.put(url, it) }
    }

    suspend fun text(session: GrabberSession, url: String, referer: String): String? =
        withContext(Dispatchers.IO) {
            fetch(session, url, referer, "text/*,*/*;q=0.8", TEXT_MAX_BYTES, truncate = true)?.toString(Charsets.UTF_8)
        }

    private suspend fun fetch(
        session: GrabberSession,
        rawUrl: String,
        referer: String,
        accept: String,
        limit: Long,
        truncate: Boolean
    ): ByteArray? {
        val url = rawUrl.toHttpUrlOrNull() ?: return null
        return try {
            val request = session.request(url, referer, accept).build()
            client.newCall(request).awaitResponse().use { response ->
                if (!response.isSuccessful) return@use null
                val source = response.body.source()
                source.request(limit + 1)
                val size = source.buffer.size
                if (size > limit && !truncate) null else source.buffer.readByteArray(minOf(size, limit))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun decode(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return GrabberSvg.render(bytes, IMAGE_TARGET_EDGE)?.asImageBitmap()
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= IMAGE_TARGET_EDGE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }
}

@Composable
internal fun GrabberImageViewer(
    state: GrabberUiState,
    session: GrabberSession,
    initial: GrabberLink,
    onDownload: (GrabberLink) -> Unit,
    onDismiss: () -> Unit
) {
    val images = remember(initial) { state.imageLinks.ifEmpty { listOf(initial) } }
    val pagerState = rememberPagerState(initialPage = images.indexOfFirst { it.url == initial.url }.coerceAtLeast(0)) { images.size }
    var chromeVisible by remember { mutableStateOf(true) }
    val current = images[pagerState.currentPage.coerceIn(0, images.lastIndex)]
    val selected = current.url in state.selected
    BackHandler(onBack = onDismiss)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { images[it].url }
        ) { page ->
            ViewerPage(images[page], session, state.url) { chromeVisible = !chromeVisible }
        }
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ViewerBar(
                name = current.name,
                position = stringResource(R.string.grabber_viewer_position, pagerState.currentPage + 1, images.size),
                selected = selected,
                onClose = onDismiss,
                onToggleSelect = { state.toggleSelected(current.url) },
                onDownload = { onDownload(current) }
            )
        }
    }
}

@Composable
private fun ViewerBar(
    name: String,
    position: String,
    selected: Boolean,
    onClose: () -> Unit,
    onToggleSelect: () -> Unit,
    onDownload: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
            Text(position, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1)
        }
        IconButton(onClick = onToggleSelect) {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = stringResource(if (selected) R.string.grabber_item_deselect else R.string.grabber_item_select),
                tint = Color.White
            )
        }
        IconButton(onClick = onDownload) {
            Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.action_download), tint = Color.White)
        }
    }
}

@Composable
private fun ViewerPage(link: GrabberLink, session: GrabberSession, referer: String, onTap: () -> Unit) {
    var bitmap by remember(link.url) {
        mutableStateOf(GrabberPreviewFetch.cachedImage(link.url) ?: GrabberThumbnails.cached(link.url))
    }
    var loading by remember(link.url) { mutableStateOf(GrabberPreviewFetch.cachedImage(link.url) == null) }
    var failed by remember(link.url) { mutableStateOf(false) }
    var scale by remember(link.url) { mutableFloatStateOf(1f) }
    var offset by remember(link.url) { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(link.url) {
        if (!loading) return@LaunchedEffect
        val full = GrabberPreviewFetch.image(session, link.url, referer)
        if (full != null) bitmap = full else failed = bitmap == null
        loading = false
    }

    val transform = rememberTransformableState { centroid, zoom, pan, _ ->
        val next = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val maxX = box.width * (next - 1f) / 2f
        val maxY = box.height * (next - 1f) / 2f
        val focus = if (centroid.isSpecified) {
            Offset(centroid.x - box.width / 2f, centroid.y - box.height / 2f)
        } else {
            Offset.Zero
        }
        val ratio = next / scale
        val anchored = focus - (focus - offset) * ratio
        scale = next
        offset = if (next <= 1f) Offset.Zero else Offset(
            (anchored.x + pan.x).coerceIn(-maxX, maxX),
            (anchored.y + pan.y).coerceIn(-maxY, maxY)
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .transformable(transform, canPan = { scale > 1f })
            .pointerInput(link.url) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = DOUBLE_TAP_ZOOM
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = link.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        }
        when {
            loading -> CircularProgressIndicator(color = Color.White, trackColor = Color.White.copy(alpha = 0.2f))
            failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(32.dp)
            ) {
                Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(48.dp))
                Text(
                    stringResource(R.string.grabber_preview_error),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun GrabberTextPreviewDialog(
    link: GrabberLink,
    session: GrabberSession,
    referer: String,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    var loading by remember(link.url) { mutableStateOf(true) }
    var content by remember(link.url) { mutableStateOf<String?>(null) }

    LaunchedEffect(link.url) {
        content = GrabberPreviewFetch.text(session, link.url, referer)?.takeIf { it.isNotBlank() }
        loading = false
    }

    ClintDialog(
        title = stringResource(R.string.media_capture_subtitle_preview_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.back), onClick = onDismiss)
            }
        }
    ) {
        val text = content
        when {
            loading -> Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary, trackColor = colors.surfaceVariant)
            }
            text == null -> Text(
                stringResource(R.string.media_capture_subtitle_preview_error),
                color = colors.secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp)
            )
            else -> SelectionContainer {
                Text(
                    text,
                    color = colors.onSurface,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
