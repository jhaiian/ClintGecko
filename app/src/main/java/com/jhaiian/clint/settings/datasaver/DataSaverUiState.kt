package com.jhaiian.clint.settings.datasaver

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateMapOf
import com.jhaiian.clint.util.BoolPref
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

class DataSaverUiState(private val prefs: SharedPreferences) {
    private val values = mutableStateMapOf<BoolPref, Boolean>().apply {
        DataSaverMode.SETTINGS.forEach { put(it, prefs[it]) }
    }

    operator fun get(pref: BoolPref): Boolean = values[pref] ?: prefs[pref]

    fun toggle(pref: BoolPref) {
        if (pref != DataSaverMode.ENABLED && !this[DataSaverMode.ENABLED]) return
        val newValue = !this[pref]
        prefs[pref] = newValue
        values[pref] = newValue
    }
}
