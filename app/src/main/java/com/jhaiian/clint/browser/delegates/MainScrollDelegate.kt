package com.jhaiian.clint.browser.delegates

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.toolbar.BarHidePlan
import com.jhaiian.clint.browser.webview.ClintWebView
import com.jhaiian.clint.browser.webview.loadJsAsset
import kotlin.math.abs

private const val HIDE_THRESHOLD_DP = 24
private const val SHOW_THRESHOLD_DP = 12
private const val BAR_ANIMATION_MS = 200L
private const val BAR_SETTLE_MS = 160L
private const val BAR_MIN_ANIMATION_MS = 90L
private const val SNAP_SLOP_DP = 8

private fun MainActivity.barHidePlan(): BarHidePlan? = BarHidePlan.of(prefs)

private fun MainActivity.hiddenFraction(plan: BarHidePlan): Float =
    plan.leadFraction(uiState.topBarFraction, uiState.bottomBarFraction)

internal fun MainActivity.setupSwipeRefresh() {
    swipeRefreshView.canChildScrollUpCallback = {
        swipeGuardBlocked || uiState.shortcutOverrides?.pullToRefreshOff == true || isShortVideoFeed() || canvasTouchActive || run {
            val wv = tabManager.activeTab?.webView
            val barsHiddenByScrolling = !hasWebBottomNav && barHidePlan() != null && uiState.topBarFraction >= 1f
            wv != null && (wv.url?.startsWith("moz-extension://") == true || barsHiddenByScrolling || wv.canScrollVertically(-1) || nestedScrollActive)
        }
    }
    swipeRefreshView.touchVerdictCallback = { downTime ->
        tabManager.activeTab?.webView?.pullToRefreshVerdict(downTime)
    }
    updateSwipeRefreshColors(uiState.isIncognito)
    swipeRefreshView.apply {
        setOnRefreshListener {
            nestedScrollActive = false
            canvasTouchActive = false
            tabManager.activeTab?.webView?.reload(true) ?: run { isRefreshing = false }
        }
    }
}

internal fun MainActivity.updateMainContentInsets() {
    if (swipeRefreshView.isInLayout) {
        if (!contentInsetsUpdatePosted) {
            contentInsetsUpdatePosted = true
            swipeRefreshView.post {
                contentInsetsUpdatePosted = false
                updateMainContentInsets()
            }
        }
        return
    }
    if (uiState.isFullscreen) {
        uiState.contentPaddingTopPx = 0
        uiState.contentPaddingBottomPx = 0
        applyWebContentLayout()
        swipeRefreshView.isEnabled = false
        return
    }
    val contentBarHeight = (uiState.topBarFullHeightPx - uiState.statusBarInsetPx).coerceAtLeast(0)
    val topCollapsed = uiState.topBarFraction > 0f || uiState.topBarAnimating
    val bottomCollapsed = uiState.bottomBarFraction > 0f || uiState.bottomBarAnimating
    uiState.contentPaddingTopPx = uiState.statusBarInsetPx + if (topCollapsed) 0 else contentBarHeight
    uiState.contentPaddingBottomPx = maxOf(if (bottomCollapsed) 0 else uiState.bottomBarFullHeightPx, uiState.systemNavInsetPx)
    applyWebContentLayout()
    val plan = barHidePlan()
    swipeRefreshView.isEnabled = plan == null || hiddenFraction(plan) < 1f
}

internal fun MainActivity.applyWebContentLayout() {
    val webView = tabManager.activeTab?.webView
    if (uiState.isFullscreen) {
        swipeRefreshView.setPadding(0, 0, 0, 0)
        webContainer.translationY = 0f
        webView?.setDynamicToolbar(0, 0)
        return
    }
    val plan = barHidePlan()
    val contentBarHeight = (uiState.topBarFullHeightPx - uiState.statusBarInsetPx).coerceAtLeast(0)
    val topFraction = uiState.topBarFraction.coerceIn(0f, 1f)
    val bottomFraction = uiState.bottomBarFraction.coerceIn(0f, 1f)
    val bottomBase = maxOf(uiState.systemNavInsetPx, uiState.imeInsetPx)
    val dynamicTop = plan?.hidesTop == true && contentBarHeight > 0
    val dynamicBottom = plan?.hidesBottom == true && uiState.bottomBarFullHeightPx > bottomBase
    val topFlexible = dynamicTop || topFraction > 0f || uiState.topBarAnimating
    val bottomFlexible = dynamicBottom || bottomFraction > 0f || uiState.bottomBarAnimating
    val find = uiState.find
    val findTop = if (find.open && find.barAtTop) find.barHeightPx else 0
    val findBottom = if (find.open && !find.barAtTop) find.barHeightPx else 0
    val paddingTop = uiState.statusBarInsetPx + (if (topFlexible) 0 else contentBarHeight) + findTop
    val paddingBottom = maxOf(if (bottomFlexible) uiState.systemNavInsetPx else maxOf(uiState.bottomBarFullHeightPx, uiState.systemNavInsetPx), uiState.imeInsetPx) + findBottom
    swipeRefreshView.setPadding(0, paddingTop, 0, paddingBottom)
    webContainer.translationY = if (topFlexible) (1f - topFraction) * contentBarHeight else 0f
    val topRange = if (dynamicTop) contentBarHeight else 0
    val bottomRange = if (dynamicBottom) uiState.bottomBarFullHeightPx - bottomBase else 0
    val clipping = -(Math.round(topFraction * topRange) + Math.round(bottomFraction * bottomRange))
    webView?.setDynamicToolbar(topRange + bottomRange, clipping)
}

