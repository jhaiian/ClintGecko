package com.jhaiian.clint.extensions

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.dialogs.ColorPickerRequest
import com.jhaiian.clint.browser.dialogs.DateTimePickerRequest
import com.jhaiian.clint.browser.dialogs.JsDialogRequest
import com.jhaiian.clint.browser.dialogs.JsDialogType
import com.jhaiian.clint.browser.dialogs.SelectPickerRequest
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.browser.webview.UploadCache
import com.jhaiian.clint.browser.webview.choicePromptResult
import com.jhaiian.clint.browser.webview.colorPromptResult
import com.jhaiian.clint.browser.webview.dateTimePromptResult
import com.jhaiian.clint.downloads.ResponseDownloads
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.ignoreErrors
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebResponse

object ExtensionPopupHost {

    private val main = Handler(Looper.getMainLooper())

    var popup by mutableStateOf<ExtensionPopup?>(null)
        private set

    var fileRequest by mutableStateOf<ExtensionFileRequest?>(null)
        private set

    var dialog by mutableStateOf<JsDialogRequest?>(null)
        private set

    var selectRequest by mutableStateOf<SelectPickerRequest?>(null)
        private set

    var dateTimeRequest by mutableStateOf<DateTimePickerRequest?>(null)
        private set

    var colorRequest by mutableStateOf<ColorPickerRequest?>(null)
        private set

    fun open(extension: WebExtension, isOptionsPage: Boolean): GeckoResult<GeckoSession> {
        close()
        val session = GeckoSession()
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCloseRequest(session: GeckoSession) {
                close()
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                saveDownload(response)
            }
        }
        session.promptDelegate = promptDelegate
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStop(session: GeckoSession, success: Boolean) {
                popup?.takeIf { it.session === session }?.loaded = true
            }
        }
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                ClintExtensions.openInTab(uri)
                close()
                return null
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny>? {
                val target = request.uri
                if (target.startsWith("http://") || target.startsWith("https://")) {
                    ClintExtensions.openInTab(target)
                    close()
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
        }
        session.open(ClintGecko.runtime)
        session.setActive(true)
        session.setFocused(true)
        val style = if (isOptionsPage) {
            ExtensionPopupStyle.FULL_SCREEN
        } else {
            PreferenceManager.getDefaultSharedPreferences(ClintExtensions.appContext)[ExtensionPrefs.POPUP_STYLE]
        }
        popup = ExtensionPopup(extension.id, extension.metaData.name ?: extension.id, session, style, isOptionsPage)
        return GeckoResult.fromValue(session)
    }

    fun close() {
        val current = popup ?: return
        popup = null
        finishFilePick(emptyList())
        dialog?.cancel()
        dialog = null
        selectRequest?.let(::dismissSelect)
        dateTimeRequest?.let(::dismissDateTime)
        colorRequest?.let(::dismissColor)
        main.postDelayed({ ignoreErrors { current.session.close() } }, 400)
    }

    fun finishFilePick(uris: List<Uri>) {
        val request = fileRequest ?: return
        fileRequest = null
        request.onResult(uris)
    }

    fun dismissDialog(request: JsDialogRequest) {
        request.cancel()
        if (dialog === request) dialog = null
    }

    fun dismissSelect(request: SelectPickerRequest) {
        request.onCancel()
        if (selectRequest === request) selectRequest = null
    }

    fun dismissDateTime(request: DateTimePickerRequest) {
        request.finish(null)
        if (dateTimeRequest === request) dateTimeRequest = null
    }

    fun dismissColor(request: ColorPickerRequest) {
        request.finish(null)
        if (colorRequest === request) colorRequest = null
    }

    private fun pickerMimeTypes(raw: Array<String>?): Array<String> {
        val types = raw.orEmpty().mapNotNull { token ->
            val value = token.trim().lowercase()
            when {
                value.isEmpty() -> null
                value.startsWith(".") -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(value.removePrefix(".")) ?: "*/*"
                value.contains('/') -> value
                else -> "*/*"
            }
        }.distinct()
        return if (types.isEmpty() || "*/*" in types) arrayOf("*/*") else types.toTypedArray()
    }

    private fun saveDownload(response: WebResponse) {
        val uri = response.uri
        if (!ResponseDownloads.isInline(uri) && (uri.startsWith("http://", true) || uri.startsWith("https://", true))) {
            ignoreErrors { response.body?.close() }
            ClintExtensions.openInTab(uri)
            return
        }
        if (!ResponseDownloads.save(ClintExtensions.currentActivityContext(), response)) ClintExtensions.toast(R.string.download_response_failed)
    }

    private val promptDelegate = object : GeckoSession.PromptDelegate {
        private fun showDialog(
            session: GeckoSession,
            type: JsDialogType,
            message: String?,
            default: String,
            onConfirm: (String) -> Unit,
            onCancel: () -> Unit
        ) {
            val current = popup
            if (current == null || current.session !== session) {
                onCancel()
                return
            }
            dialog?.cancel()
            dialog = JsDialogRequest(type, current.title, message.orEmpty(), default, onConfirm, onCancel)
        }

        override fun onAlertPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.AlertPrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
            showDialog(session, JsDialogType.Alert, prompt.message, "", { result.complete(prompt.dismiss()) }, { result.complete(prompt.dismiss()) })
            return result
        }

        override fun onButtonPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ButtonPrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
            showDialog(
                session, JsDialogType.Confirm, prompt.message, "",
                { result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)) },
                { result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
            )
            return result
        }

        override fun onTextPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.TextPrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
            showDialog(
                session, JsDialogType.Prompt, prompt.message, prompt.defaultValue.orEmpty(),
                { value -> result.complete(prompt.confirm(value)) },
                { result.complete(prompt.dismiss()) }
            )
            return result
        }

        override fun onChoicePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ChoicePrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            if (popup?.session !== session) return null
            return choicePromptResult(prompt) { title, options, multiple, onConfirm, onCancel ->
                selectRequest?.let { dismissSelect(it) }
                selectRequest = SelectPickerRequest(System.nanoTime().toString(), title, options, multiple, onConfirm, onCancel)
            }
        }

        override fun onDateTimePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.DateTimePrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            if (popup?.session !== session) return null
            return dateTimePromptResult(prompt) { request ->
                dateTimeRequest?.let { dismissDateTime(it) }
                dateTimeRequest = request
            }
        }

        override fun onColorPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ColorPrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            if (popup?.session !== session) return null
            return colorPromptResult(prompt) { request ->
                colorRequest?.let { dismissColor(it) }
                colorRequest = request
            }
        }

        override fun onFilePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.FilePrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            val current = popup
            if (current == null || current.session !== session) return GeckoResult.fromValue(prompt.dismiss())
            val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
            val multiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
            finishFilePick(emptyList())
            fileRequest = ExtensionFileRequest(pickerMimeTypes(prompt.mimeTypes), multiple) { uris ->
                if (uris.isEmpty()) {
                    result.complete(prompt.dismiss())
                } else {
                    UploadCache.copyAsync(ClintExtensions.appContext, uris.toTypedArray()) { files ->
                        when {
                            files.isEmpty() -> {
                                ClintExtensions.toast(R.string.ext_toast_file_failed)
                                result.complete(prompt.dismiss())
                            }
                            multiple -> result.complete(prompt.confirm(ClintExtensions.appContext, files))
                            else -> result.complete(prompt.confirm(ClintExtensions.appContext, files[0]))
                        }
                    }
                }
            }
            return result
        }
    }
}
