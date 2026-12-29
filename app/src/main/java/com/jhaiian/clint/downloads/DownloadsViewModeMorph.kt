package com.jhaiian.clint.downloads

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt

internal class MorphSession<T>(
    val tiles: List<T>,
    val anchorIndex: Int,
    val anchorViewportY: Float
)

internal class ModeGeometry(
    val style: TileStyle,
    val count: Int,
    val columns: Int,
    val horizontalPadding: Int,
    val topPadding: Int,
    private val columnWidths: IntArray,
    private val columnLefts: IntArray,
    val rowHeight: Int,
    private val lineHeight: Int,
    private val itemTops: IntArray,
    private val itemColumns: IntArray,
    private val sectionTops: IntArray,
    private val sectionHeight: Int,
    private val lazyTops: IntArray,
    private val maxScroll: Int,
    private val viewportHeight: Int
) {
    val isGrid: Boolean get() = style.isGrid
    val rowWidth: Int get() = columnWidths[0]

    fun itemLeft(index: Int): Int = columnLefts[itemColumns[index]]

    fun itemWidth(index: Int): Int = columnWidths[itemColumns[index]]

    fun itemHeight(index: Int): Int = if (isGrid) columnWidths[itemColumns[index]] else rowHeight

    fun itemTop(index: Int): Int = itemTops[index]

    fun sectionTop(section: Int): Int = sectionTops[section]

    fun sectionVisible(section: Int, scroll: Float): Boolean {
        val top = sectionTops[section]
        return top + sectionHeight > scroll && top < scroll + viewportHeight
    }

    fun contentTopOf(anchor: Int): Int = if (anchor < 0 || count == 0) 0 else itemTops[anchor.coerceAtMost(count - 1)]

    fun scrollFor(session: MorphSession<*>): Float =
        (contentTopOf(session.anchorIndex) - session.anchorViewportY).coerceIn(0f, maxScroll.toFloat())

    fun anchorAt(scroll: Int): Int {
        val top = scroll + topPadding
        if (count == 0 || top < itemTops[0]) return -1
        return itemTops.upperBound(top - lineHeight).coerceAtMost(count - 1)
    }

    fun scrollFromLazy(index: Int, offset: Int): Int = lazyTops[index.coerceIn(0, lazyTops.lastIndex)] + offset

    fun lazyPosition(scroll: Int): Pair<Int, Int> {
        val last = (lazyTops.upperBound(scroll) - 1).coerceAtLeast(0)
        val top = lazyTops[last]
        return lazyTops.lowerBound(top) to (scroll - top)
    }

    fun visibleRange(scroll: Float): IntRange {
        if (count == 0) return IntRange.EMPTY
        val first = itemTops.upperBound(floor(scroll).toInt() - lineHeight)
        val last = itemTops.lowerBound(ceil(scroll + viewportHeight).toInt()) - 1
        return if (first > last) IntRange.EMPTY else first..last
    }
}

internal fun computeModeGeometry(
    mode: LibraryViewMode,
    viewportWidth: Int,
    viewportHeight: Int,
    bottomPadding: Int,
    sectionCounts: List<Int>,
    hasHeaders: Boolean,
    density: Density,
    titleLines: Int = 1,
    sectionHeaderHeight: Dp = LibrarySectionHeaderHeight,
    topPadding: Int = 0
): ModeGeometry = with(density) {
    val style = tileStyleFor(mode)
    val summaryHeight = LibrarySummaryHeight.roundToPx()
    val headerHeight = sectionHeaderHeight.roundToPx()
    val count = sectionCounts.sum()
    val columns: Int
    val padding: Int
    val spacing: Int
    val widths: IntArray
    val lefts: IntArray
    val itemHeight: Int
    if (style.isGrid) {
        padding = GridHorizontalPadding.roundToPx()
        spacing = style.gridSpacing.roundToPx()
        val available = (viewportWidth - padding * 2).coerceAtLeast(1)
        columns = ((available + spacing) / (style.gridMinSize.roundToPx() + spacing)).coerceAtLeast(1)
        val withoutSpacing = (available - spacing * (columns - 1)).coerceAtLeast(0)
        val slot = withoutSpacing / columns
        val remaining = withoutSpacing % columns
        widths = IntArray(columns) { slot + if (it < remaining) 1 else 0 }
        lefts = IntArray(columns)
        var x = padding
        for (column in 0 until columns) {
            lefts[column] = x
            x += widths[column] + spacing
        }
        itemHeight = widths[0]
    } else {
        padding = 0
        spacing = 0
        columns = 1
        widths = intArrayOf(viewportWidth.coerceAtLeast(1))
        lefts = intArrayOf(0)
        itemHeight = listRowHeight(style, titleLines).coerceAtLeast(1)
    }
    val itemTops = IntArray(count)
    val itemColumns = IntArray(count)
    val sectionTops = IntArray(sectionCounts.size)
    val lazyTops = IntArray(1 + (if (hasHeaders) sectionCounts.size else 0) + count)
    var y = topPadding
    var lazy = 0
    var item = 0
    lazyTops[lazy++] = 0
    y += summaryHeight + spacing
    sectionCounts.forEachIndexed { section, sectionCount ->
        if (hasHeaders) {
            sectionTops[section] = y
            lazyTops[lazy++] = y - topPadding
            y += headerHeight + spacing
        }
        var placed = 0
        while (placed < sectionCount) {
            val inLine = minOf(columns, sectionCount - placed)
            for (column in 0 until inLine) {
                itemTops[item] = y
                itemColumns[item] = column
                lazyTops[lazy++] = y - topPadding
                item++
            }
            placed += inLine
            y += itemHeight + spacing
        }
    }
    val content = (y - spacing).coerceAtLeast(0) + bottomPadding
    ModeGeometry(
        style = style,
        count = count,
        columns = columns,
        horizontalPadding = padding,
        topPadding = topPadding,
        columnWidths = widths,
        columnLefts = lefts,
        rowHeight = itemHeight,
        lineHeight = itemHeight,
        itemTops = itemTops,
        itemColumns = itemColumns,
        sectionTops = sectionTops,
        sectionHeight = headerHeight,
        lazyTops = lazyTops,
        maxScroll = (content - viewportHeight).coerceAtLeast(0),
        viewportHeight = viewportHeight
    )
}

