package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.net.Uri
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal sealed interface TorrentCreation {
    data object Choosing : TorrentCreation
    data object Reading : TorrentCreation
    data class Ready(val files: TorrentFiles) : TorrentCreation
    data class Working(val name: String, val percent: Int) : TorrentCreation
    data class Done(val name: String, val infoHash: String, val magnet: String, val isSeeding: Boolean) : TorrentCreation
    data class Failed(val message: String) : TorrentCreation
}

internal object TorrentCreator {

    private val states = MutableStateFlow<TorrentCreation>(TorrentCreation.Choosing)
    val state: StateFlow<TorrentCreation> = states

    @Volatile var isVisible = false
    private var job: Job? = null

    fun readFiles(context: Context, uris: List<Uri>) =
        run(context, TorrentCreation.Reading) { TorrentCreation.Ready(TorrentFiles.ofFiles(it, uris)) }

    fun readFolder(context: Context, tree: Uri) =
        run(context, TorrentCreation.Reading) { TorrentCreation.Ready(TorrentFiles.ofFolder(it, tree)) }

    fun create(context: Context, files: TorrentFiles, name: String, seeds: Boolean) {
        run(context, TorrentCreation.Working(name, 0)) { TorrentMaker(it, files, name, ::showProgress).make(seeds) }
        TorrentSeedingService.start(context)
    }

    fun reset() {
        job?.cancel()
        states.value = TorrentCreation.Choosing
    }

    private fun run(context: Context, first: TorrentCreation, work: suspend (Context) -> TorrentCreation) {
        job?.cancel()
        states.value = first
        val appContext = context.applicationContext
        job = ClintDownloadManager.applicationScope.launch(Dispatchers.IO) {
            val result = try {
                work(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                DownloadLog.e(DownloadLog.GLOBAL_ID, "TORRENT") { "Creating a torrent failed (${e.javaClass.simpleName}: ${e.message})" }
                TorrentCreation.Failed(messageOf(appContext, e))
            }
            ensureActive()
            states.value = result
            if (first is TorrentCreation.Working) TorrentCreatorNotice.show(appContext, result)
        }
    }

    private fun showProgress(percent: Int) = states.update { if (it is TorrentCreation.Working) it.copy(percent = percent) else it }

    private fun messageOf(context: Context, error: Throwable): String =
        (error as? TorrentException)?.message ?: context.getString(R.string.torrent_create_error_read)
}
