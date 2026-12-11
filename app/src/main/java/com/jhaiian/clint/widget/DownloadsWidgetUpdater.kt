package com.jhaiian.clint.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.downloads.DownloadWait
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object DownloadsWidgetUpdater {

    private const val UPDATE_INTERVAL_MS = 2000L
    private const val SPEED_STEP_BYTES = 64L * 1024L

    private data class Signature(
        val id: Int,
        val status: DownloadStatus,
        val wait: DownloadWait,
        val percent: Int,
        val speedStep: Long
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun install(context: Context) {
        val app = context.applicationContext
        scope.launch {
            ClintDownloadManager.downloadsFlow
                .map { items ->
                    items.filter { it.status in DownloadStatus.NOT_FINISHED && !it.isIncognito }
                        .map { Signature(it.id, it.status, it.wait, it.progressPercent, it.speedBytesPerSec / SPEED_STEP_BYTES) }
                }
                .distinctUntilChanged()
                .conflate()
                .collect {
                    ignoreErrors {
                        if (GlanceAppWidgetManager(app).getGlanceIds(DownloadsWidget::class.java).isNotEmpty()) {
                            DownloadsWidget().updateAll(app)
                        }
                    }
                    delay(UPDATE_INTERVAL_MS)
                }
        }
    }
}
