package com.jhaiian.clint.browser.delegates
import com.jhaiian.clint.browser.webview.*
import com.jhaiian.clint.browser.sheets.*
import com.jhaiian.clint.browser.MainActivity

import android.content.Intent
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.R
import android.webkit.JavascriptInterface
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.lucky.LuckyHandoff
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.tabs.TabGroupColor
import com.jhaiian.clint.tabs.suggestGroupName
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import org.json.JSONObject
import com.jhaiian.clint.util.copyToClipboard

private class LongPressHit {
    var gecko: ContextMenuInfo? = null
    var geckoSeen = false
    var scriptSeen = false
    var image = ""
    var alt = ""
    var link = ""
}

private val longPressHits = WeakHashMap<ClintWebView, LongPressHit>()
private var lastLongPressResolvedAt = 0L

class ImageHitBridge(activity: MainActivity, webView: ClintWebView) {
    private val activityRef = WeakReference(activity)
    private val webViewRef = WeakReference(webView)

    @JavascriptInterface
    fun report(image: String?, alt: String?, link: String?) {
        ClintGecko.main.post {
            val activity = activityRef.get() ?: return@post
            val webView = webViewRef.get() ?: return@post
            activity.collectLongPress(webView) {
                it.scriptSeen = true
                it.image = image.orEmpty()
                it.alt = alt.orEmpty()
                it.link = link.orEmpty()
            }
        }
    }
}

internal fun MainActivity.setupLinkLongPress(webView: ClintWebView) {
    webView.addJavascriptInterface(ImageHitBridge(this, webView), "ClintImageHit")
    webView.contextMenuListener = { info ->
        collectLongPress(webView) {
            it.gecko = info
            it.geckoSeen = true
        }
    }
}

private fun MainActivity.collectLongPress(webView: ClintWebView, update: (LongPressHit) -> Unit) {
    var hit = longPressHits[webView]
    if (hit == null) {
        if (System.currentTimeMillis() - lastLongPressResolvedAt < 600) return
        val created = LongPressHit()
        longPressHits[webView] = created
        ClintGecko.main.postDelayed({
            if (longPressHits[webView] === created) {
                longPressHits.remove(webView)
                resolveLongPress(webView, created)
            }
        }, 350)
        hit = created
    }
    update(hit)
    if (hit.geckoSeen && hit.scriptSeen) {
        longPressHits.remove(webView)
        resolveLongPress(webView, hit)
    }
}

private fun MainActivity.resolveLongPress(webView: ClintWebView, hit: LongPressHit) {
    lastLongPressResolvedAt = System.currentTimeMillis()
    if (tabManager.activeTab?.webView !== webView) return
    if (uiState.linkLongPressRequest != null || uiState.imageLongPressRequest != null) return
    val info = hit.gecko
    val geckoImage = if (info?.type == ContextMenuInfo.TYPE_IMAGE) info.srcUrl.orEmpty() else ""
    val image = hit.image.ifEmpty { geckoImage }
    val link = info?.linkUrl.orEmpty().ifEmpty { if (image.isNotEmpty()) hit.link else "" }
    val alt = (info?.altText ?: info?.title).orEmpty().trim().ifEmpty { hit.alt.trim() }
    when {
        link.isNotEmpty() -> showTrackedLinkLongPressSheet(webView, link, image, alt)
        image.isNotEmpty() -> showImageLongPressFor(webView, image, alt)
    }
}

private fun MainActivity.showImageLongPressFor(webView: ClintWebView, imageUrl: String, knownAlt: String) {
    val currentPageUrl = webView.url ?: ""
    val isStandalone = isStandaloneImagePage(currentPageUrl)
    if (knownAlt.isNotEmpty() || imageUrl.startsWith("data:")) {
        showImageLongPressSheet(imageUrl, knownAlt, isStandalone, currentPageUrl)
        return
    }
    val escapedUrl = imageUrl.replace("\\", "\\\\").replace("'", "\\'")
    val js = loadJsAsset("image_alt_text.js").replace("%URL%", escapedUrl)
    webView.evaluateJavascript(js) { raw ->
        val altText = raw?.removeSurrounding("\"")?.trim() ?: ""
        showImageLongPressSheet(imageUrl, altText, isStandalone, currentPageUrl)
    }
}

