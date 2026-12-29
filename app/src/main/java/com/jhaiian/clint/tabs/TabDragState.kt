package com.jhaiian.clint.tabs

import android.os.SystemClock
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

private const val MERGE_REST_MS = 250L
private const val REORDER_REST_MS = 150L
private const val MERGE_ZONE_START = 0.25f
private const val MERGE_ZONE_END = 0.75f

internal fun tabItemKey(tabId: String): String = "tab:$tabId"
internal fun groupHeaderKey(groupId: String): String = "group:$groupId"
internal fun tabCardOriginKey(tabId: String): String = "card:$tabId"
internal fun groupCardOriginKey(groupId: String): String = "groupCard:$groupId"
internal fun groupFillerKey(groupId: String, slot: Int): String = "filler:$groupId:$slot"
internal fun groupFooterKey(groupId: String): String = "footer:$groupId"

internal sealed interface DropTarget {
    data class IntoGroup(val groupId: String, val viaChip: Boolean = false) : DropTarget
    data class BesideGroup(val groupId: String, val after: Boolean) : DropTarget
    data class BesideTab(val tabId: String, val after: Boolean) : DropTarget
    data class MergeWith(val tabId: String) : DropTarget
    data object End : DropTarget
    data class Pending(val target: DropTarget) : DropTarget

    fun flipped(): DropTarget = when (this) {
        is BesideGroup -> copy(after = !after)
        is BesideTab -> copy(after = !after)
        else -> this
    }
}

@Stable
internal class TabDragState(private val gridState: LazyGridState) {
    var draggingId by mutableStateOf<String?>(null)
        private set
    var draggingGroupId by mutableStateOf<String?>(null)
        private set
    val active: Boolean get() = draggingId != null || draggingGroupId != null
    val dragDistance: Float get() = dragOffset.getDistance()
    var dragOffset by mutableStateOf(Offset.Zero)
        private set
    var originOffset: Offset = Offset.Zero
        private set
    var originSize: IntSize = IntSize.Zero
        private set

    var hoverTarget by mutableStateOf<DropTarget?>(null)
        private set

    var gridOriginInRoot: Offset = Offset.Zero
    val chipBounds = mutableMapOf<String, Rect>()
    val handleOrigins = mutableMapOf<String, Offset>()
    var collapsedGroupIds: Set<String> = emptySet()
    var columns: Int = 1
    var isRtl: Boolean = false
    var contentPadding: Float = 0f
    var topInset: Float = 0f
    var bottomInset: Float = 0f
    var restSlop: Float = 0f
    var canMergeWith: (String) -> Boolean = { false }
    private var pointerStartInRoot: Offset = Offset.Zero
    private var restTarget: DropTarget? = null
    private var restStart = 0L
    private var restAnchor = Offset.Zero

    fun start(tabId: String, touchOffset: Offset, originKey: String = tabId): Boolean {
        if (!begin(tabItemKey(tabId), originKey, touchOffset)) return false
        draggingId = tabId
        return true
    }

    fun startGroup(groupId: String, touchOffset: Offset, originKey: String = groupHeaderKey(groupId)): Boolean {
        if (!begin(groupHeaderKey(groupId), originKey, touchOffset)) return false
        draggingGroupId = groupId
        return true
    }

    private fun begin(itemKey: String, handleKey: String, touchOffset: Offset): Boolean {
        if (active) return false
        val info = gridState.layoutInfo.visibleItemsInfo.find { it.key == itemKey } ?: return false
        dragOffset = Offset.Zero
        originOffset = Offset(info.offset.x.toFloat(), info.offset.y.toFloat())
        originSize = info.size
        pointerStartInRoot = handleOrigins[handleKey]?.plus(touchOffset)
            ?: (gridOriginInRoot + paddingOffset() + originOffset + Offset(originSize.width / 2f, originSize.height / 2f))
        hoverTarget = null
        restTarget = null
        return true
    }

    fun drag(delta: Offset) {
        if (!active) return
        dragOffset += delta
        val pointer = pointerStartInRoot + dragOffset
        val inGrid = pointer - gridOriginInRoot - paddingOffset()
        val item = gridState.layoutInfo.visibleItemsInfo.firstOrNull { candidate ->
            inGrid.x >= candidate.offset.x && inGrid.x <= candidate.offset.x + candidate.size.width &&
                inGrid.y >= candidate.offset.y && inGrid.y <= candidate.offset.y + candidate.size.height
        }
        if (draggingGroupId != null) {
            hoverTarget = if (item != null) groupDragTarget(item, inGrid) else endTarget(inGrid)
            return
        }
        val target = chipBounds.entries.firstOrNull { it.value.contains(pointer) }?.let { DropTarget.IntoGroup(it.key, viaChip = true) }
            ?: if (item != null) tabDragTarget(item, inGrid) else endTarget(inGrid)
        hoverTarget = afterRest(target, pointer)
    }

    fun settleReorder() {
        val pending = (hoverTarget as? DropTarget.Pending)?.target as? DropTarget.BesideTab ?: return
        hoverTarget = pending
    }

    fun paddingOffset(): Offset = Offset(contentPadding, contentPadding + topInset)

    private fun afterRest(target: DropTarget?, pointer: Offset): DropTarget? {
        val restMs = when {
            target is DropTarget.MergeWith -> MERGE_REST_MS
            target is DropTarget.BesideTab && canMergeWith(target.tabId) -> REORDER_REST_MS
            else -> {
                restTarget = null
                return target
            }
        }
        val now = SystemClock.uptimeMillis()
        if (target == restTarget && now - restStart >= restMs) return target
        if (target != restTarget || (pointer - restAnchor).getDistance() > restSlop) {
            restTarget = target
            restStart = now
            restAnchor = pointer
        }
        return DropTarget.Pending(target)
    }

