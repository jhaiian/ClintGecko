package com.jhaiian.clint.browser.webview

import android.net.Uri
import android.webkit.ValueCallback
import com.jhaiian.clint.browser.dialogs.ColorPickerRequest
import com.jhaiian.clint.browser.dialogs.DateTimePickerRequest
import com.jhaiian.clint.browser.dialogs.DateTimePickerType
import com.jhaiian.clint.browser.dialogs.JsDialogType
import com.jhaiian.clint.browser.dialogs.SelectPickerOption
import java.util.concurrent.atomic.AtomicBoolean
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

internal class ClintPromptDelegate(private val view: ClintWebView) : GeckoSession.PromptDelegate {
    private fun dialog(
        type: JsDialogType,
        message: String?,
        default: String,
        onConfirm: (String) -> Unit,
        onCancel: () -> Unit
    ) {
        val client = view.webChromeClient
        if (client == null) {
            onCancel()
            return
        }
        client.dispatchJsDialog(type, view.url.orEmpty(), message.orEmpty(), default, onConfirm, onCancel)
    }

    override fun onAlertPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.AlertPrompt): GeckoResult<PromptResponse>? {
        val result = GeckoResult<PromptResponse>()
        dialog(JsDialogType.Alert, prompt.message, "", { result.complete(prompt.dismiss()) }, { result.complete(prompt.dismiss()) })
        return result
    }

    override fun onButtonPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ButtonPrompt): GeckoResult<PromptResponse>? {
        val result = GeckoResult<PromptResponse>()
        dialog(
            JsDialogType.Confirm, prompt.message, "",
            { result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)) },
            { result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
        )
        return result
    }

    override fun onTextPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.TextPrompt): GeckoResult<PromptResponse>? {
        val result = GeckoResult<PromptResponse>()
        dialog(
            JsDialogType.Prompt, prompt.message, prompt.defaultValue.orEmpty(),
            { value -> result.complete(prompt.confirm(value)) },
            { result.complete(prompt.dismiss()) }
        )
        return result
    }

    override fun onBeforeUnloadPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt): GeckoResult<PromptResponse>? {
        val result = GeckoResult<PromptResponse>()
        dialog(
            JsDialogType.BeforeUnload, prompt.title, "",
            { result.complete(prompt.confirm(AllowOrDeny.ALLOW)) },
            { result.complete(prompt.confirm(AllowOrDeny.DENY)) }
        )
        return result
    }

    override fun onPopupPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.PopupPrompt): GeckoResult<PromptResponse>? =
        GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW))

    override fun onAuthPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.AuthPrompt): GeckoResult<PromptResponse>? {
        val result = GeckoResult<PromptResponse>()
        val client = view.webViewClient
        if (client == null) {
            result.complete(prompt.dismiss())
            return result
        }
        val host = runCatching { Uri.parse(prompt.authOptions.uri).host }.getOrNull() ?: view.url.orEmpty()
        client.onAuthRequest(
            view, host, prompt.message,
            { user, pass -> result.complete(prompt.confirm(user, pass)) },
            { result.complete(prompt.dismiss()) }
        )
        return result
    }

    override fun onChoicePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ChoicePrompt): GeckoResult<PromptResponse>? =
        view.selectPromptHandler?.let { choicePromptResult(prompt, it) }

    override fun onDateTimePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.DateTimePrompt): GeckoResult<PromptResponse>? =
        view.dateTimePromptHandler?.let { dateTimePromptResult(prompt, it) }

    override fun onColorPrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ColorPrompt): GeckoResult<PromptResponse>? =
        view.colorPromptHandler?.let { colorPromptResult(prompt, it) }

    override fun onSharePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.SharePrompt): GeckoResult<PromptResponse>? {
        val opened = WebShare.open(view.context, prompt.title, prompt.text, prompt.uri)
        val outcome = if (opened) GeckoSession.PromptDelegate.SharePrompt.Result.SUCCESS else GeckoSession.PromptDelegate.SharePrompt.Result.FAILURE
        return GeckoResult.fromValue(prompt.confirm(outcome))
    }

    override fun onFilePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.FilePrompt): GeckoResult<PromptResponse>? {
        val result = GeckoResult<PromptResponse>()
        val client = view.webChromeClient
        val multiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
        val callback = ValueCallback<Array<Uri>> { uris ->
            if (uris == null || uris.isEmpty()) {
                result.complete(prompt.dismiss())
                return@ValueCallback
            }
            UploadCache.copyAsync(view.context, uris) { files ->
                when {
                    files.isEmpty() -> result.complete(prompt.dismiss())
                    multiple -> result.complete(prompt.confirm(view.context, files))
                    else -> result.complete(prompt.confirm(view.context, files[0]))
                }
            }
        }
        val params = FileChooserParams(
            prompt.mimeTypes?.let { arrayOf(*it) },
            if (multiple) FileChooserParams.MODE_OPEN_MULTIPLE else FileChooserParams.MODE_OPEN,
            prompt.capture != GeckoSession.PromptDelegate.FilePrompt.Capture.NONE
        )
        if (client == null || !client.onShowFileChooser(callback, params)) callback.onReceiveValue(null)
        return result
    }

}

