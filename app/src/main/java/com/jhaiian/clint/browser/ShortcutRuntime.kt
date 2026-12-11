package com.jhaiian.clint.browser

import com.jhaiian.clint.browser.delegates.addBackgroundPlaybackScript
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.media.MediaPlaybackSettings
import com.jhaiian.clint.settings.datasaver.DataSaverSiteException
import com.jhaiian.clint.shortcuts.ShortcutOverrides
import java.lang.ref.WeakReference

internal object ShortcutRuntime {

    private var owner: WeakReference<MainActivity>? = null
    private var applied: ShortcutOverrides? = null
    private var appliedSite: String? = null

    fun activate(activity: MainActivity, overrides: ShortcutOverrides?, site: String?) {
        owner = WeakReference(activity)
        if (overrides == applied && site == appliedSite) return
        val previous = applied
        applied = overrides
        appliedSite = site
        val context = activity.applicationContext
        if (previous?.textZoom != overrides?.textZoom) {
            ClintGecko.fontSizeOverride = overrides?.textZoom
            ClintGecko.applyFontSize(context)
        }
        if (previous?.backgroundPlayback != overrides?.backgroundPlayback) {
            MediaPlaybackSettings.override = overrides?.backgroundPlayback
            activity.addBackgroundPlaybackScript()
        }
        DataSaverSiteException.setOverrideSite(site?.takeIf { overrides?.dataSaverOff == true })
        ClintExtensions.setShortcutDisabled(overrides?.disabledExtensions.orEmpty())
    }

    fun release(activity: MainActivity) {
        if (owner?.get() !== activity) return
        activate(activity, null, null)
        owner = null
    }
}
