package com.jhaiian.clint.base

import com.jhaiian.clint.ui.theme.SurfaceIntensity
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager
import com.jhaiian.clint.app.ClintApplication
import com.jhaiian.clint.browser.webview.ClintGecko
import com.jhaiian.clint.ui.SystemBars
import com.jhaiian.clint.ui.ThemeRevealHolder
import com.jhaiian.clint.ui.ThemeRevealOverlay
import com.jhaiian.clint.ui.theme.ThemeMode
import com.jhaiian.clint.customtheme.CUSTOM_THEME_REVISION_PREF
import com.jhaiian.clint.customtheme.ThemeChrome
import com.jhaiian.clint.customtheme.resolveThemeChrome
import com.jhaiian.clint.util.LocaleHelper
import kotlin.math.hypot
import kotlin.math.max
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.ui.theme.isBuiltInAccent
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set
import android.app.Dialog
import android.graphics.Color
import android.view.ViewGroup

abstract class ClintActivity : AppCompatActivity() {

    private var appliedTheme: String? = null
    private var appliedAccent: String? = null
    private var appliedIntensity: SurfaceIntensity? = null
    private var appliedLanguage: String? = null
    private var appliedCustomRevision = 0L
    private var appliedSystemDark = false

    private class SystemPermissionRequest(val permissions: Array<String>, val onResult: (Boolean) -> Unit)

    private val systemPermissionQueue = ArrayDeque<SystemPermissionRequest>()