internal fun choicePromptResult(
    prompt: GeckoSession.PromptDelegate.ChoicePrompt,
    show: (String, List<SelectPickerOption>, Boolean, (List<String>) -> Unit, () -> Unit) -> Unit
): GeckoResult<PromptResponse>? {
    if (prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MENU) return null
    val multiple = prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE
    val options = ArrayList<SelectPickerOption>()
    for (choice in prompt.choices) {
        val children = choice.items
        if (children != null && children.isNotEmpty()) {
            for (child in children) {
                if (child.separator) continue
                options.add(SelectPickerOption(child.id, child.label.orEmpty(), child.selected, child.disabled || choice.disabled, choice.label.orEmpty()))
            }
        } else if (!choice.separator) {
            options.add(SelectPickerOption(choice.id, choice.label.orEmpty(), choice.selected, choice.disabled, null))
        }
    }
    if (options.isEmpty()) return null
    val result = GeckoResult<PromptResponse>()
    val finished = AtomicBoolean(false)
    show(
        prompt.title.orEmpty(),
        options,
        multiple,
        { values ->
            if (finished.compareAndSet(false, true)) {
                result.complete(
                    when {
                        multiple -> prompt.confirm(values.toTypedArray())
                        values.isNotEmpty() -> prompt.confirm(values[0])
                        else -> prompt.dismiss()
                    }
                )
            }
        },
        {
            if (finished.compareAndSet(false, true)) result.complete(prompt.dismiss())
        }
    )
    return result
}

internal fun dateTimePromptResult(
    prompt: GeckoSession.PromptDelegate.DateTimePrompt,
    show: (DateTimePickerRequest) -> Unit
): GeckoResult<PromptResponse>? {
    val type = DateTimePickerType.fromPromptType(prompt.type) ?: return null
    val result = GeckoResult<PromptResponse>()
    show(DateTimePickerRequest(type, prompt.defaultValue.orEmpty()) { picked ->
        result.complete(
            if (picked == null) prompt.dismiss()
            else prompt.confirm(clampToRange(picked, prompt.minValue.orEmpty(), prompt.maxValue.orEmpty()))
        )
    })
    return result
}

internal fun colorPromptResult(
    prompt: GeckoSession.PromptDelegate.ColorPrompt,
    show: (ColorPickerRequest) -> Unit
): GeckoResult<PromptResponse> {
    val result = GeckoResult<PromptResponse>()
    show(ColorPickerRequest(prompt.defaultValue.orEmpty()) { picked ->
        result.complete(if (picked == null) prompt.dismiss() else prompt.confirm(picked))
    })
    return result
}

private fun clampToRange(value: String, min: String, max: String): String = when {
    min.isNotEmpty() && max.isNotEmpty() && min > max -> value
    min.isNotEmpty() && value < min -> min
    max.isNotEmpty() && value > max -> max
    else -> value
}
