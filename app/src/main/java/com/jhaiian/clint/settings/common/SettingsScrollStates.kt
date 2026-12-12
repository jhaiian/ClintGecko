package com.jhaiian.clint.settings.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable

class SettingsScrollStates(initial: Map<String, Int> = emptyMap()) {
    private val states = initial.mapValuesTo(mutableMapOf()) { ScrollState(it.value) }

    fun stateFor(key: String): ScrollState = states.getOrPut(key) { ScrollState(0) }

    private fun positions(): Map<String, Int> = states.mapValues { it.value.value }

    companion object {
        val Saver: Saver<SettingsScrollStates, Any> = mapSaver(
            save = { it.positions() },
            restore = { saved -> SettingsScrollStates(saved.mapValues { it.value as Int }) }
        )
    }
}

val LocalSettingsScrollStates = compositionLocalOf<SettingsScrollStates?> { null }

val LocalSettingsScrollKey = compositionLocalOf<String?> { null }

@Composable
fun rememberSettingsScrollStates(): SettingsScrollStates =
    rememberSaveable(saver = SettingsScrollStates.Saver) { SettingsScrollStates() }

@Composable
internal fun rememberSettingsScrollState(): ScrollState {
    val states = LocalSettingsScrollStates.current
    val key = LocalSettingsScrollKey.current
    val fallback = rememberScrollState()
    return if (states != null && key != null) states.stateFor(key) else fallback
}
