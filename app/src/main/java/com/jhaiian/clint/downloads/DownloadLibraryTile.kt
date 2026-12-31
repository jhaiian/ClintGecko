package com.jhaiian.clint.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.torrentLibraryLabel
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.formatRelativeTimestamp
import kotlin.math.roundToInt

private class TileRects(
    val artX: Float,
    val artY: Float,
    val artWidth: Float,
    val artHeight: Float,
    val textX: Float,
    val textCenterY: Float,
    val metaRight: Float,
    val metaCenterY: Float
)

private fun Density.tileRects(style: TileStyle, width: Int, height: Int, textHeight: Int): TileRects {
    val inset = style.paddingH.toPx()
    return if (style.isGrid) {
        TileRects(
            artX = 0f,
            artY = 0f,
            artWidth = width.toFloat(),
            artHeight = height.toFloat(),
            textX = inset,
            textCenterY = height - GridTextBottom.toPx() - textHeight / 2f,
            metaRight = width - inset,
            metaCenterY = height / 2f
        )
    } else {
        val art = style.artSize.toPx()
        TileRects(
            artX = inset,
            artY = (height - art) / 2f,
            artWidth = art,
            artHeight = art,
            textX = inset + art + style.artSpacing.toPx(),
            textCenterY = height / 2f,
            metaRight = width - inset - style.trailingReserve.toPx(),
            metaCenterY = height / 2f
        )
    }
}

private fun Density.textMaxWidth(style: TileStyle, width: Int, metaWidth: Int): Int {
    val inset = style.paddingH.roundToPx() * 2
    val available = if (style.isGrid) {
        width - inset
    } else {
        val meta = if (metaWidth > 0) style.trailingSpacing.roundToPx() + metaWidth else 0
        width - inset - style.artSize.roundToPx() - style.artSpacing.roundToPx() - style.trailingReserve.roundToPx() - meta
    }
    return available.coerceAtLeast(0)
}

private fun textOutAlpha(fraction: Float, crossKind: Boolean): Float =
    if (crossKind) (1f - fraction / 0.6f).coerceIn(0f, 1f) else 1f - fraction * fraction

private fun textInAlpha(fraction: Float, crossKind: Boolean): Float =
    if (crossKind) ((fraction - 0.4f) / 0.6f).coerceIn(0f, 1f) else fraction

internal class TileTexts(
    val title: String,
    val gridSubtitle: String,
    val listSubtitle: String,
    val meta: String,
    val chips: List<String>,
    val titleLines: Int = 1,
    val listHighlight: String? = null
)

@Composable
private fun rememberTileTexts(item: DownloadItem, thumbnail: DownloadThumbnail?): TileTexts {
    val kind = downloadFileKind(item)
    val details = libraryMetaParts(item, thumbnail, includeSize = false)
    val size = formatFileSize(item.bytesDownloaded)
    val timestamp = libraryTimestamp(item).takeIf { it > 0L }?.let { formatRelativeTimestamp(it) }
    val duration = thumbnail?.durationMs?.takeIf { it > 0L }?.let { formatMediaDuration(it) }
    val extension = extensionOf(item).uppercase()
    val torrentLabel = torrentLibraryLabel(item)?.let { stringResource(it) }
    val seedingLabel = torrentLabel?.takeIf { item.torrent?.seeding == true }
    return TileTexts(
        title = thumbnail?.appLabel ?: thumbnail?.title?.takeIf { kind == DownloadFileKind.AUDIO } ?: item.filename,
        gridSubtitle = listOfNotNull(seedingLabel, size, duration).joinToString("  •  "),
        listSubtitle = (details + listOfNotNull(sourceHost(item), timestamp)).joinToString("  •  "),
        meta = size,
        chips = if (extension.isNotEmpty() && extension.length <= 5) listOf(extension) else emptyList(),
        listHighlight = torrentLabel
    )
}

