package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.ui.theme.ThemeMode
import com.jhaiian.clint.browser.find.openFind
import com.jhaiian.clint.browser.webview.*
import com.jhaiian.clint.browser.MainActivity

import android.annotation.SuppressLint
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadFilenameResolver
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.settings.datasaver.DataSaverMode
import com.jhaiian.clint.settings.datasaver.DataSaverSiteException
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.util.get
import android.content.Context
import android.net.Uri
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.dialogs.SelectPickerRequest
import com.jhaiian.clint.browser.home.CLINT_HOME_URL
import com.jhaiian.clint.browser.home.HOMEPAGE_CLINT
import com.jhaiian.clint.browser.home.HOMEPAGE_CUSTOM
import com.jhaiian.clint.browser.home.HOMEPAGE_SEARCH_ENGINE
import com.jhaiian.clint.browser.home.PREF_HOMEPAGE
import com.jhaiian.clint.browser.home.PREF_HOMEPAGE_CUSTOM_URL
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.browser.desktop.DesktopMode
import com.jhaiian.clint.browser.home.normalizeCustomHomepageUrl
import com.jhaiian.clint.browser.searchEngineFor
import com.jhaiian.clint.browser.searchHomeUrlFor
import com.jhaiian.clint.browser.searchQueryUrlFor
import com.jhaiian.clint.browser.video.VideoTakeoverBridge
import com.jhaiian.clint.customtheme.resolveThemeChrome
import com.jhaiian.clint.devtools.DevToolsPrefs
import com.jhaiian.clint.media.MediaPlaybackSettings
import com.jhaiian.clint.privacy.PrivacyPrefs
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.util.ignoreErrors
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import com.jhaiian.clint.mediacapture.MediaCapturePrefs

@SuppressLint("SetJavaScriptEnabled")
internal fun MainActivity.createClintWebView(isIncognito: Boolean, profileId: String = WebProfiles.DEFAULT_ID, deferOpen: Boolean = false, adoptSession: GeckoSession? = null): ClintWebView {
    val webView = ClintWebView(this, isIncognito, if (isIncognito || profileId == WebProfiles.DEFAULT_ID) null else profileId, deferOpen && !isIncognito && adoptSession == null, adoptSession)
    if (!isIncognito) WebProfiles.bind(webView, profileId)
    val settings = webView.settings
    settings.javaScriptEnabled = prefs.getBoolean("javascript_enabled", true)
    settings.domStorageEnabled = !isIncognito
    settings.desktopMode = desktopMode.enabled
    ClintAutofill.apply(webView, isIncognito, prefs.getBoolean(ClintAutofill.PREF_AUTOFILL_ENABLED, ClintAutofill.DEFAULT_AUTOFILL_ENABLED))
    webView.addJavascriptInterface(NestedScrollBridge(), "NestedScrollBridge")
    webView.addJavascriptInterface(CanvasTouchBridge(), "CanvasTouchBridge")
    webView.addJavascriptInterface(BottomNavBridge(), "BottomNavBridge")
    webView.clipboardPermissionHandler = { uri, onResult -> showWebClipboardPermission(webView, uri, onResult) }
    webView.clipboardDismissHandler = { dismissWebClipboardPermission() }
    webView.findRequestHandler = { text -> if (tabManager.activeTab?.webView === webView) openFind(text) }
    webView.addJavascriptInterface(BlobDownloadBridge(), "BlobDownloadBridge")
    webView.addJavascriptInterface(DateTimePickerBridge(this, webView), "DateTimePickerBridge")
    webView.addJavascriptInterface(ColorPickerBridge(this, webView), "ColorPickerBridge")
    webView.addJavascriptInterface(VideoTakeoverBridge(this, webView), "ClintVideoBridge")
    webView.selectPromptHandler = { title, options, multiple, onConfirm, onCancel ->
        if (tabManager.activeTab?.webView !== webView) {
            onCancel()
        } else {
            uiState.selectPickerRequest?.onCancel?.invoke()
            uiState.selectPickerRequest = SelectPickerRequest(
                System.nanoTime().toString(), title, options, multiple, onConfirm, onCancel
            )
        }
    }
    webView.dateTimePromptHandler = { request -> showDateTimePicker(webView, request) }
    webView.colorPromptHandler = { request -> showColorPicker(webView, request) }
    webView.downloadListener = ClintDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
        if (tabManager.activeTab?.webView !== webView) return@ClintDownloadListener
        val mimetype = mimeType ?: ""
        if (url.startsWith("blob:")) {
            val filename = DownloadFilenameResolver.resolve(url, contentDisposition, mimetype)
            webView.evaluateJavascript(blobDownloadScript(url, filename, mimetype), null)
            return@ClintDownloadListener
        }
        val finalName = DownloadFilenameResolver.resolve(url, contentDisposition, mimetype)
        val referer = webView.url ?: ""
        WebProfiles.cookieForAsync(webView, url) { cookies ->
            val addNew = { showDownloadDialog(url, finalName, userAgent, referer, cookies) }
            val target = refreshLinkTargetFor(url, referer)
            if (target == null) {
                addNew()
            } else {
                offerRefreshLinkUpdate(
                    target,
                    onUpdate = { ClintDownloadManager.updateDownloadUrl(target.downloadId, url, referer, cookies, referer) },
                    onAddNew = addNew
                )
            }
        }
    }
    applyWebDarkMode(webView)
    setupLinkLongPress(webView)
    return webView
}

