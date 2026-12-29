package com.jhaiian.clint.settings.holdmenu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.browser.sheets.HoldMenuItem
import com.jhaiian.clint.browser.sheets.HoldMenuLayout

internal class HoldMenuUiState(layout: HoldMenuLayout) {
    var centered by mutableStateOf(false)
    val items = mutableStateListOf<HoldMenuItem>()
    val hidden = mutableStateListOf<HoldMenuItem>()

    init {
        load(layout)
    }

    fun load(layout: HoldMenuLayout) {
        centered = layout.centered
        items.clear()
        items.addAll(layout.order.ifEmpty { HoldMenuItem.entries })
        hidden.clear()
        hidden.addAll(layout.hidden)
    }

    fun toggle(item: HoldMenuItem) {
        if (!hidden.remove(item)) hidden.add(item)
    }

    fun move(item: HoldMenuItem, offset: Int): Boolean {
        val section = items.filter { it.isImage == item.isImage }
        val target = section.getOrNull(section.indexOf(item) + offset) ?: return false
        val index = items.indexOf(target)
        items.remove(item)
        items.add(index, item)
        return true
    }
}