@Stable
internal class ViewModeMorphState<T>(private val scope: CoroutineScope) {
    var session by mutableStateOf<MorphSession<T>?>(null)
        private set
    var fromMode by mutableStateOf(LibraryViewMode.Default)
        private set
    var toMode by mutableStateOf(LibraryViewMode.Default)
        private set
    var fraction by mutableFloatStateOf(0f)
        private set

    var pinchEnabled = true
    var currentMode: () -> LibraryViewMode = { LibraryViewMode.Default }
    var captureSession: () -> MorphSession<T>? = { null }
    var commit: suspend (LibraryViewMode) -> Unit = {}
    var onStep: () -> Unit = {}

    private val maxIndex = LibraryViewMode.entries.size - 1
    private var position = 0f
    private var lastStep = 0
    private var directMorph = false
    private var job: Job? = null
    private val samples = ArrayDeque<Pair<Long, Float>>()

    fun startPinch(): Boolean {
        if (directMorph) return false
        if (session == null && !pinchEnabled) return false
        job?.cancel()
        job = null
        if (session == null) {
            val captured = captureSession() ?: return false
            session = captured
            position = currentMode().ordinal.toFloat()
            lastStep = position.roundToInt()
            applyPosition()
        }
        samples.clear()
        return true
    }

    fun pinchBy(zoom: Float, timeMillis: Long) {
        if (session == null || directMorph || zoom <= 0f) return
        position = (position - ln(zoom) / ln(PinchStepScale)).coerceIn(0f, maxIndex.toFloat())
        samples.addLast(timeMillis to position)
        while (samples.size > 2 && timeMillis - samples.first().first > VelocityWindowMillis) {
            samples.removeFirst()
        }
        applyPosition()
    }

    fun endPinch(timeMillis: Long) {
        if (session == null || directMorph) return
        val velocity = pinchVelocity(timeMillis)
        val nearest = position.roundToInt()
        val target = (position + velocity * FlingProjectionSeconds).roundToInt()
            .coerceIn(nearest - 1, nearest + 1)
            .coerceIn(0, maxIndex)
        val start = position
        job = scope.launch {
            animate(
                initialValue = start,
                targetValue = target.toFloat(),
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            ) { value, _ ->
                position = value.coerceIn(0f, maxIndex.toFloat())
                applyPosition()
            }
            position = target.toFloat()
            applyPosition()
            finish(LibraryViewMode.entries[target])
        }
    }

    fun morphTo(target: LibraryViewMode): Boolean {
        if (session != null) return true
        val from = currentMode()
        if (from == target) return true
        val captured = captureSession() ?: return false
        session = captured
        directMorph = true
        fromMode = from
        toMode = target
        fraction = 0f
        job = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 240f)
            ) { value, _ ->
                fraction = value.coerceIn(0f, 1f)
            }
            fraction = 1f
            finish(target)
        }
        return true
    }

    private suspend fun finish(mode: LibraryViewMode) {
        commit(mode)
        withFrameNanos { }
        withFrameNanos { }
        session = null
        directMorph = false
        position = mode.ordinal.toFloat()
    }

    private fun pinchVelocity(timeMillis: Long): Float {
        if (samples.size < 2) return 0f
        val first = samples.first()
        val last = samples.last()
        if (timeMillis - last.first > VelocityWindowMillis) return 0f
        val seconds = (last.first - first.first) / 1000f
        return if (seconds > 0f) (last.second - first.second) / seconds else 0f
    }

    private fun applyPosition() {
        val lower = floor(position).toInt().coerceIn(0, maxIndex - 1)
        fromMode = LibraryViewMode.entries[lower]
        toMode = LibraryViewMode.entries[lower + 1]
        fraction = (position - lower).coerceIn(0f, 1f)
        val step = position.roundToInt()
        if (step != lastStep) {
            lastStep = step
            onStep()
        }
    }
}