internal fun blobDownloadScript(url: String, filename: String, mimeType: String): String {
    val safeUrl = url.replace("\\", "\\\\").replace("'", "\\'")
    val safeFilename = filename.replace("\\", "\\\\").replace("'", "\\'")
    val safeMime = mimeType.replace("\\", "\\\\").replace("'", "\\'")
    return """
        (function(){
            fetch('$safeUrl')
                .then(function(r){return r.blob();})
                .then(function(blob){
                    var reader=new FileReader();
                    reader.onloadend=function(){
                        var b64=reader.result.split(',')[1];
                        BlobDownloadBridge.receiveBlob(b64,'$safeFilename',blob.type||'$safeMime');
                    };
                    reader.readAsDataURL(blob);
                })
                .catch(function(e){BlobDownloadBridge.onError(e.toString());});
        })();
    """.trimIndent()
}

internal fun MainActivity.syncBaseScripts() {
    val names = listOf(
        "link_touch_tracker" to "link_touch_tracker.js",
        "image_hit_test" to "image_hit_test.js",
        "date_time_picker" to "date_time_picker.js",
        "color_picker" to "color_picker.js"
    )
    names.forEach { (id, file) -> ClintGecko.setScript(id, loadJsAsset(file)) }
}

internal fun MainActivity.buildRequestConfig(): JSONObject {
    val active = DataSaverMode.isActive(prefs)
    val skip = JSONArray()
    if (active) {
        ignoreErrors {
            SitePermissionManager.getAllByType(
                applicationContext, SitePermissionDatabase.TYPE_DATA_SAVER_EXCEPTION
            ).forEach { skip.put(it.first) }
        }
        DataSaverSiteException.overrideSite?.let { skip.put(it) }
    }
    val dataSaver = JSONObject()
        .put("on", active)
        .put("images", prefs[DataSaverMode.DISABLE_IMAGES])
        .put("fonts", prefs[DataSaverMode.BLOCK_FONTS])
        .put("frames", prefs[DataSaverMode.BLOCK_FRAMES])
        .put("video", prefs[DataSaverMode.BLOCK_VIDEO])
        .put("scripts", prefs[DataSaverMode.BLOCK_SCRIPTS])
        .put("css", prefs[DataSaverMode.BLOCK_CSS])
        .put("header", prefs[DataSaverMode.SEND_HEADER])
        .put("cache", prefs[DataSaverMode.CACHE_FIRST])
        .put("skip", skip)
    return JSONObject()
        .put("media", prefs[MediaCapturePrefs.ENABLED])
        .put("dnt", isDoNotTrackActive())
        .put("devtools", prefs[DevToolsPrefs.ENABLED])
        .put("ds", dataSaver)
}

internal fun MainActivity.loadDataSaverJs(filename: String): String =
    "(function(){try{var hs=[location.hostname];if(window!==window.top&&document.referrer){hs.push(new URL(document.referrer).hostname);}var b=window.ClintDataSaverBridge;if(b){for(var i=0;i<hs.length;i++){if(b.isExcepted(hs[i])){return;}}}}catch(e){}\n" +
        loadJsAsset(filename) + "\n})();"

internal fun MainActivity.isDataSaverBlockActive(): Boolean =
    DataSaverMode.isActive(prefs, DataSaverMode.BLOCK_PRELOAD)

internal fun MainActivity.addDataSaverMediaScript() {
    ClintGecko.setScript("ds_media", if (isDataSaverBlockActive()) loadDataSaverJs("data_saver_media.js") else null)
}

internal fun MainActivity.isDoNotTrackActive(): Boolean =
    prefs.getBoolean(PrivacyPrefs.DO_NOT_TRACK, PrivacyPrefs.DEFAULT_DO_NOT_TRACK)

internal fun MainActivity.addDoNotTrackScript() {
    PrivacyPrefs.applyDoNotTrack(prefs)
}

internal fun MainActivity.reloadActiveTabWithHeaders() {
    ClintGecko.pushConfig()
    val webView = tabManager.activeTab?.webView ?: return
    ClintGecko.syncThen { webView.reload() }
}

internal fun MainActivity.applyDoNotTrackSettings() {
    addDoNotTrackScript()
    reloadActiveTabWithHeaders()
}

internal fun MainActivity.buildUserAgent(): String = ClintGecko.userAgent(desktopMode.enabled)

internal fun Context.applyWebDarkMode(webView: ClintWebView) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val theme = prefs[AppearancePrefs.THEME]
    val chrome = resolveThemeChrome(
        this,
        if (ThemeMode.isLight(theme)) "light" else "dark",
        prefs[AppearancePrefs.ACCENT],
        prefs[AppearancePrefs.INTENSITY]
    )
    webView.setLoadingBackground(chrome.background, true)
    ClintGecko.setDarkMode(
        when {
            ThemeMode.isLight(theme) -> 1
            theme == "dark" -> 2
            else -> 0
        }
    )
    ClintGecko.applyColorFilter(this)
}