private fun MainActivity.showTrackedLinkLongPressSheet(webView: ClintWebView, linkUrl: String, imageUrl: String = "", imageAlt: String = "") {
    webView.queryLinkText { raw ->
        val result = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
        val current = result?.optString("c").orEmpty()
        val original = result?.optString("h").orEmpty()
        val sameLink = current.isNotEmpty() && (current == linkUrl || original == linkUrl)
        val linkText = if (sameLink) result?.optString("t").orEmpty().trim().replace(Regex("\\s+"), " ") else ""
        val resolvedUrl = if (sameLink && original != linkUrl && (original.startsWith("https://") || original.startsWith("http://"))) original else linkUrl
        showLinkLongPressSheet(resolvedUrl, linkText, imageUrl, imageAlt.ifEmpty { linkText })
    }
}

internal fun MainActivity.showLinkLongPressSheet(url: String, linkText: String, imageUrl: String = "", imageAlt: String = "") {
    if (uiState.linkLongPressRequest != null) return
    uiState.linkLongPressRequest = LinkLongPressRequest(url, linkText, imageUrl, imageAlt)
}

private fun MainActivity.openInWebApp(url: String, isIncognito: Boolean = false): Boolean {
    if (!isWebApp) return false
    openNewTab(isIncognito = isIncognito, url = url, openerTabId = tabManager.activeTab?.id)
    return true
}

internal fun MainActivity.handleLinkOpenInNewTab(url: String) {
    if (openInWebApp(url)) return
    val sourceTab = tabManager.activeTab
    if (sourceTab?.isIncognito == true) {
        openNewTab(isIncognito = true, url = url, groupId = sourceTab.groupId, afterTabId = sourceTab.id)
        return
    }
    openNewTab(isIncognito = false, url = url, profileId = activeProfileId(), groupId = sourceTab?.groupId, afterTabId = sourceTab?.id)
}

internal fun MainActivity.handleLinkOpenIncognito(url: String) {
    if (openInWebApp(url, isIncognito = true)) return
    openNewTab(isIncognito = true, url = url, afterTabId = tabManager.activeTab?.id)
}

internal fun MainActivity.handleLinkOpenInNormalTab(url: String) {
    if (openInWebApp(url)) return
    openNewTab(isIncognito = false, url = url, profileId = activeProfileId(), afterTabId = tabManager.activeTab?.id)
}

internal fun MainActivity.handleLinkOpenNewTabBackground(url: String) {
    if (openInWebApp(url) || opensAsMagnet(url)) return
    openNewTabInBackground(url)
}

internal fun MainActivity.handleLinkOpenInNewTabInGroup(url: String) {
    if (openInWebApp(url) || opensAsMagnet(url)) return
    val sourceTab = tabManager.activeTab
    val tab = openNewTabInBackground(url)
    if (sourceTab != null && tab.groupId == null) {
        val members = if (sourceTab.isPinned) listOf(tab.id) else listOf(sourceTab.id, tab.id)
        tabManager.createGroup(
            suggestGroupName(listOf(sourceTab.url, url)),
            TabGroupColor.next(tabManager.groups.map { it.color }),
            members
        )
    }
    onTabGroupsChanged()
}

internal fun MainActivity.handleLinkPreviewPage(url: String) {
    if (uiState.contentPreviewRequest != null || opensAsMagnet(url)) return
    uiState.contentPreviewRequest = ContentPreviewRequest.forPage(url, desktopMode.enabled)
}

internal fun MainActivity.handleLinkCopyAddress(url: String) {
    copyToClipboard(getString(R.string.link_copy_address), url, getString(R.string.link_address_copied))
}

internal fun MainActivity.copyCurrentPageLink(fallback: String) {
    val url = tabManager.activeTab?.webView?.url
        ?.takeUnless { it.isBlank() || isClintHomeUrl(it) }
        ?: fallback.takeIf { it.isNotBlank() }
        ?: return
    copyToClipboard(getString(R.string.address_bar_copy_link), url, getString(R.string.address_bar_link_copied))
}

internal fun MainActivity.handleLinkCopyText(text: String) {
    copyToClipboard(getString(R.string.link_copy_text), text, getString(R.string.link_text_copied))
}

internal fun MainActivity.handleLinkPlayWithLucky(url: String, title: String) {
    val webView = tabManager.activeTab?.webView
    val userAgent = webView?.settings?.userAgentString ?: buildUserAgent()
    val referer = webView?.url ?: ""
    val name = title.takeIf { it.isNotBlank() && it != url }
    if (webView == null) {
        LuckyHandoff.playStream(this, url, name, userAgent, referer)
        return
    }
    WebProfiles.cookieForAsync(webView, url) { cookies ->
        LuckyHandoff.playStream(this, url, name, userAgent, referer, cookies)
    }
}

internal fun MainActivity.handleLinkShare(url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    startActivity(Intent.createChooser(intent, getString(R.string.link_share)))
}
