package com.jhaiian.clint.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object BookmarksWidgetUpdater {

    private const val DEBOUNCE_MS = 600L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pending: Job? = null

    fun refresh(context: Context) {
        val app = context.applicationContext
        synchronized(this) {
            pending?.cancel()
            pending = scope.launch {
                delay(DEBOUNCE_MS)
                ignoreErrors { BookmarksWidget().updateAll(app) }
            }
        }
    }
}
