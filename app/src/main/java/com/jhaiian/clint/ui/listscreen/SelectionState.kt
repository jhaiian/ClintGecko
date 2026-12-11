package com.jhaiian.clint.ui.listscreen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

open class SelectionState<K> {
    var selectedKeys by mutableStateOf<Set<K>>(emptySet())
        private set
    var isInSelectionMode by mutableStateOf(false)
        private set
    val selectedCount: Int get() = selectedKeys.size

    fun enterSelectionWith(key: K) {
        isInSelectionMode = true
        selectedKeys = selectedKeys + key
    }

    fun toggleSelection(key: K) = updateSelection(if (key in selectedKeys) selectedKeys - key else selectedKeys + key)

    fun deselect(key: K) = updateSelection(selectedKeys - key)

    fun selectAll(keys: Collection<K>) {
        selectedKeys = selectedKeys + keys
    }

    fun invertSelection(keys: Collection<K>) {
        val inView = keys.toSet()
        updateSelection((selectedKeys - inView) + (inView - selectedKeys))
    }

    fun deselectAll() {
        selectedKeys = emptySet()
    }

    fun exitSelectionMode() {
        isInSelectionMode = false
        selectedKeys = emptySet()
    }

    private fun updateSelection(keys: Set<K>) {
        selectedKeys = keys
        if (keys.isEmpty()) isInSelectionMode = false
    }
}
