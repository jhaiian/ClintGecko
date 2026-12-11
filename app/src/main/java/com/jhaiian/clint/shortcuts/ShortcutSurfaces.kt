package com.jhaiian.clint.shortcuts

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.glance.appwidget.updateAll
import com.jhaiian.clint.R
import com.jhaiian.clint.appicon.AppIcon
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.shortcuts.widget.ShortcutsWidget
import com.jhaiian.clint.util.LocaleHelper
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object ShortcutSurfaces {

    const val SHARE_CATEGORY = "com.jhaiian.clint.category.WEB_APP_SHARE_TARGET"
    private const val MAX_MENU_ITEMS = 4
    private const val NEW_TAB_ID = "clint_new_tab"
    private const val NEW_INCOGNITO_TAB_ID = "clint_new_incognito_tab"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()

    fun recordLaunch(context: Context, shortcutId: String) {
        val app = context.applicationContext
        scope.launch {
            ShortcutStore.recordOpen(app, shortcutId)
            ignoreErrors { ShortcutManagerCompat.reportShortcutUsed(app, shortcutId) }
            sync(app)
        }
    }

    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch { sync(app) }
    }

    private suspend fun sync(context: Context) = mutex.withLock {
        syncLauncherMenu(context)
        runCatching { ShortcutsWidget().updateAll(context) }
    }

    private fun syncLauncherMenu(context: Context) {
        val limit = minOf(MAX_MENU_ITEMS, ShortcutManagerCompat.getMaxShortcutCountPerActivity(context))
        val activity = AppIcon.current(context).component(context)
        val localized = LocaleHelper.wrapContext(context)
        val tabInfos = listOf(
            tabInfo(localized, activity, NEW_TAB_ID, R.string.new_tab, R.drawable.ic_shortcut_new_tab, MainActivity.ACTION_NEW_TAB, 0),
            tabInfo(localized, activity, NEW_INCOGNITO_TAB_ID, R.string.new_incognito_tab, R.drawable.ic_shortcut_incognito, MainActivity.ACTION_NEW_INCOGNITO_TAB, 1)
        )
        val webAppInfos = ShortcutStore.getAll(context)
            .sortedWith(mostUsedShortcutOrder)
            .take((limit - tabInfos.size).coerceAtLeast(0))
            .mapIndexed { index, shortcut ->
                ShortcutPinner.infoBuilder(context, shortcut)
                    .setActivity(activity)
                    .setRank(tabInfos.size + index)
                    .setLongLived(true)
                    .setCategories(setOf(SHARE_CATEGORY))
                    .build()
            }
        ignoreErrors { ShortcutManagerCompat.setDynamicShortcuts(context, tabInfos + webAppInfos) }
    }

    private fun tabInfo(
        context: Context,
        activity: ComponentName,
        id: String,
        @StringRes label: Int,
        @DrawableRes icon: Int,
        action: String,
        rank: Int
    ): ShortcutInfoCompat {
        val text = context.getString(label)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(text)
            .setLongLabel(text)
            .setIcon(IconCompat.createWithResource(context, icon))
            .setIntent(
                Intent(action).apply {
                    setClass(context, MainActivity::class.java)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            .setActivity(activity)
            .setRank(rank)
            .build()
    }
}
