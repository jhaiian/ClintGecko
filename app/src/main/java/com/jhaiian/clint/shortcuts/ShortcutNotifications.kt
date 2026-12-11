package com.jhaiian.clint.shortcuts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import com.jhaiian.clint.R
import com.jhaiian.clint.util.ignoreErrors

object ShortcutNotifications {

    private const val CHANNEL_PREFIX = "clint_shortcut_"

    fun shortcutFor(context: Context, host: String): WebAppShortcut? {
        if (host.isEmpty()) return null
        val site = ShortcutLinkScope.siteOf("https://$host") ?: return null
        return runCatching { ShortcutStore.getAll(context) }.getOrDefault(emptyList())
            .firstOrNull { it.overrides.notificationChannel && ShortcutLinkScope.siteOf(it.url) == site }
    }

    fun channelId(context: Context, shortcut: WebAppShortcut): String {
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channelFor(context, shortcut))
        return CHANNEL_PREFIX + shortcut.id
    }

    fun contentIntent(context: Context, shortcut: WebAppShortcut): PendingIntent =
        PendingIntent.getActivity(
            context,
            shortcut.id.hashCode(),
            ShortcutPinner.launchIntent(context, shortcut),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun sync(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val wanted = runCatching { ShortcutStore.getAll(context) }.getOrDefault(emptyList())
            .filter { it.overrides.notificationChannel }
        val wantedIds = wanted.map { CHANNEL_PREFIX + it.id }.toSet()
        ignoreErrors {
            manager.notificationChannels
                .filter { it.id.startsWith(CHANNEL_PREFIX) && it.id !in wantedIds }
                .forEach { manager.deleteNotificationChannel(it.id) }
            wanted.forEach { manager.createNotificationChannel(channelFor(context, it)) }
        }
    }

    private fun channelFor(context: Context, shortcut: WebAppShortcut): NotificationChannel =
        NotificationChannel(CHANNEL_PREFIX + shortcut.id, shortcut.name, NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = context.getString(R.string.shortcut_notification_channel_desc)
        }
}
