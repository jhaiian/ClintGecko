package com.jhaiian.clint.downloads.torrent

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadsActivity
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get

internal object TorrentCreatorNotice {

    private const val TAG = "com.jhaiian.clint.downloads.CREATED_TORRENT"
    private const val NOTIFICATION_ID = 9003

    fun show(context: Context, result: TorrentCreation) {
        if (TorrentCreator.isVisible || !PreferenceManager.getDefaultSharedPreferences(context)[DownloadSettingsKeys.PUSH_NOTIFICATIONS]) return
        val (title, text) = when (result) {
            is TorrentCreation.Done -> result.name to context.getString(R.string.torrent_create_notification_done)
            is TorrentCreation.Failed -> context.getString(R.string.torrent_create_failed_title) to result.message
            else -> return
        }
        val notification = NotificationCompat.Builder(context, ClintDownloadManager.EVENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(TAG, NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(TAG, NOTIFICATION_ID)

    fun openIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, DownloadsActivity::class.java)
            .setAction(DownloadsActivity.ACTION_CREATE_TORRENT)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
