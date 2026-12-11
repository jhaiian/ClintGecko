package com.jhaiian.clint.settings.datasaver

import android.content.Context
import android.net.Uri
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.util.registeredDomain
import java.util.concurrent.ConcurrentHashMap
import com.jhaiian.clint.browser.webview.ClintGecko

object DataSaverSiteException {

    private val cache = ConcurrentHashMap<String, Boolean>()

    @Volatile
    var overrideSite: String? = null
        private set

    fun setOverrideSite(site: String?) {
        if (site == overrideSite) return
        overrideSite = site
        invalidate()
    }

    fun isExcepted(context: Context, host: String?): Boolean {
        if (host.isNullOrEmpty()) return false
        val key = registeredDomain(host)
        if (key == overrideSite) return true
        return cache.getOrPut(key) {
            SitePermissionManager.getState(
                context.applicationContext, key, SitePermissionDatabase.TYPE_DATA_SAVER_EXCEPTION
            ) != null
        }
    }

    fun isExceptedUrl(context: Context, url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        val host = runCatching { Uri.parse(url).host }.getOrNull()
        return isExcepted(context, host)
    }

    fun add(context: Context, host: String) {
        SitePermissionManager.setState(
            context.applicationContext, host,
            SitePermissionDatabase.TYPE_DATA_SAVER_EXCEPTION, SitePermissionDatabase.STATE_ALLOW
        )
        cache.clear()
        ClintGecko.scheduleBundle()
        ClintGecko.pushConfig()
    }

    fun invalidate() {
        cache.clear()
        ClintGecko.scheduleBundle()
        ClintGecko.pushConfig()
    }

    fun remove(context: Context, host: String) {
        SitePermissionManager.deleteEntry(
            context.applicationContext, host, SitePermissionDatabase.TYPE_DATA_SAVER_EXCEPTION
        )
        cache.clear()
        ClintGecko.scheduleBundle()
        ClintGecko.pushConfig()
    }
}
