package com.jhaiian.clint.browser.desktop

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.home.CLINT_HOME_HOST
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.settings.desktopmode.DesktopModeActivity
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.util.registeredDomain

internal interface DesktopSiteChoices {
    val remembersSites: Boolean
    fun isSaved(host: String): Boolean
    fun save(host: String)
    fun forget(host: String)
}

internal class SitePermissionDesktopChoices(private val context: Context) : DesktopSiteChoices {
    override val remembersSites: Boolean
        get() = PreferenceManager.getDefaultSharedPreferences(context).getString(
            DesktopModeActivity.PREF_DESKTOP_MODE_SAVE_STATE,
            DesktopModeActivity.VALUE_SAVE_STATE
        ) == DesktopModeActivity.VALUE_SAVE_STATE

    override fun isSaved(host: String): Boolean =
        SitePermissionManager.getState(context, host, SitePermissionDatabase.TYPE_DESKTOP_MODE) != null

    override fun save(host: String) =
        SitePermissionManager.setState(context, host, SitePermissionDatabase.TYPE_DESKTOP_MODE, SitePermissionDatabase.STATE_ALLOW)

    override fun forget(host: String) =
        SitePermissionManager.deleteEntry(context, host, SitePermissionDatabase.TYPE_DESKTOP_MODE)
}

@Stable
internal class DesktopMode(private val choices: DesktopSiteChoices) {

    var enabled by mutableStateOf(false)
        private set

    var forced: Boolean? = null

    private var lockedHost: String? = null
    private var pendingReload: String? = null
    private val incognitoOptOuts = mutableSetOf<String>()

    fun settleFor(url: String, incognito: Boolean): Boolean {
        val host = webHostOf(url) ?: return false
        val remembers = choices.remembersSites
        val domain = registeredDomain(host)
        val saved = remembers && !(incognito && domain in incognitoOptOuts) && choices.isSaved(host)
        val locked = lockedHost
        val enable = forced ?: when {
            saved -> true
            !enabled -> false
            !remembers || locked == null || locked == CLINT_HOME_HOST -> true
            else -> registeredDomain(locked) == domain
        }
        lockedHost = if (enable) host else null
        if (enable == enabled) return false
        enabled = enable
        return true
    }

    fun toggle(url: String?, incognito: Boolean) {
        enabled = !enabled
        pendingReload = null
        val onHome = isClintHomeUrl(url)
        val host = if (onHome) null else url?.let { runCatching { Uri.parse(it).host }.getOrNull() }?.takeIf { it.isNotEmpty() }
        lockedHost = if (enabled) (if (onHome) CLINT_HOME_HOST else host) else null
        if (host == null || !choices.remembersSites) return
        val domain = registeredDomain(host)
        when {
            incognito -> if (enabled) incognitoOptOuts.remove(domain) else incognitoOptOuts.add(domain)
            enabled -> {
                incognitoOptOuts.remove(domain)
                choices.save(host)
            }
            else -> choices.forget(host)
        }
    }

    fun holdReload(url: String) {
        pendingReload = url
    }

    fun isReloadHeld(url: String): Boolean = pendingReload == url

    fun releaseReload(url: String): Boolean {
        val held = pendingReload == url
        pendingReload = null
        return held
    }

    fun cancelReload() {
        pendingReload = null
    }

    companion object {
        fun webHostOf(url: String): String? {
            if (!url.startsWith("http") || isClintHomeUrl(url)) return null
            return runCatching { Uri.parse(url).host }.getOrNull()?.takeIf { it.isNotEmpty() }
        }
    }
}
