package com.jhaiian.clint.browser.delegates

import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.dialogs.PopupAlertRequest
import com.jhaiian.clint.browser.webview.ClintPopupWindow
import com.jhaiian.clint.browser.webview.isSameOriginUrl
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.ui.showClintDestinationSnackbar
import android.net.Uri

internal fun MainActivity.showPopupAlertDialog(popup: ClintPopupWindow, isIncognito: Boolean, sourceTabId: String? = null) {
    if (uiState.isFullscreen) {
        popup.decline()
        return
    }
    val newUrl = popup.url
    val sourceTab = tabManager.find(sourceTabId) ?: tabManager.activeTab
    val sourceUrl = sourceTab?.webView?.url
    val sourceHost = sourceUrl
        ?.let { Uri.parse(it).host?.takeIf { h -> h.isNotEmpty() } ?: it }
        ?: getString(R.string.popup_alert_source_unknown)

    val onAllow: () -> Unit = {
        val uri = Uri.parse(newUrl)
        val activeWebView = tabManager.activeTab?.webView
        val client = activeWebView?.webViewClient
        if (client != null && client.openPopupInApp(activeWebView, uri)) {
            popup.decline()
        } else {
            openNewTab(isIncognito = isIncognito, url = newUrl, openerTabId = sourceTabId, popupWindow = popup)
        }
    }

    val popupsAllowed = sourceTab?.isIncognito == false && SitePermissionManager.isPopupsAllowed(this, sourceUrl)

    if (popup.skipPrompt || popupsAllowed || isSameOriginUrl(sourceUrl, newUrl)) {
        onAllow()
        return
    }

    if (sourceTab?.isIncognito == false && SitePermissionManager.isPopupsBlocked(this, sourceUrl)) {
        popup.decline()
        return
    }

    uiState.popupAlertRequest?.let { previous -> previous.onDeny(false) }
    if (prefs.getString("popup_alert_style", "dialog") == "snackbar") {
        uiState.popupAlertRequest = null
        showClintDestinationSnackbar(
            message = getString(R.string.popup_alert_snackbar_message, sourceHost),
            destination = newUrl,
            actionLabel = getString(R.string.popup_alert_snackbar_action),
            onAction = onAllow,
            onDismissed = { popup.decline() }
        )
        return
    }

    val rememberedHost = sourceUrl?.takeIf { sourceTab?.isIncognito == false }
        ?.let { Uri.parse(it).host }
        ?.takeIf { it.isNotEmpty() }
    uiState.popupAlertRequest = PopupAlertRequest(
        sourceHost = sourceHost,
        newUrl = newUrl,
        showRemember = rememberedHost != null,
        onAllow = { remember ->
            if (remember && rememberedHost != null) setSiteInfoPopupsAllowed(rememberedHost, true)
            onAllow()
        },
        onDeny = { remember ->
            if (remember && rememberedHost != null) {
                SitePermissionManager.setState(this, rememberedHost, SitePermissionDatabase.TYPE_POPUPS, SitePermissionDatabase.STATE_DENY)
            }
            popup.decline()
        }
    )
}
