package com.jhaiian.clint.settings.shortcutmanager

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.shortcuts.WebAppShortcut

internal class ShortcutReorderState(private val listState: LazyListState, private val edgePx: Float) {
    var order by mutableStateOf<List<WebAppShortcut>?>(null)
        private set
    var draggingId by mutableStateOf<String?>(null)
        private set
    private var initialOffset = 0
    private var distance by mutableFloatStateOf(0f)

    private fun itemInfo(id: String): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }

    fun translationOf(id: String): Float {
        val info = itemInfo(id) ?: return 0f
        return initialOffset + distance - info.offset
    }

    fun start(id: String, items: List<WebAppShortcut>) {
        val info = itemInfo(id) ?: return
        order = items
        draggingId = id
        initialOffset = info.offset
        distance = 0f
    }

    fun drag(delta: Float) {
        val id = draggingId ?: return
        val current = order ?: return
        distance += delta
        val dragged = itemInfo(id) ?: return
        val center = (initialOffset + distance + dragged.size / 2f).toInt()
        val target = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != id && center in it.offset until it.offset + it.size
        } ?: return
        val from = current.indexOfFirst { it.id == id }
        val to = current.indexOfFirst { it.id == target.key }
        if (from < 0 || to < 0) return
        if (from == listState.firstVisibleItemIndex || to == listState.firstVisibleItemIndex) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        order = current.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun edgeScrollStep(topInsetPx: Float): Float {
        val id = draggingId ?: return 0f
        val dragged = itemInfo(id) ?: return 0f
        val layout = listState.layoutInfo
        val start = layout.viewportStartOffset + topInsetPx
        val top = initialOffset + distance
        val bottom = top + dragged.size
        val maxStep = edgePx / 4f
        return when {
            top < start + edgePx && listState.canScrollBackward ->
                ((top - start - edgePx) / 4f).coerceAtLeast(-maxStep)
            bottom > layout.viewportEndOffset - edgePx && listState.canScrollForward ->
                ((bottom - layout.viewportEndOffset + edgePx) / 4f).coerceAtMost(maxStep)
            else -> 0f
        }
    }

    fun end(): List<String>? {
        val result = order?.map { it.id }
        order = null
        draggingId = null
        distance = 0f
        return result
    }
}