    private val systemPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        systemPermissionQueue.removeFirstOrNull()?.onResult?.invoke(results.values.any { it })
        launchNextSystemPermissionRequest()
    }

    private fun launchNextSystemPermissionRequest() {
        systemPermissionQueue.firstOrNull()?.let { systemPermissionLauncher.launch(it.permissions) }
    }

    fun isSystemPermissionGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    fun requestSystemPermission(vararg permissions: String, onResult: (Boolean) -> Unit) {
        systemPermissionQueue.addLast(SystemPermissionRequest(arrayOf(*permissions), onResult))
        if (systemPermissionQueue.size == 1) launchNextSystemPermissionRequest()
    }

    fun requestLegacyStoragePermission(onResult: (Boolean) -> Unit) {
        requestSystemPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, onResult = onResult)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        appliedTheme = prefs[AppearancePrefs.THEME]
        appliedAccent = prefs[AppearancePrefs.ACCENT]
        appliedIntensity = prefs[AppearancePrefs.INTENSITY]
        appliedLanguage = prefs.getString(LocaleHelper.PREF_APP_LANGUAGE, LocaleHelper.LANGUAGE_SYSTEM) ?: LocaleHelper.LANGUAGE_SYSTEM
        appliedCustomRevision = prefs.getLong(CUSTOM_THEME_REVISION_PREF, 0L)
        appliedSystemDark = ThemeMode.isSystemDark()
        applyWindowChrome()
        super.onCreate(savedInstanceState)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        syncSystemTheme()
    }

    private fun syncSystemTheme() {
        val systemDark = ThemeMode.isSystemDark()
        if (systemDark == appliedSystemDark) return
        appliedSystemDark = systemDark
        if (appliedTheme == ThemeMode.SYSTEM) {
            applyWindowChrome()
            onSystemThemeChanged()
        }
    }

    protected open fun onSystemThemeChanged() {}

    protected open val translucentWindow: Boolean get() = false

    override fun onStart() {
        super.onStart()
        ClintGecko.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        ClintGecko.onAppBackground()
    }

    override fun onResume() {
        super.onResume()
        openDialogCount = 0
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val currentTheme = prefs[AppearancePrefs.THEME]
        val currentAccent = prefs[AppearancePrefs.ACCENT]
        val currentIntensity = prefs[AppearancePrefs.INTENSITY]
        val currentLanguage = prefs.getString(LocaleHelper.PREF_APP_LANGUAGE, LocaleHelper.LANGUAGE_SYSTEM) ?: LocaleHelper.LANGUAGE_SYSTEM
        val currentRevision = prefs.getLong(CUSTOM_THEME_REVISION_PREF, 0L)
        if (currentTheme != appliedTheme || currentAccent != appliedAccent || currentIntensity != appliedIntensity || currentRevision != appliedCustomRevision || currentLanguage != appliedLanguage) {
            window.setWindowAnimations(0)
            recreate()
            return
        }
        syncSystemTheme()
        applyStatusBarVisibility()
        applyWindowChrome()
        window.decorView.post {
            applyStatusBarVisibility()
            startRevealIfNeeded()
        }
    }

    protected open fun adjustWindowChrome(chrome: ThemeChrome): ThemeChrome = chrome

    fun refreshWindowChrome() {
        applyWindowChrome()
    }

    @Suppress("DEPRECATION")
    private fun applyWindowChrome() {
        val theme = appliedTheme ?: "system"
        val accent = appliedAccent ?: "material_you"
        val intensity = appliedIntensity ?: SurfaceIntensity.SOFT_TINT
        if (translucentWindow) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            return
        }
        val chrome = adjustWindowChrome(resolveThemeChrome(this, theme, accent, intensity))
        window.setBackgroundDrawable(ColorDrawable(chrome.background))
        window.statusBarColor = chrome.statusBar
        window.navigationBarColor = chrome.navigationBar
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = chrome.lightStatusBar
        controller.isAppearanceLightNavigationBars = chrome.lightNavigationBar
    }

    fun captureAndRecreate(newTheme: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val current = prefs[AppearancePrefs.THEME]
        if (current == newTheme) return
        captureScreenBitmap()
        prefs.edit().putString(AppearancePrefs.THEME.key, newTheme).commit()
        (application as? ClintApplication)?.applyNightMode()
        window.setWindowAnimations(0)
        recreate()
    }

    fun captureAndApplyAccentColor(newAccent: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val current = prefs[AppearancePrefs.ACCENT]
        if (current == newAccent) return
        val currentIntensity = prefs[AppearancePrefs.INTENSITY]
        if (currentIntensity == SurfaceIntensity.STRONG_TINT && !isBuiltInAccent(newAccent)) {
            prefs[AppearancePrefs.INTENSITY] = AppearancePrefs.INTENSITY.default
        }
        captureScreenBitmap()
        prefs.edit().putString(AppearancePrefs.ACCENT.key, newAccent).commit()
        window.setWindowAnimations(0)
        recreate()
    }

    fun captureAndApplySurfaceIntensity(newIntensity: SurfaceIntensity) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val current = prefs[AppearancePrefs.INTENSITY]
        if (current == newIntensity) return
        captureScreenBitmap()
        prefs.edit().putString(AppearancePrefs.INTENSITY.key, AppearancePrefs.INTENSITY.encode(newIntensity)).commit()
        window.setWindowAnimations(0)
        recreate()
    }

    fun captureAndRecreateForCustomTheme() {
        captureScreenBitmap()
        window.setWindowAnimations(0)
        recreate()
    }

    fun captureAndApplyLanguage(newLanguage: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val current = prefs.getString(LocaleHelper.PREF_APP_LANGUAGE, LocaleHelper.LANGUAGE_SYSTEM) ?: LocaleHelper.LANGUAGE_SYSTEM
        if (current == newLanguage) return
        captureScreenBitmap()
        prefs.edit().putString(LocaleHelper.PREF_APP_LANGUAGE, newLanguage).commit()
        window.setWindowAnimations(0)
        recreate()
    }

    private fun captureScreenBitmap() {
        val decor = window.decorView
        try {
            val bmp = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
            decor.draw(Canvas(bmp))
            ThemeRevealHolder.bitmap = bmp
            ThemeRevealHolder.cx = decor.width / 2
            ThemeRevealHolder.cy = decor.height / 2
        } catch (_: Exception) {
        }
    }

    private fun startRevealIfNeeded() {
        val (bmp, cx, cy) = ThemeRevealHolder.consume() ?: return
        if (isFinishing || isDestroyed) {
            bmp.recycle()
            return
        }

        val decor = window.decorView as? ViewGroup ?: run {
            bmp.recycle()
            return
        }

        val maxRadius = hypot(
            max(cx, decor.width - cx).toDouble(),
            max(cy, decor.height - cy).toDouble()
        ).toFloat()

        val overlay = ThemeRevealOverlay(this, bmp, cx, cy).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        decor.addView(overlay)

        ValueAnimator.ofFloat(0f, maxRadius).apply {
            duration = 450
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                overlay.revealRadius = it.animatedValue as Float
                overlay.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    decor.removeView(overlay)
                    bmp.recycle()
                }
            })
            start()
        }
    }

    private var openDialogCount = 0

    fun trackDialogShown() { openDialogCount++ }
    fun trackDialogDismissed() { if (openDialogCount > 0) openDialogCount-- }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && openDialogCount == 0) applyStatusBarVisibility()
    }

    open val systemBars: SystemBars get() = SystemBars.read(this)

    fun applyStatusBarFlagToDialog(dialog: Dialog) {
        dialog.window?.let(SystemBars.read(this)::applyTo)
        trackDialogShown()
        dialog.setOnDismissListener { trackDialogDismissed() }
    }

    private fun applyStatusBarVisibility() {
        SystemBars.read(this).applyTo(window)
        window.decorView.requestApplyInsets()
    }
}
