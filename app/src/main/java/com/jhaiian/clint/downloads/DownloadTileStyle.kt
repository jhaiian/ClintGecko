package com.jhaiian.clint.downloads

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

private const val TileLineHeight = 1.3f
internal const val PinchStepScale = 1.35f
internal const val VelocityWindowMillis = 120L
internal const val FlingProjectionSeconds = 0.12f

internal val LibrarySummaryHeight = 28.dp
internal val LibrarySectionHeaderHeight = 40.dp
internal val LibraryBottomPadding = 112.dp
internal val LibraryHeaderInset = 20.dp

private val ListPaddingH = 20.dp
internal val ListSubtitleGap = 2.dp
internal val MetaChipGap = 4.dp
private val MoreReserve = 40.dp
internal val GridHorizontalPadding = 16.dp
private val GridTextInset = 8.dp
internal val GridTextBottom = 6.dp
internal val GridScrimPadding = 12.dp
internal val SelectedBorderWidth = 2.dp

private val ListArtSizes = intArrayOf(0, 40, 52, 66, 80, 104, 124)
private val ListArtCorners = intArrayOf(0, 8, 10, 12, 15, 18, 20)
private val ListPaddingV = intArrayOf(2, 2, 3, 5, 8, 12, 14)
private val ListArtSpacing = intArrayOf(0, 8, 10, 12, 14, 18, 20)
private val ListTrailingSpacing = intArrayOf(6, 6, 8, 10, 12, 14, 16)
private val ListTitleSizes = intArrayOf(12, 12, 14, 16, 18, 20, 22)
private val ListSubtitleSizes = intArrayOf(10, 10, 11, 12, 14, 15, 16)
private val ListMetaSizes = intArrayOf(10, 10, 11, 12, 14, 15, 16)
private val ListChipSizes = intArrayOf(8, 8, 9, 10, 11, 12, 13)
private val ListChipPaddingH = intArrayOf(4, 4, 5, 6, 8, 10, 11)
private val ListChipPaddingV = intArrayOf(1, 1, 1, 2, 3, 4, 5)
private val ListIconSizes = intArrayOf(14, 14, 18, 22, 26, 30, 34)
private val GridMinSizes = intArrayOf(150, 110, 80)
private val GridCorners = intArrayOf(16, 12, 8)
private val GridSpacings = intArrayOf(12, 9, 6)
private val GridTitleSizes = intArrayOf(14, 13, 11)
private val GridSubtitleSizes = intArrayOf(12, 11, 10)

private val TileLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

internal val StaticFraction: () -> Float = { 0f }

internal const val ArtId = "art"
internal const val ScrimId = "scrim"
internal const val TextFromId = "text_from"
internal const val TextToId = "text_to"
internal const val MetaFromId = "meta_from"
internal const val MetaToId = "meta_to"

internal fun mix(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

internal fun IntArray.lowerBound(key: Int): Int {
    var low = 0
    var high = size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (this[mid] < key) low = mid + 1 else high = mid
    }
    return low
}

internal fun IntArray.upperBound(key: Int): Int {
    var low = 0
    var high = size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (this[mid] <= key) low = mid + 1 else high = mid
    }
    return low
}

internal class TileStyle(
    val isGrid: Boolean,
    val artSize: Dp,
    val artCorner: Dp,
    val paddingH: Dp,
    val paddingV: Dp,
    val artSpacing: Dp,
    val trailingSpacing: Dp,
    val trailingReserve: Dp,
    val titleSize: TextUnit,
    val subtitleSize: TextUnit,
    val metaSize: TextUnit,
    val chipSize: TextUnit,
    val chipPaddingH: Dp,
    val chipPaddingV: Dp,
    val iconSize: Dp,
    val gridMinSize: Dp,
    val gridSpacing: Dp
) {
    val containerCorner: Dp get() = if (isGrid) artCorner else 0.dp
}

internal class TileFrame(val style: TileStyle, val width: Int, val height: Int)

private fun listLevel(mode: LibraryViewMode): Int = when (mode) {
    LibraryViewMode.LIST_NO_IMAGE -> 0
    LibraryViewMode.LIST_COMPACT -> 1
    LibraryViewMode.LIST_EXTRA_SMALL -> 2
    LibraryViewMode.LIST_SMALL -> 3
    LibraryViewMode.LIST -> 4
    LibraryViewMode.LIST_LARGE -> 5
    LibraryViewMode.LIST_BIG -> 6
    else -> 3
}

private fun gridLevel(mode: LibraryViewMode): Int = when (mode) {
    LibraryViewMode.GRID -> 0
    LibraryViewMode.GRID_SMALL -> 1
    LibraryViewMode.GRID_EXTRA_SMALL -> 2
    else -> 1
}

private fun buildTileStyle(mode: LibraryViewMode): TileStyle = if (mode.isGrid) {
    val level = gridLevel(mode)
    TileStyle(
        isGrid = true,
        artSize = 0.dp,
        artCorner = GridCorners[level].dp,
        paddingH = GridTextInset,
        paddingV = 0.dp,
        artSpacing = 0.dp,
        trailingSpacing = 0.dp,
        trailingReserve = 0.dp,
        titleSize = GridTitleSizes[level].sp,
        subtitleSize = GridSubtitleSizes[level].sp,
        metaSize = GridSubtitleSizes[level].sp,
        chipSize = GridSubtitleSizes[level].sp,
        chipPaddingH = 0.dp,
        chipPaddingV = 0.dp,
        iconSize = 32.dp,
        gridMinSize = GridMinSizes[level].dp,
        gridSpacing = GridSpacings[level].dp
    )
} else {
    val level = listLevel(mode)
    TileStyle(
        isGrid = false,
        artSize = ListArtSizes[level].dp,
        artCorner = ListArtCorners[level].dp,
        paddingH = ListPaddingH,
        paddingV = ListPaddingV[level].dp,
        artSpacing = ListArtSpacing[level].dp,
        trailingSpacing = ListTrailingSpacing[level].dp,
        trailingReserve = MoreReserve,
        titleSize = ListTitleSizes[level].sp,
        subtitleSize = ListSubtitleSizes[level].sp,
        metaSize = ListMetaSizes[level].sp,
        chipSize = ListChipSizes[level].sp,
        chipPaddingH = ListChipPaddingH[level].dp,
        chipPaddingV = ListChipPaddingV[level].dp,
        iconSize = ListIconSizes[level].dp,
        gridMinSize = 0.dp,
        gridSpacing = 0.dp
    )
}

private val TileStyles = HashMap<LibraryViewMode, TileStyle>()

internal fun tileStyleFor(mode: LibraryViewMode): TileStyle = TileStyles.getOrPut(mode) { buildTileStyle(mode) }

internal fun TextStyle.tileSized(size: TextUnit): TextStyle = copy(
    fontSize = size,
    lineHeight = (size.value * TileLineHeight).sp,
    lineHeightStyle = TileLineHeightStyle
)

private fun Density.lineHeightPx(size: TextUnit): Int = ceil((size.value * TileLineHeight).sp.toPx()).toInt()

internal fun Density.listRowHeight(style: TileStyle, titleLines: Int = 1): Int {
    val text = lineHeightPx(style.titleSize) * titleLines + ListSubtitleGap.roundToPx() + lineHeightPx(style.subtitleSize)
    val meta = lineHeightPx(style.metaSize) + MetaChipGap.roundToPx() +
        lineHeightPx(style.chipSize) + style.chipPaddingV.roundToPx() * 2
    val content = maxOf(style.artSize.roundToPx(), text, meta)
    return content + style.paddingV.roundToPx() * 2
}
