package com.jhaiian.clint.media

import android.content.Context
import androidx.preference.PreferenceManager

object MediaPlaybackSettings {
    const val PREF_BACKGROUND_PLAYBACK = "background_playback_enabled"

    @Volatile
    var override: Boolean? = null

    fun isBackgroundPlaybackEnabled(context: Context): Boolean =
        override ?: PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_BACKGROUND_PLAYBACK, true)
}
