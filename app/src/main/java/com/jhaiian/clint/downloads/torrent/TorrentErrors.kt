package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.DownloadFailure
import com.jhaiian.clint.downloads.DownloadRetryPolicy
import com.jhaiian.clint.downloads.FailureKind
import java.io.IOException

internal class TorrentException(message: String) : IOException(message) {
    constructor(context: Context, @StringRes message: Int) : this(context.getString(message))
}

internal object TorrentErrors {

    private const val TOO_LARGE = "File too large"
    private val NOT_ALLOWED = listOf("Permission denied", "Operation not permitted", "Read-only file system")

    fun failure(context: Context, error: Throwable): DownloadFailure {
        val message = error.message ?: context.getString(R.string.download_error_unknown)
        return when {
            error is TorrentException -> DownloadFailure(message, FailureKind.NEEDS_USER_ACTION)
            error is LinkageError -> needsUser(context, R.string.torrent_error_engine)
            TOO_LARGE in message -> needsUser(context, R.string.torrent_error_file_too_large)
            NOT_ALLOWED.any { it in message } -> needsUser(context, R.string.torrent_error_storage)
            else -> DownloadFailure(message, DownloadRetryPolicy.kindOfMessage(message))
        }
    }

    private fun needsUser(context: Context, @StringRes message: Int): DownloadFailure =
        DownloadFailure(context.getString(message), FailureKind.NEEDS_USER_ACTION)
}
