package com.jhaiian.clint.browser.delegates

import android.Manifest
import android.os.Build
import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.webview.GeolocationCallback
import com.jhaiian.clint.settings.sitepermissions.SiteDecision
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.ui.WebPermissionDialogRequest
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.browser.webview.ClintPermissionRequest as PermissionRequest
import android.net.Uri

internal class SitePermissionPrompt(
    @StringRes val title: Int,
    @StringRes val message: Int,
    @StringRes val unknownOrigin: Int
)

internal class PermissionRationale(
    @StringRes val title: Int,
    @StringRes val message: Int,
    @StringRes val negativeLabel: Int = R.string.action_deny,
    val cancelable: Boolean = true
)

private class WebPermissionSpec(
    val type: String,
    val prompt: SitePermissionPrompt,
    val systemPermissions: Array<String>,
    val rationale: PermissionRationale?
)

private val CAMERA_PROMPT = SitePermissionPrompt(R.string.camera_web_request_title, R.string.camera_web_request_message, R.string.camera_web_request_origin_unknown)

private val CAMERA = WebPermissionSpec(
    SitePermissionDatabase.TYPE_CAMERA,
    CAMERA_PROMPT,
    arrayOf(Manifest.permission.CAMERA),
    PermissionRationale(R.string.camera_permission_title, R.string.camera_permission_message)
)

private val MICROPHONE = WebPermissionSpec(
    SitePermissionDatabase.TYPE_MIC,
    SitePermissionPrompt(R.string.mic_web_request_title, R.string.mic_web_request_message, R.string.mic_web_request_origin_unknown),
    arrayOf(Manifest.permission.RECORD_AUDIO),
    PermissionRationale(R.string.voice_search_permission_title, R.string.voice_search_permission_message)
)

private val LOCATION = WebPermissionSpec(
    SitePermissionDatabase.TYPE_LOCATION,
    SitePermissionPrompt(R.string.location_web_request_title, R.string.location_web_request_message, R.string.location_web_request_origin_unknown),
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
    null
)

private val NOTIFICATION = WebPermissionSpec(
    SitePermissionDatabase.TYPE_NOTIFICATION,
    SitePermissionPrompt(R.string.notification_web_request_title, R.string.notification_web_request_message, R.string.notification_web_request_origin_unknown),
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray(),
    PermissionRationale(R.string.notification_permission_title, R.string.notification_permission_message)
)

private val CLIPBOARD = WebPermissionSpec(
    SitePermissionDatabase.TYPE_CLIPBOARD,
    SitePermissionPrompt(R.string.clipboard_web_request_title, R.string.clipboard_web_request_message, R.string.clipboard_web_request_origin_unknown),
    emptyArray(),
    null
)

internal fun siteHost(origin: String): String =
    Uri.parse(origin).host?.takeIf { it.isNotEmpty() } ?: origin.trim()

internal fun MainActivity.ensureSystemPermission(
    permissions: Array<String>,
    rationale: PermissionRationale?,
    onResult: (Boolean) -> Unit
) {
    if (permissions.isEmpty() || permissions.any { isSystemPermissionGranted(it) }) {
        onResult(true)
        return
    }
    if (rationale == null || permissions.none { shouldShowRequestPermissionRationale(it) }) {
        requestSystemPermission(*permissions, onResult = onResult)
        return
    }
    uiState.confirmDialogConfig = ConfirmDialogConfig(
        title = getString(rationale.title),
        message = getString(rationale.message),
        cancelable = rationale.cancelable,
        positiveLabel = getString(R.string.action_allow),
        onPositive = { requestSystemPermission(*permissions, onResult = onResult) },
        negativeLabel = getString(rationale.negativeLabel),
        onNegative = { onResult(false) }
    )
}

internal fun MainActivity.askSitePermission(
    types: List<String>,
    host: String,
    isIncognito: Boolean,
    prompt: SitePermissionPrompt,
    onResult: (Boolean) -> Unit
) {
    var answered = false
    fun answer(granted: Boolean, remember: Boolean) {
        if (answered) return
        answered = true
        if (remember && !isIncognito) {
            val state = if (granted) SitePermissionDatabase.STATE_ALLOW else SitePermissionDatabase.STATE_DENY
            types.forEach { SitePermissionManager.setState(this, host, it, state) }
        }
        onResult(granted)
    }
    uiState.webPermissionDialogRequest = WebPermissionDialogRequest(
        title = getString(prompt.title),
        message = getString(prompt.message, host.ifEmpty { getString(prompt.unknownOrigin) }),
        isIncognito = isIncognito,
        types = types,
        onAllow = { remember -> answer(true, remember) },
        onDeny = { remember -> answer(false, remember) }
    )
}

