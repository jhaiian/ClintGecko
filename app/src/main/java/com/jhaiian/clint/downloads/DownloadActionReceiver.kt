package com.jhaiian.clint.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jhaiian.clint.downloads.torrent.TorrentSeeding

class DownloadActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PAUSE  = "com.jhaiian.clint.DOWNLOAD_PAUSE"
        const val ACTION_RESUME = "com.jhaiian.clint.DOWNLOAD_RESUME"
        const val ACTION_CANCEL = "com.jhaiian.clint.DOWNLOAD_CANCEL"
        const val ACTION_PAUSE_SEEDING = "com.jhaiian.clint.TORRENT_PAUSE_SEEDING"
        const val ACTION_RESUME_SEEDING = "com.jhaiian.clint.TORRENT_RESUME_SEEDING"
        const val ACTION_STOP_SEEDING = "com.jhaiian.clint.TORRENT_STOP_SEEDING"
        const val EXTRA_ID = "download_id"
        private val SEEDING_ACTIONS = setOf(ACTION_PAUSE_SEEDING, ACTION_RESUME_SEEDING, ACTION_STOP_SEEDING)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        val action = intent.action
        if (id == -1 && action !in SEEDING_ACTIONS) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        ClintDownloadManager.init(appContext).invokeOnCompletion {
            try {
                when (action) {
                    ACTION_PAUSE  -> ClintDownloadManager.pauseByUser(appContext, id)
                    ACTION_RESUME -> ClintDownloadManager.resume(appContext, id)
                    ACTION_CANCEL -> ClintDownloadManager.cancel(appContext, id)
                    ACTION_PAUSE_SEEDING -> TorrentSeeding.pauseByUser(appContext)
                    ACTION_RESUME_SEEDING -> TorrentSeeding.resumeByUser(appContext)
                    ACTION_STOP_SEEDING -> TorrentSeeding.stopAll()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
