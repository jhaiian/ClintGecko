package com.jhaiian.clint.downloads.torrent

import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.IntentCompat
import java.util.Locale

internal object TorrentIntents {

    private const val ALIAS = "com.jhaiian.clint.downloads.ClintTorrentAlias"

    fun origin(intent: Intent): TorrentOrigin? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.data?.let(::fromAddress)
        Intent.ACTION_SEND -> fromShare(intent)
        else -> null
    }

    fun syncAlias(context: Context) {
        val alias = ComponentName(context, ALIAS)
        val state = if (TorrentLinks.opensInClint(context)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        val packageManager = context.packageManager
        if (packageManager.getComponentEnabledSetting(alias) != state) {
            packageManager.setComponentEnabledSetting(alias, state, PackageManager.DONT_KILL_APP)
        }
    }

    private fun fromAddress(address: Uri): TorrentOrigin? = when (address.scheme?.lowercase(Locale.ROOT)) {
        "magnet" -> TorrentLinks.findMagnet(address.toString())?.let { TorrentOrigin.Magnet(it) }
        ContentResolver.SCHEME_CONTENT, ContentResolver.SCHEME_FILE -> TorrentOrigin.Document(address)
        else -> null
    }

    private fun fromShare(intent: Intent): TorrentOrigin? = runCatching {
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { TorrentOrigin.Document(it) }
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.let(TorrentLinks::findMagnet)?.let { TorrentOrigin.Magnet(it) }
    }.getOrNull()
}
