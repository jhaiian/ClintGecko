package com.jhaiian.clint.browser.webview

import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

internal class ClintPermissionDelegate(private val view: ClintWebView) : GeckoSession.PermissionDelegate {
    override fun onContentPermissionRequest(
        session: GeckoSession,
        perm: GeckoSession.PermissionDelegate.ContentPermission
    ): GeckoResult<Int>? {
        val allow = GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
        val deny = GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
        return when (perm.permission) {
            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                val result = GeckoResult<Int>()
                val client = view.webChromeClient
                if (client == null) {
                    result.complete(deny)
                } else {
                    client.onGeolocationPermissionsShowPrompt(perm.uri, GeolocationCallback { _, ok, _ ->
                        result.complete(if (ok) allow else deny)
                    })
                }
                result
            }
            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> {
                val client = view.webChromeClient
                if (view.isPrivate || perm.privateMode || client == null) {
                    GeckoResult.fromValue(deny)
                } else {
                    val result = GeckoResult<Int>()
                    client.onNotificationPermissionRequest(perm.uri) { ok -> result.complete(if (ok) allow else deny) }
                    result
                }
            }
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE ->
                GeckoResult.fromValue(allow)
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE ->
                GeckoResult.fromValue(if (view.settings.mediaPlaybackRequiresUserGesture) deny else allow)
            GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE,
            GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS ->
                GeckoResult.fromValue(allow)
            else -> GeckoResult.fromValue(deny)
        }
    }

    override fun onAndroidPermissionsRequest(
        session: GeckoSession,
        permissions: Array<out String>?,
        callback: GeckoSession.PermissionDelegate.Callback
    ) {
        val granted = permissions.orEmpty().all {
            ContextCompat.checkSelfPermission(view.context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) callback.grant() else callback.reject()
    }

    override fun onMediaPermissionRequest(
        session: GeckoSession,
        uri: String,
        video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
        audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
        callback: GeckoSession.PermissionDelegate.MediaCallback
    ) {
        val client = view.webChromeClient
        val resources = ArrayList<String>()
        if (!video.isNullOrEmpty()) resources.add(ClintPermissionRequest.RESOURCE_VIDEO_CAPTURE)
        if (!audio.isNullOrEmpty()) resources.add(ClintPermissionRequest.RESOURCE_AUDIO_CAPTURE)
        if (client == null || resources.isEmpty()) {
            callback.reject()
            return
        }
        client.onPermissionRequest(
            ClintPermissionRequest(
                origin = Uri.parse(uri),
                resources = resources.toTypedArray(),
                onGrant = { granted ->
                    val v = if (ClintPermissionRequest.RESOURCE_VIDEO_CAPTURE in granted) video?.firstOrNull() else null
                    val a = if (ClintPermissionRequest.RESOURCE_AUDIO_CAPTURE in granted) audio?.firstOrNull() else null
                    if (v == null && a == null) callback.reject() else callback.grant(v, a)
                },
                onDeny = { callback.reject() }
            )
        )
    }

}