private fun MainActivity.resolveWebPermission(
    spec: WebPermissionSpec,
    host: String,
    isIncognito: Boolean,
    onResult: (Boolean) -> Unit
) {
    val decision = if (isIncognito) SiteDecision.ASK else SitePermissionManager.decide(this, host, spec.type)
    if (decision == SiteDecision.DENY) {
        onResult(false)
        return
    }
    val rationale = spec.rationale.takeIf { decision == SiteDecision.ASK }
    ensureSystemPermission(spec.systemPermissions, rationale) { systemGranted ->
        when {
            !systemGranted -> onResult(false)
            decision == SiteDecision.ALLOW -> onResult(true)
            else -> askSitePermission(listOf(spec.type), host, isIncognito, spec.prompt, onResult)
        }
    }
}

internal fun MainActivity.onWebPermissionRequest(request: PermissionRequest, isIncognito: Boolean) {
    val wantsCamera = PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources
    val wantsMic = PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources
    val host = siteHost(request.origin.toString())
    when {
        wantsCamera && wantsMic -> onCameraAndMicRequest(request, host, isIncognito)
        wantsCamera -> resolveWebPermission(CAMERA, host, isIncognito) { granted ->
            if (granted) request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) else request.deny()
        }
        wantsMic -> resolveWebPermission(MICROPHONE, host, isIncognito) { granted ->
            if (granted) request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else request.deny()
        }
        else -> request.deny()
    }
}

private fun MainActivity.onCameraAndMicRequest(request: PermissionRequest, host: String, isIncognito: Boolean) {
    val cameraGranted = isSystemPermissionGranted(Manifest.permission.CAMERA)
    val micGranted = isSystemPermissionGranted(Manifest.permission.RECORD_AUDIO)
    if (!isIncognito) {
        val cameraStored = SitePermissionManager.getState(this, host, SitePermissionDatabase.TYPE_CAMERA)
        val micStored = SitePermissionManager.getState(this, host, SitePermissionDatabase.TYPE_MIC)
        if (cameraStored != null && micStored != null) {
            val toGrant = buildList {
                if (cameraStored == SitePermissionDatabase.STATE_ALLOW && cameraGranted) add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
                if (micStored == SitePermissionDatabase.STATE_ALLOW && micGranted) add(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
            }
            if (toGrant.isEmpty()) request.deny() else request.grant(toGrant.toTypedArray())
            return
        }
    }
    if (!cameraGranted || !micGranted) {
        request.deny()
        return
    }
    askSitePermission(listOf(SitePermissionDatabase.TYPE_CAMERA, SitePermissionDatabase.TYPE_MIC), host, isIncognito, CAMERA_PROMPT) { granted ->
        if (granted) request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE, PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else request.deny()
    }
}

internal fun MainActivity.onWebGeolocationRequest(origin: String, isIncognito: Boolean, callback: GeolocationCallback) {
    resolveWebPermission(LOCATION, siteHost(origin), isIncognito) { granted -> callback.invoke(origin, granted, false) }
}

internal fun MainActivity.onWebNotificationRequest(origin: String, isIncognito: Boolean, onResult: (Boolean) -> Unit) {
    if (isIncognito) {
        onResult(false)
        return
    }
    resolveWebPermission(NOTIFICATION, siteHost(origin), false, onResult)
}

internal fun MainActivity.showWebClipboardPermission(webView: ClintWebView, uri: String, onResult: (Boolean) -> Unit) {
    if (webView.isPrivate || tabManager.activeTab?.webView !== webView) {
        onResult(false)
        return
    }
    resolveWebPermission(CLIPBOARD, siteHost(uri), false, onResult)
}

internal fun MainActivity.dismissWebClipboardPermission() {
    if (uiState.webPermissionDialogRequest?.types == listOf(SitePermissionDatabase.TYPE_CLIPBOARD)) {
        uiState.webPermissionDialogRequest = null
    }
}