@Composable
private fun TorrentBadge(item: DownloadItem, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (item.isSeeding) colors.primary else Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (item.torrent?.seeding == true) Icons.Filled.Upload else Icons.Filled.Hub,
            contentDescription = stringResource(R.string.torrent_label),
            tint = if (item.isSeeding) colors.onPrimary else Color.White,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
internal fun LibraryTileView(
    item: DownloadItem,
    selected: Boolean,
    from: TileFrame,
    to: TileFrame?,
    fraction: () -> Float,
    modifier: Modifier = Modifier
) {
    val thumbnailPx = rememberPx(160.dp)
    val thumbnail = rememberDownloadThumbnail(item, thumbnailPx)
    val texts = rememberTileTexts(item, thumbnail)
    MorphTile(texts, selected, from, to, fraction, modifier) { style, gridWeight ->
        DownloadThumb(
            item = item,
            modifier = Modifier.fillMaxSize(),
            requestPx = thumbnailPx,
            corner = 0.dp,
            iconSize = style.iconSize,
            showDuration = false,
            selected = selected,
            thumbnail = thumbnail
        )
        if (item.isTorrent) {
            TorrentBadge(item, Modifier.align(Alignment.TopStart).padding(6.dp).graphicsLayer { alpha = gridWeight() })
        }
    }
}

@Composable
internal fun MorphTile(
    texts: TileTexts,
    selected: Boolean,
    from: TileFrame,
    to: TileFrame?,
    fraction: () -> Float,
    modifier: Modifier = Modifier,
    art: @Composable BoxScope.(TileStyle, () -> Float) -> Unit
) {
    val colors = LocalClintColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startOrigin = if (rtl) TransformOrigin(1f, 0f) else TransformOrigin(0f, 0f)
    val endOrigin = if (rtl) TransformOrigin(0f, 0f) else TransformOrigin(1f, 0f)
    val fromStyle = from.style
    val toStyle = to?.style
    val targetStyle = toStyle ?: fromStyle
    val gridFrom = if (fromStyle.isGrid) 1f else 0f
    val gridTo = if (targetStyle.isGrid) 1f else 0f
    val crossKind = fromStyle.isGrid != targetStyle.isGrid
    val titleRatio = targetStyle.titleSize.value / fromStyle.titleSize.value
    val metaRatio = if (!fromStyle.isGrid && !targetStyle.isGrid) {
        targetStyle.metaSize.value / fromStyle.metaSize.value
    } else {
        1f
    }
    val listBackground = if (selected) colors.primary.copy(alpha = 0.16f) else colors.cardBackground.copy(alpha = 0f)
    val gridBackground = colors.cardBackground
    val selectedBorder = colors.primary
    val progress: () -> Float = if (toStyle == null) StaticFraction else fraction
    val gridWeight: () -> Float = { mix(gridFrom, gridTo, progress().coerceIn(0f, 1f)) }

    Layout(
        content = {
            Box(
                modifier = Modifier
                    .layoutId(ArtId)
                    .graphicsLayer {
                        val t = progress().coerceIn(0f, 1f)
                        shape = RoundedCornerShape(mix(fromStyle.artCorner.toPx(), targetStyle.artCorner.toPx(), t))
                        clip = true
                    },
                contentAlignment = Alignment.Center
            ) {
                art(fromStyle, gridWeight)
            }
            Box(
                modifier = Modifier
                    .layoutId(ScrimId)
                    .graphicsLayer { alpha = mix(gridFrom, gridTo, progress().coerceIn(0f, 1f)) }
                    .background(Color.Black.copy(alpha = 0.55f))
            )
            TileText(
                texts = texts,
                selected = selected,
                style = fromStyle,
                modifier = Modifier
                    .layoutId(TextFromId)
                    .graphicsLayer {
                        val t = progress().coerceIn(0f, 1f)
                        val scale = mix(1f, titleRatio, t)
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = startOrigin
                        alpha = textOutAlpha(t, crossKind)
                    }
            )
            if (!fromStyle.isGrid) {
                TileMeta(
                    texts = texts,
                    style = fromStyle,
                    modifier = Modifier
                        .layoutId(MetaFromId)
                        .graphicsLayer {
                            val t = progress().coerceIn(0f, 1f)
                            val scale = mix(1f, metaRatio, t)
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = endOrigin
                            alpha = when {
                                toStyle == null -> 1f
                                targetStyle.isGrid -> (1f - t * 2f).coerceIn(0f, 1f)
                                else -> 1f - t * t
                            }
                        }
                )
            }
            if (toStyle != null) {
                TileText(
                    texts = texts,
                    selected = selected,
                    style = toStyle,
                    modifier = Modifier
                        .layoutId(TextToId)
                        .graphicsLayer {
                            val t = progress().coerceIn(0f, 1f)
                            val scale = mix(1f / titleRatio, 1f, t)
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = startOrigin
                            alpha = textInAlpha(t, crossKind)
                        }
                )
                if (!toStyle.isGrid) {
                    TileMeta(
                        texts = texts,
                        style = toStyle,
                        modifier = Modifier
                            .layoutId(MetaToId)
                            .graphicsLayer {
                                val t = progress().coerceIn(0f, 1f)
                                val scale = mix(1f / metaRatio, 1f, t)
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = endOrigin
                                alpha = if (fromStyle.isGrid) (t * 2f - 1f).coerceIn(0f, 1f) else t
                            }
                    )
                }
            }
        },
        modifier = modifier
            .graphicsLayer {
                val t = progress().coerceIn(0f, 1f)
                shape = RoundedCornerShape(mix(fromStyle.containerCorner.toPx(), targetStyle.containerCorner.toPx(), t))
                clip = true
            }
            .drawWithContent {
                val t = progress().coerceIn(0f, 1f)
                val gridWeight = mix(gridFrom, gridTo, t)
                val radius = mix(fromStyle.containerCorner.toPx(), targetStyle.containerCorner.toPx(), t)
                drawRoundRect(
                    color = lerp(listBackground, gridBackground, gridWeight),
                    cornerRadius = CornerRadius(radius, radius)
                )
                drawContent()
                if (selected && gridWeight > 0f) {
                    val stroke = SelectedBorderWidth.toPx()
                    val inner = (radius - stroke / 2f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = selectedBorder,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(inner, inner),
                        alpha = gridWeight,
                        style = Stroke(width = stroke)
                    )
                }
            }
    ) { measurables, constraints ->
        val t = progress().coerceIn(0f, 1f)
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val fromWidth = if (from.width > 0) from.width else width
        val fromHeight = if (from.height > 0) from.height else height
        val toWidth = if (to != null && to.width > 0) to.width else width
        val toHeight = if (to != null && to.height > 0) to.height else height

        val metaFrom = measurables.firstOrNull { it.layoutId == MetaFromId }?.measure(Constraints())
        val metaTo = measurables.firstOrNull { it.layoutId == MetaToId }?.measure(Constraints())
        val textFrom = measurables.first { it.layoutId == TextFromId }
            .measure(Constraints(maxWidth = textMaxWidth(fromStyle, fromWidth, metaFrom?.width ?: 0)))
        val textTo = measurables.firstOrNull { it.layoutId == TextToId }
            ?.measure(Constraints(maxWidth = textMaxWidth(targetStyle, toWidth, metaTo?.width ?: 0)))

        val fromRects = tileRects(fromStyle, fromWidth, fromHeight, textFrom.height)
        val toRects = if (textTo != null) tileRects(targetStyle, toWidth, toHeight, textTo.height) else fromRects

        val art = measurables.first { it.layoutId == ArtId }.measure(
            Constraints.fixed(
                mix(fromRects.artWidth, toRects.artWidth, t).roundToInt().coerceAtLeast(0),
                mix(fromRects.artHeight, toRects.artHeight, t).roundToInt().coerceAtLeast(0)
            )
        )

        val scrimPadding = GridScrimPadding.roundToPx()
        val scrimFrom = if (fromStyle.isGrid) textFrom.height + scrimPadding else 0
        val scrimTo = if (targetStyle.isGrid) (textTo?.height ?: textFrom.height) + scrimPadding else 0
        val scrimHeight = when {
            fromStyle.isGrid && targetStyle.isGrid -> mix(scrimFrom.toFloat(), scrimTo.toFloat(), t).roundToInt()
            fromStyle.isGrid -> scrimFrom
            targetStyle.isGrid -> scrimTo
            else -> 0
        }.coerceIn(0, height)
        val scrim = measurables.first { it.layoutId == ScrimId }.measure(Constraints.fixed(width, scrimHeight))

        val textX = mix(fromRects.textX, toRects.textX, t).roundToInt()
        val textCenter = mix(fromRects.textCenterY, toRects.textCenterY, t)
        val textScaleFrom = mix(1f, titleRatio, t)
        val textScaleTo = mix(1f / titleRatio, 1f, t)
        val metaRight = mix(fromRects.metaRight, toRects.metaRight, t)
        val metaCenter = mix(fromRects.metaCenterY, toRects.metaCenterY, t)
        val metaScaleFrom = mix(1f, metaRatio, t)
        val metaScaleTo = mix(1f / metaRatio, 1f, t)

        layout(width, height) {
            art.placeRelative(
                mix(fromRects.artX, toRects.artX, t).roundToInt(),
                mix(fromRects.artY, toRects.artY, t).roundToInt()
            )
            scrim.placeRelative(0, height - scrim.height)
            textFrom.placeRelative(textX, (textCenter - textFrom.height * textScaleFrom / 2f).roundToInt())
            if (textTo != null) {
                textTo.placeRelative(textX, (textCenter - textTo.height * textScaleTo / 2f).roundToInt())
            }
            if (metaFrom != null) {
                metaFrom.placeRelative(
                    (metaRight - metaFrom.width).roundToInt(),
                    (metaCenter - metaFrom.height * metaScaleFrom / 2f).roundToInt()
                )
            }
            if (metaTo != null) {
                metaTo.placeRelative(
                    (metaRight - metaTo.width).roundToInt(),
                    (metaCenter - metaTo.height * metaScaleTo / 2f).roundToInt()
                )
            }
        }
    }
}

@Composable
private fun TileText(
    texts: TileTexts,
    selected: Boolean,
    style: TileStyle,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    val typography = MaterialTheme.typography
    val titleColor = when {
        style.isGrid -> Color.White
        selected -> colors.primary
        else -> colors.onSurface
    }
    val subtitleColor = if (style.isGrid) Color.White.copy(alpha = 0.78f) else colors.secondaryText
    val subtitle = buildAnnotatedString {
        if (!style.isGrid && texts.listHighlight != null) {
            withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)) { append(texts.listHighlight) }
            if (texts.listSubtitle.isNotEmpty()) append("  •  ")
        }
        append(if (style.isGrid) texts.gridSubtitle else texts.listSubtitle)
    }
    Column(modifier = modifier) {
        val multiline = texts.titleLines > 1
        Text(
            text = texts.title,
            style = typography.bodyLarge.tileSized(style.titleSize),
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            maxLines = texts.titleLines,
            softWrap = multiline,
            overflow = if (multiline) TextOverflow.Ellipsis else TextOverflow.MiddleEllipsis
        )
        Text(
            text = subtitle,
            style = typography.bodySmall.tileSized(style.subtitleSize),
            color = subtitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (style.isGrid) Modifier else Modifier.padding(top = ListSubtitleGap)
        )
    }
}

@Composable
private fun TileMeta(
    texts: TileTexts,
    style: TileStyle,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(
            text = texts.meta,
            style = MaterialTheme.typography.labelMedium.tileSized(style.metaSize),
            color = colors.secondaryText,
            maxLines = 1
        )
        if (texts.chips.isNotEmpty()) {
            Row(modifier = Modifier.padding(top = MetaChipGap)) {
                texts.chips.forEachIndexed { position, chip ->
                    if (position > 0) Spacer(modifier = Modifier.width(4.dp))
                    TileChip(text = chip, style = style)
                }
            }
        }
    }
}

@Composable
private fun TileChip(text: String, style: TileStyle) {
    val colors = LocalClintColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.tileSized(style.chipSize),
        fontWeight = FontWeight.Bold,
        color = colors.primary,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.primary.copy(alpha = 0.14f))
            .padding(horizontal = style.chipPaddingH, vertical = style.chipPaddingV)
    )
}
