package com.jhaiian.clint.settings.devtools

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class DevToolsUiState(
    initialEnabled: Boolean,
    initialPreserveLog: Boolean,
    initialRemoteDebugging: Boolean
) {
    var enabled by mutableStateOf(initialEnabled)
    var preserveLog by mutableStateOf(initialPreserveLog)
    var remoteDebugging by mutableStateOf(initialRemoteDebugging)
    var remoteDebuggingConfirmOpen by mutableStateOf(false)
}
