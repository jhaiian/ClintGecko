package com.jhaiian.clint.extensions

import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jhaiian.clint.parental.ParentalGateRequest

sealed class ExtensionPrompt(
    val extension: WebExtension,
    val permissions: List<String>,
    val origins: List<String>,
    val dataCollection: List<String>
) {
    val name: String get() = extension.metaData.name?.takeIf { it.isNotBlank() } ?: extension.id

    class Install(
        extension: WebExtension,
        permissions: List<String>,
        origins: List<String>,
        dataCollection: List<String>,
        val result: GeckoResult<WebExtension.PermissionPromptResponse>
    ) : ExtensionPrompt(extension, permissions, origins, dataCollection)

    class Update(
        extension: WebExtension,
        permissions: List<String>,
        origins: List<String>,
        dataCollection: List<String>,
        val result: GeckoResult<AllowOrDeny>
    ) : ExtensionPrompt(extension, permissions, origins, dataCollection)

    class Optional(
        extension: WebExtension,
        permissions: List<String>,
        origins: List<String>,
        dataCollection: List<String>,
        val result: GeckoResult<AllowOrDeny>
    ) : ExtensionPrompt(extension, permissions, origins, dataCollection)
}

class UnsignedInstallRequest(val uri: String) {
    val fileName: String
        get() = runCatching { Uri.decode(uri.substringBefore('#').substringBefore('?').substringAfterLast('/')) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: uri
}

class ExtensionPopup(
    val extensionId: String,
    val title: String,
    val session: GeckoSession,
    val style: ExtensionPopupStyle,
    val isOptionsPage: Boolean
) {
    var loaded by mutableStateOf(false)
}

class ExtensionFileRequest(
    val mimeTypes: Array<String>,
    val multiple: Boolean,
    val onResult: (List<Uri>) -> Unit
) {
    var launched = false
}

sealed interface ExtensionModal {
    data class Permission(val prompt: ExtensionPrompt) : ExtensionModal
    data class Unsigned(val request: UnsignedInstallRequest) : ExtensionModal
    data class Gate(val request: ParentalGateRequest) : ExtensionModal
}