internal fun MainActivity.showBars(animated: Boolean) = animateBars(0f, top = true, bottom = true, animated = animated)

internal fun MainActivity.resetBars() {
    nestedScrollActive = false
    canvasTouchActive = false
    hasWebBottomNav = false
    showBars(animated = false)
}

internal fun MainActivity.remeasureBars() {
    uiState.topBarFullHeightPx = 0
    uiState.bottomBarFullHeightPx = 0
    showBars(animated = false)
}

private fun MainActivity.hideRangePx(plan: BarHidePlan): Int {
    val top = if (plan.hidesTop) (uiState.topBarFullHeightPx - uiState.statusBarInsetPx).coerceAtLeast(0) else 0
    val bottom = if (plan.hidesBottom) (uiState.bottomBarFullHeightPx - maxOf(uiState.systemNavInsetPx, uiState.imeInsetPx)).coerceAtLeast(0) else 0
    return maxOf(top, bottom)
}

private fun MainActivity.barsSettledHidden(plan: BarHidePlan): Boolean =
    if (uiState.topBarAnimating || uiState.bottomBarAnimating) uiState.barsTargetHidden else hiddenFraction(plan) >= 1f

private fun MainActivity.dragBarsTo(plan: BarHidePlan, fraction: Float) {
    barAnimator?.cancel()
    if (plan.hidesTop) uiState.topBarFraction = fraction
    if (plan.hidesBottom) uiState.bottomBarFraction = fraction
    uiState.barsTargetHidden = fraction >= 1f
    updateMainContentInsets()
}

private fun MainActivity.animateBars(plan: BarHidePlan, target: Float) =
    animateBars(target, top = plan.hidesTop, bottom = plan.hidesBottom, animated = true)

private fun MainActivity.animateBars(target: Float, top: Boolean, bottom: Boolean, animated: Boolean) {
    barAnimator?.cancel()
    val measured = (top && uiState.topBarFullHeightPx > 0) || (bottom && uiState.bottomBarFullHeightPx > 0)
    if (!animated || !measured) {
        if (top) uiState.topBarFraction = target
        if (bottom) uiState.bottomBarFraction = target
        updateMainContentInsets()
        return
    }
    val moveTop = top && uiState.topBarFraction != target
    val moveBottom = bottom && uiState.bottomBarFraction != target
    if (!moveTop && !moveBottom) return
    val start = if (moveBottom) uiState.bottomBarFraction else uiState.topBarFraction
    uiState.barsTargetHidden = target >= 1f
    uiState.topBarAnimating = moveTop
    uiState.bottomBarAnimating = moveBottom
    val animator = ValueAnimator.ofFloat(start, target).apply {
        duration = (BAR_ANIMATION_MS * abs(target - start)).toLong().coerceAtLeast(BAR_MIN_ANIMATION_MS)
        interpolator = DecelerateInterpolator(1.5f)
        addUpdateListener { anim ->
            val f = anim.animatedValue as Float
            if (moveTop) uiState.topBarFraction = f
            if (moveBottom) uiState.bottomBarFraction = f
            updateMainContentInsets()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                uiState.topBarAnimating = false
                uiState.bottomBarAnimating = false
                updateMainContentInsets()
            }
        })
    }
    barAnimator = animator
    updateMainContentInsets()
    animator.start()
}

