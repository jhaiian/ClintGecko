package com.jhaiian.clint.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.jhaiian.clint.browser.MainActivity
import androidx.preference.PreferenceManager

object ShortcutPinner {

    fun isSupported(context: Context): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun isPinned(context: Context, shortcutId: String): Boolean = shortcutId in pinnedIds(context)

    fun pinnedIds(context: Context): Set<String> = runCatching {
        context.getSystemService(ShortcutManager::class.java)
            ?.pinnedShortcuts
            ?.filter { it.isEnabled }
            ?.mapTo(mutableSetOf()) { it.id }
    }.getOrNull().orEmpty()

    fun launchIntent(context: Context, shortcut: WebAppShortcut): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(shortcut.url)).apply {
            setClass(context, ShortcutLaunchActivity::class.java)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_SHORTCUT_ID, shortcut.id)
        }

    fun infoBuilder(context: Context, shortcut: WebAppShortcut): ShortcutInfoCompat.Builder =
        ShortcutInfoCompat.Builder(context, shortcut.id)
            .setShortLabel(shortcut.name)
            .setLongLabel(shortcut.name)
            .setIcon(ShortcutIconRenderer.render(context, shortcut).toIconCompat())
            .setIntent(launchIntent(context, shortcut))

    fun requestPin(context: Context, shortcut: WebAppShortcut): Boolean =
        ShortcutManagerCompat.requestPinShortcut(context, infoBuilder(context, shortcut).build(), null)

    fun migrateLaunchIntents(context: Context) {
        val appContext = context.applicationContext
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        if (prefs.getBoolean(PREF_LAUNCH_INTENTS_MIGRATED, false)) return
        Thread {
            val infos = runCatching { ShortcutStore.getAll(appContext) }.getOrDefault(emptyList()).mapNotNull { shortcut ->
                runCatching {
                    ShortcutInfoCompat.Builder(appContext, shortcut.id)
                        .setShortLabel(shortcut.name)
                        .setLongLabel(shortcut.name)
                        .setIntent(launchIntent(appContext, shortcut))
                        .build()
                }.getOrNull()
            }
            val updated = infos.isEmpty() || runCatching { ShortcutManagerCompat.updateShortcuts(appContext, infos) }.getOrDefault(false)
            if (updated) prefs.edit().putBoolean(PREF_LAUNCH_INTENTS_MIGRATED, true).apply()
        }.start()
    }

    private const val PREF_LAUNCH_INTENTS_MIGRATED = "shortcut_launch_intents_migrated"
}