    private fun fractionFromStart(item: LazyGridItemInfo, x: Float): Float {
        val fromLeft = (x - item.offset.x) / item.size.width.coerceAtLeast(1)
        return if (isRtl) 1f - fromLeft else fromLeft
    }

    private fun groupDragTarget(item: LazyGridItemInfo, inGrid: Offset): DropTarget? {
        val key = item.key as? String ?: return null
        val xFraction = fractionFromStart(item, inGrid.x)
        val yFraction = (inGrid.y - item.offset.y) / item.size.height.coerceAtLeast(1)
        return when {
            key.startsWith("group:") -> {
                val groupId = key.removePrefix("group:")
                if (groupId == draggingGroupId) null else DropTarget.BesideGroup(groupId, after = yFraction >= 0.5f)
            }
            key.startsWith("tab:") -> {
                val fraction = if (columns > 1) xFraction else yFraction
                DropTarget.BesideTab(key.removePrefix("tab:"), after = fraction >= 0.5f)
            }
            else -> null
        }
    }

    private fun tabDragTarget(item: LazyGridItemInfo, inGrid: Offset): DropTarget? {
        val key = item.key as? String ?: return null
        return when {
            key.startsWith("group:") -> {
                val groupId = key.removePrefix("group:")
                val fraction = (inGrid.y - item.offset.y) / item.size.height.coerceAtLeast(1)
                when {
                    fraction < 0.35f -> DropTarget.BesideGroup(groupId, after = false)
                    groupId in collapsedGroupIds && fraction > 0.65f -> DropTarget.BesideGroup(groupId, after = true)
                    else -> DropTarget.IntoGroup(groupId)
                }
            }
            key.startsWith("filler:") -> DropTarget.IntoGroup(key.removePrefix("filler:").substringBefore(':'))
            key.startsWith("footer:") -> DropTarget.BesideGroup(key.removePrefix("footer:"), after = true)
            key.startsWith("tab:") -> {
                val tabId = key.removePrefix("tab:")
                if (tabId == draggingId) return null
                val xFraction = fractionFromStart(item, inGrid.x)
                val yFraction = (inGrid.y - item.offset.y) / item.size.height.coerceAtLeast(1)
                val fraction = if (columns > 1) xFraction else yFraction
                val zone = MERGE_ZONE_START..MERGE_ZONE_END
                if (canMergeWith(tabId) && yFraction in zone && (columns <= 1 || xFraction in zone)) {
                    DropTarget.MergeWith(tabId)
                } else {
                    DropTarget.BesideTab(tabId, after = fraction >= 0.5f)
                }
            }
            else -> null
        }
    }

    private fun endTarget(inGrid: Offset): DropTarget? {
        val info = gridState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return null
        if (last.index != info.totalItemsCount - 1) return null
        val belowContent = inGrid.y > last.offset.y + last.size.height
        val pastLastItem = if (isRtl) inGrid.x < last.offset.x else inGrid.x > last.offset.x + last.size.width
        val besideLastItem = inGrid.y >= last.offset.y && pastLastItem
        return if (belowContent || besideLastItem) DropTarget.End else null
    }

    fun autoScrollStep(edge: Float, maxStep: Float): Float {
        if (!active || edge <= 0f) return 0f
        if ((hoverTarget as? DropTarget.IntoGroup)?.viaChip == true) return 0f
        val y = (pointerStartInRoot + dragOffset - gridOriginInRoot).y - topInset
        val height = gridState.layoutInfo.viewportSize.height - topInset - bottomInset
        return when {
            y < edge -> {
                val depth = ((edge - y) / edge).coerceAtMost(1f)
                -maxStep * depth * depth
            }
            y > height - edge -> {
                val depth = ((y - (height - edge)) / edge).coerceAtMost(1f)
                maxStep * depth * depth
            }
            else -> 0f
        }
    }

    fun end() {
        draggingId = null
        draggingGroupId = null
        dragOffset = Offset.Zero
        hoverTarget = null
    }
}

internal fun Modifier.longPressDrag(
    dragState: TabDragState,
    haptic: HapticFeedback,
    originKey: String,
    isLifted: () -> Boolean,
    onLift: (Offset) -> Unit,
    onMove: () -> Unit,
    onDrop: () -> Unit,
    onLongPress: () -> Unit,
    onCancel: () -> Unit
): Modifier = onGloballyPositioned { dragState.handleOrigins[originKey] = it.positionInRoot() }
    .pointerInput(originKey) {
        var touchStart = Offset.Zero
        var pending = Offset.Zero
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                touchStart = offset
                pending = Offset.Zero
            },
            onDrag = { change, amount ->
                change.consume()
                if (isLifted()) {
                    dragState.drag(amount)
                    onMove()
                } else {
                    pending += amount
                    if (pending.getDistance() > viewConfiguration.touchSlop) {
                        onLift(touchStart)
                        if (isLifted()) {
                            dragState.drag(pending)
                            onMove()
                        }
                    }
                }
            },
            onDragEnd = {
                if (isLifted()) onDrop() else if (!dragState.active) onLongPress()
            },
            onDragCancel = { if (isLifted()) onCancel() }
        )
    }