internal fun Modifier.viewModePinch(morph: ViewModeMorphState<*>): Modifier = pointerInput(morph) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var pinching = false
        var lastTime = 0L
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.count { it.pressed }
            lastTime = event.changes.firstOrNull()?.uptimeMillis ?: lastTime
            if (!pinching && pressed >= 2) {
                pinching = morph.startPinch()
            }
            if (pinching) {
                if (pressed >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) morph.pinchBy(zoom, lastTime)
                }
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
        if (pinching) morph.endPinch(lastTime)
    }
}

@Composable
internal fun <T> ViewModeMorphOverlay(
    morph: ViewModeMorphState<T>,
    session: MorphSession<T>,
    geometries: Map<LibraryViewMode, ModeGeometry>,
    itemKey: (T) -> Any,
    isSelected: (T) -> Boolean,
    sectionCount: Int,
    summary: @Composable () -> Unit,
    sectionHeader: @Composable (Int) -> Unit,
    tile: @Composable (T, Boolean, TileFrame, TileFrame?, () -> Float, Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    val fromGeometry = geometries.getValue(morph.fromMode)
    val toGeometry = geometries.getValue(morph.toMode)
    val fromScroll = fromGeometry.scrollFor(session)
    val toScroll = toGeometry.scrollFor(session)
    val fromRange = fromGeometry.visibleRange(fromScroll)
    val toRange = toGeometry.visibleRange(toScroll)
    val tiles = session.tiles
    val fraction: () -> Float = { morph.fraction }
    val ordered = remember(fromRange, toRange) {
        val fading = (fromRange.toList() + toRange.toList())
            .distinct()
            .filter { (it in fromRange) != (it in toRange) }
        val moving = fromRange.filter { it in toRange }
        fading + moving
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, fromGeometry.topPadding + mix(-fromScroll, -toScroll, morph.fraction).roundToInt()) }
        ) {
            summary()
        }
        for (section in 0 until sectionCount) {
            if (!fromGeometry.sectionVisible(section, fromScroll) && !toGeometry.sectionVisible(section, toScroll)) continue
            val fromTop = fromGeometry.sectionTop(section) - fromScroll
            val toTop = toGeometry.sectionTop(section) - toScroll
            key(section) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, mix(fromTop, toTop, morph.fraction).roundToInt()) }
                ) {
                    sectionHeader(section)
                }
            }
        }
        for (index in ordered) {
            val item = tiles.getOrNull(index) ?: continue
            val selected = isSelected(item)
            val inFrom = index in fromRange
            val inTo = index in toRange
            key(itemKey(item)) {
                if (inFrom && inTo) {
                    val fromX = fromGeometry.itemLeft(index).toFloat()
                    val fromY = fromGeometry.itemTop(index) - fromScroll
                    val fromWidth = fromGeometry.itemWidth(index)
                    val fromHeight = fromGeometry.itemHeight(index)
                    val toX = toGeometry.itemLeft(index).toFloat()
                    val toY = toGeometry.itemTop(index) - toScroll
                    val toWidth = toGeometry.itemWidth(index)
                    val toHeight = toGeometry.itemHeight(index)
                    tile(
                        item,
                        selected,
                        TileFrame(fromGeometry.style, fromWidth, fromHeight),
                        TileFrame(toGeometry.style, toWidth, toHeight),
                        fraction,
                        Modifier.layout { measurable, constraints ->
                            val t = morph.fraction
                            val placeable = measurable.measure(
                                Constraints.fixed(
                                    mix(fromWidth.toFloat(), toWidth.toFloat(), t).roundToInt().coerceAtLeast(0),
                                    mix(fromHeight.toFloat(), toHeight.toFloat(), t).roundToInt().coerceAtLeast(0)
                                )
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.placeRelative(mix(fromX, toX, t).roundToInt(), mix(fromY, toY, t).roundToInt())
                            }
                        }
                    )
                } else {
                    val geometry = if (inFrom) fromGeometry else toGeometry
                    val scroll = if (inFrom) fromScroll else toScroll
                    val x = geometry.itemLeft(index)
                    val y = (geometry.itemTop(index) - scroll).roundToInt()
                    val width = geometry.itemWidth(index)
                    val height = geometry.itemHeight(index)
                    tile(
                        item,
                        selected,
                        TileFrame(geometry.style, width, height),
                        null,
                        StaticFraction,
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(Constraints.fixed(width, height))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.placeRelativeWithLayer(x, y) {
                                    val t = morph.fraction
                                    val visibility = if (inFrom) 1f - t else t
                                    alpha = visibility
                                    scaleX = 0.92f + 0.08f * visibility
                                    scaleY = 0.92f + 0.08f * visibility
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