internal fun MainActivity.applyWebDarkModeToAllTabs() {
    tabManager.tabs.forEach { applyWebDarkMode(it.webView) }
}

internal fun MainActivity.addAutoplayScript() {
    val active = DataSaverMode.isActive(prefs, DataSaverMode.DISABLE_AUTOPLAY)
    ClintGecko.setScript("autoplay", if (active) loadDataSaverJs("disable_autoplay.js") else null)
}

internal fun MainActivity.applyDataSaverSettings() {
    syncGlobalScripts()
    reloadActiveTabWithHeaders()
}

internal fun MainActivity.applyJavaScript() {
    val enabled = prefs.getBoolean("javascript_enabled", true)
    tabManager.tabs.forEach { it.webView.settings.javaScriptEnabled = enabled }
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.applyCookiePolicy() {
    ClintGecko.setCookiePolicy(PrivacyPrefs.cookiePolicy(prefs))
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.applyTrackingProtectionSettings() {
    ClintGecko.applyTrackingProtection(this)
    tabManager.tabs.forEach { it.webView.applyTrackingProtection() }
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.applyAutofillSettings() {
    val enabled = prefs.getBoolean(ClintAutofill.PREF_AUTOFILL_ENABLED, ClintAutofill.DEFAULT_AUTOFILL_ENABLED)
    tabManager.tabs.forEach { ClintAutofill.apply(it.webView, it.isIncognito, enabled) }
    ClintAutofill.cancel(this)
}

private fun MainActivity.applyDesktopModeSetting() {
    tabManager.tabs.forEach { it.webView.settings.desktopMode = desktopMode.enabled }
}

internal fun MainActivity.applyUserAgent() {
    applyDesktopModeSetting()
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.addDesktopScript() {
    ClintGecko.setScript("desktop", if (desktopMode.enabled) loadJsAsset("desktop_mode.js") else null)
}

internal fun MainActivity.applyDesktopModeToTabs() {
    applyDesktopModeSetting()
    addDesktopScript()
}

internal fun MainActivity.syncDesktopModeForUrl(url: String): Boolean {
    if (!desktopMode.settleFor(url, tabManager.activeTab?.isIncognito == true)) return false
    applyDesktopModeToTabs()
    return true
}

internal fun MainActivity.onDesktopPageStarted(url: String) {
    if (DesktopMode.webHostOf(url) == null || desktopMode.releaseReload(url)) return
    if (!syncDesktopModeForUrl(url)) return
    val wv = tabManager.activeTab?.webView ?: return
    desktopMode.holdReload(url)
    wv.stopLoading()
    ClintGecko.syncThen {
        if (tabManager.activeTab?.webView === wv && desktopMode.isReloadHeld(url)) wv.loadUrl(url)
    }
}

internal fun MainActivity.toggleDesktopMode() {
    val tab = tabManager.activeTab
    val wv = tab?.webView
    desktopMode.toggle(wv?.url, tab?.isIncognito == true)
    applyDesktopModeToTabs()
    if (wv != null && !isClintHomeUrl(wv.url)) {
        ClintGecko.syncThen {
            if (tabManager.activeTab?.webView === wv) wv.reload()
        }
    }
}

internal fun MainActivity.getHomepageUrl(incognito: Boolean = tabManager.activeTab?.isIncognito == true): String {
    val homepage = prefs.getString(PREF_HOMEPAGE, HOMEPAGE_CLINT)
    return when (homepage) {
        HOMEPAGE_SEARCH_ENGINE -> getSearchEngineHomeUrl(incognito)
        HOMEPAGE_CUSTOM -> normalizeCustomHomepageUrl(
            prefs.getString(PREF_HOMEPAGE_CUSTOM_URL, "") ?: ""
        ) ?: CLINT_HOME_URL
        else -> CLINT_HOME_URL
    }
}

internal fun MainActivity.getSearchEngineHomeUrl(incognito: Boolean = tabManager.activeTab?.isIncognito == true): String =
    searchHomeUrlFor(prefs, searchEngineFor(prefs, incognito))

internal fun MainActivity.getSearchQueryUrl(
    query: String,
    incognito: Boolean = tabManager.activeTab?.isIncognito == true,
    engine: String = searchEngineFor(prefs, incognito)
): String = searchQueryUrlFor(prefs, engine, Uri.encode(query))

internal fun MainActivity.addBackgroundPlaybackScript() {
    val enabled = MediaPlaybackSettings.isBackgroundPlaybackEnabled(this)
    ClintGecko.setScript("backgroundPlayback", if (enabled) loadJsAsset("background_playback.js") else null)
}

internal fun MainActivity.syncGlobalScripts() {
    addBackgroundPlaybackScript()
    addVideoTakeoverScript()
    addDesktopScript()
    addAutoplayScript()
    addDoNotTrackScript()
    addDataSaverMediaScript()
    syncDevToolsScript()
}
