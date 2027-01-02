package com.jhaiian.clint.browser.webview

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.BrowserHosts
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.settings.sitepermissions.SiteDecision
import com.jhaiian.clint.settings.sitepermissions.SitePermissionDatabase
import com.jhaiian.clint.settings.sitepermissions.SitePermissionManager
import com.jhaiian.clint.shortcuts.ShortcutNotifications
import com.jhaiian.clint.util.ignoreErrors
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate

object ClintWebNotifications {

    const val CHANNEL_ID = "clint_web_notifications"
    private const val ACTION_CLICK = "com.jhaiian.clint.action.WEB_NOTIFICATION"
    private const val EXTRA_NOTIFICATION = "extra_web_notification"
    private const val CLICK_WINDOW_MS = 10_000L

    private var clickedAt = 0L
    private var clickedProfileId = WebProfiles.DEFAULT_ID

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.web_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.web_notification_channel_desc)
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) createChannel(context)
    }

    fun install(context: Context, runtime: GeckoRuntime) {
        val appContext = context.applicationContext
        runtime.webNotificationDelegate = object : WebNotificationDelegate {
            override fun onShowNotification(notification: WebNotification) {
                ClintGecko.main.post { show(appContext, notification) }
            }

            override fun onCloseNotification(notification: WebNotification) {
                ClintGecko.main.post { cancel(appContext, notification) }
            }
        }
        runtime.serviceWorkerDelegate =
            GeckoRuntime.ServiceWorkerDelegate { url -> BrowserHosts.openWindow(url, clickedProfileId) }
    }

    fun open(context: Context, intent: Intent): Boolean {
        if (intent.action != ACTION_CLICK) return false
        ignoreErrors {
            val notification = IntentCompat.getParcelableExtra(intent, EXTRA_NOTIFICATION, WebNotification::class.java) ?: return true
            clickedAt = SystemClock.elapsedRealtime()
            clickedProfileId = WebProfiles.profileOfOrigin(context, notification.origin)
            ClintGecko.init(context)
            notification.click()
        }
        return true
    }

    fun wasJustOpened(): Boolean = clickedAt != 0L && SystemClock.elapsedRealtime() - clickedAt < CLICK_WINDOW_MS

    private fun clickIntent(context: Context, notification: WebNotification, id: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_CLICK)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_NOTIFICATION, notification),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun hostOf(notification: WebNotification): String =
        notification.source?.let { runCatching { Uri.parse(it).host }.getOrNull() }.orEmpty()

    private fun idOf(notification: WebNotification, host: String): Int =
        if (notification.tag.isNotEmpty()) (host + notification.tag).hashCode() else System.currentTimeMillis().toInt()

    private fun show(context: Context, notification: WebNotification) {
        if (notification.privateBrowsing) return
        val host = hostOf(notification)
        if (expectedValue(context, host) == ContentPermission.VALUE_DENY) {
            ignoreErrors { notification.dismiss() }
            return
        }
        val shortcut = ShortcutNotifications.shortcutFor(context, host)
        val channelId = if (shortcut != null) ShortcutNotifications.channelId(context, shortcut) else {
            ensureChannel(context)
            CHANNEL_ID
        }
        val title = notification.title.orEmpty()
        val body = notification.text.orEmpty()
        val id = idOf(notification, host)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(if (host.isNotEmpty() && shortcut == null) "$host: $title" else title)
            .setAutoCancel(true)
        if (shortcut != null) {
            builder.setSubText(shortcut.name)
            builder.setContentIntent(ShortcutNotifications.contentIntent(context, shortcut))
        } else {
            builder.setContentIntent(clickIntent(context, notification, id))
        }
        if (body.isNotEmpty()) builder.setContentText(body)
        if (notification.silent) builder.setSilent(true)
        ignoreErrors {
            context.getSystemService(NotificationManager::class.java)?.notify(id, builder.build())
            notification.show()
        }
    }

    private fun cancel(context: Context, notification: WebNotification) {
        if (notification.tag.isEmpty()) return
        val host = hostOf(notification)
        ignoreErrors { context.getSystemService(NotificationManager::class.java)?.cancel(idOf(notification, host)) }
    }

    fun expectedValue(context: Context, origin: String): Int =
        when (SitePermissionManager.decide(context, origin, SitePermissionDatabase.TYPE_NOTIFICATION)) {
            SiteDecision.ALLOW -> ContentPermission.VALUE_ALLOW
            SiteDecision.DENY -> ContentPermission.VALUE_DENY
            SiteDecision.ASK -> ContentPermission.VALUE_PROMPT
        }

    fun reconcile(context: Context, perms: List<ContentPermission>) {
        val perm = perms.firstOrNull { it.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION } ?: return
        if (perm.privateMode) return
        val expected = runCatching { expectedValue(context, perm.uri) }.getOrNull() ?: return
        if (perm.value == expected) return
        ignoreErrors { ClintGecko.runtime.storageController.setPermission(perm, expected) }
    }
}
