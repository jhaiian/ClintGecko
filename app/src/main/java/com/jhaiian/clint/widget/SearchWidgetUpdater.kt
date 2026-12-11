package com.jhaiian.clint.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.glance.appwidget.updateAll
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.CustomSearchEnginesKey
import com.jhaiian.clint.browser.SearchEngineKey
import com.jhaiian.clint.customtheme.CUSTOM_THEME_REVISION_PREF
import com.jhaiian.clint.ui.theme.AppearancePrefs
import com.jhaiian.clint.util.LocaleHelper
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object SearchWidgetUpdater {

    private val watchedKeys = setOf(
        SearchEngineKey,
        CustomSearchEnginesKey,
        AppearancePrefs.THEME.key,
        AppearancePrefs.ACCENT.key,
        AppearancePrefs.INTENSITY.key,
        CUSTOM_THEME_REVISION_PREF,
        LocaleHelper.PREF_APP_LANGUAGE
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun install(context: Context) {
        val app = context.applicationContext
        val registered = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in watchedKeys) refresh(app)
        }
        listener = registered
        PreferenceManager.getDefaultSharedPreferences(app).registerOnSharedPreferenceChangeListener(registered)
    }

    private fun refresh(context: Context) {
        scope.launch {
            ignoreErrors { SearchWidget(wide = false).updateAll(context) }
            ignoreErrors { SearchWidget(wide = true).updateAll(context) }
        }
    }
}
