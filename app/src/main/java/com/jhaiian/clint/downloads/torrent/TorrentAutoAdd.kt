package com.jhaiian.clint.downloads.torrent

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadCategories
import com.jhaiian.clint.downloads.resolveSpeedLimitBytesPerSec
import com.jhaiian.clint.settings.downloads.DownloadSettingsKeys
import com.jhaiian.clint.util.get

internal object TorrentAutoAdd {

    fun isListed(infoHash: String): Boolean =
        ClintDownloadManager.downloadsFlow.value.any { it.torrent?.infoHash == infoHash }

    fun requestFor(context: Context, magnet: TorrentMagnet) = TorrentRequest(
        source = TorrentSource(infoHash = magnet.infoHash, magnet = magnet.link, order = order(context)),
        name = magnet.name,
        totalBytes = -1L,
        biggestFileBytes = -1L,
        metadata = null
    )

    fun requestFor(context: Context, metadata: TorrentMetadata) = TorrentRequest(
        source = metadata.source().copy(order = order(context)),
        name = TorrentPaths.rootName(metadata),
        totalBytes = metadata.about.totalBytes,
        biggestFileBytes = metadata.files.maxOf { it.size },
        metadata = metadata
    )

    private fun order(context: Context): TorrentPieceOrder {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return TorrentPieceOrder(
            sequential = prefs[DownloadSettingsKeys.TORRENT_SEQUENTIAL],
            edgesFirst = prefs[DownloadSettingsKeys.TORRENT_EDGES_FIRST]
        )
    }

    fun enqueue(context: Context, request: TorrentRequest, profileId: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val locationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE]
        ClintDownloadManager.enqueueTorrent(
            context, request.source, request.name, request.totalBytes, request.metadata,
            retryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED],
            unmeteredOnly = prefs[DownloadSettingsKeys.TORRENT_UNMETERED_ONLY],
            speedLimitBytesPerSec = resolveSpeedLimitBytesPerSec(
                context, prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT], prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT]
            ),
            locationMode = locationMode,
            customLocationUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)
                .takeIf { locationMode == DownloadSettingsKeys.MODE_CUSTOM },
            categorizeEnabled = DownloadCategories.isEnabled(context),
            isIncognito = false,
            profileId = profileId
        )
    }
}