internal fun MainActivity.attachScrollListener(webView: ClintWebView) {
    val density = resources.displayMetrics.density
    val hideThresholdPx = (HIDE_THRESHOLD_DP * density).toInt()
    val showThresholdPx = (SHOW_THRESHOLD_DP * density).toInt()
    val snapSlopPx = SNAP_SLOP_DP * density
    var accumulated = 0
    var settleUntil = 0L
    var touching = false
    var gestureTravel = 0f
    var lastDirection = 0

    fun activePlan(): BarHidePlan? =
        barHidePlan()?.takeIf { !uiState.isFullscreen && !uiState.isHomePage && webView === tabManager.activeTab?.webView }

    fun handleScroll(atTop: Boolean, delta: Int) {
        val plan = activePlan() ?: return
        val hidden = barsSettledHidden(plan)
        val now = SystemClock.uptimeMillis()
        if (atTop) {
            accumulated = 0
            if (hidden || hiddenFraction(plan) > 0f) {
                animateBars(plan, 0f)
                settleUntil = now + BAR_ANIMATION_MS + BAR_SETTLE_MS
            }
            return
        }
        if (now < settleUntil || delta == 0) {
            accumulated = 0
            return
        }
        if (accumulated != 0 && (delta > 0) != (accumulated > 0)) accumulated = 0
        accumulated = (accumulated + delta).coerceIn(-hideThresholdPx, hideThresholdPx)
        val shouldHide = accumulated >= hideThresholdPx && !hidden
        val shouldShow = accumulated <= -showThresholdPx && hidden
        if (shouldHide || shouldShow) {
            accumulated = 0
            settleUntil = now + BAR_ANIMATION_MS + BAR_SETTLE_MS
            animateBars(plan, if (shouldHide) 1f else 0f)
        }
    }

    fun handleDrag(delta: Int) {
        if (delta == 0 || canvasTouchActive) return
        val plan = activePlan() ?: return
        val range = hideRangePx(plan)
        if (range <= 0) return
        gestureTravel += abs(delta)
        lastDirection = if (delta > 0) 1 else -1
        val current = hiddenFraction(plan)
        val next = (current + delta.toFloat() / range).coerceIn(0f, 1f)
        if (next != current) dragBarsTo(plan, next)
    }

    fun settle() {
        val plan = activePlan() ?: return
        val current = hiddenFraction(plan)
        val target = when {
            !webView.canScrollVertically(-1) -> 0f
            current <= 0f || current >= 1f -> return
            gestureTravel < snapSlopPx -> if (current >= 0.5f) 1f else 0f
            lastDirection > 0 -> 1f
            else -> 0f
        }
        if (target == current) return
        accumulated = 0
        settleUntil = SystemClock.uptimeMillis() + BAR_ANIMATION_MS + BAR_SETTLE_MS
        animateBars(plan, target)
    }

    webView.touchObserver = { ev ->
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                gestureTravel = 0f
                lastDirection = 0
                accumulated = 0
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false
                settle()
            }
        }
    }
    webView.scrollListener = { scrollY, oldScrollY ->
        if (!touching && (webView.progress >= 100 || scrollY <= 0)) {
            handleScroll(scrollY <= 0, ((scrollY - oldScrollY) * density).toInt())
        }
    }
    webView.dragScrollListener = { delta -> handleDrag(delta) }
}

internal fun MainActivity.injectScrollTracker(webView: ClintWebView) {
    webView.evaluateJavascript(loadJsAsset("scroll_tracker.js"), null)
}

internal fun MainActivity.injectBottomNavDetector(webView: ClintWebView) {
    webView.evaluateJavascript(loadJsAsset("bottom_nav_detector.js"), null)
}

internal fun MainActivity.injectCanvasTouchDetector(webView: ClintWebView) {
    webView.evaluateJavascript(loadJsAsset("canvas_touch_detector.js"), null)
}

private val TIKTOK_FEED_PATH = Regex("^/?$|^/(foryou|following|friends|explore|live)(/|$)|/(video|photo)/", RegexOption.IGNORE_CASE)

internal fun MainActivity.isShortVideoFeed(): Boolean {
    val url = tabManager.activeTab?.webView?.url ?: return false
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val path = uri.path.orEmpty()
    fun onHost(domain: String) = host == domain || host.endsWith(".$domain")
    return when {
        onHost("youtube.com") -> path.startsWith("/shorts", ignoreCase = true)
        onHost("instagram.com") || onHost("facebook.com") -> path.startsWith("/reel", ignoreCase = true)
        onHost("tiktok.com") -> TIKTOK_FEED_PATH.containsMatchIn(path)
        else -> false
    }
}
