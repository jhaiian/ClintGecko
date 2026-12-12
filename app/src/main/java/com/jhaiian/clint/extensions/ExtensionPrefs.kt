package com.jhaiian.clint.extensions

import com.jhaiian.clint.util.BoolPref

object ExtensionPrefs {
    val AUTO_UPDATE = BoolPref("extensions_auto_update", true)
    val AUTO_UPDATE_WIFI_ONLY = BoolPref("extensions_auto_update_wifi_only", true)
    const val LAST_AUTO_UPDATE = "extensions_auto_update_last"
}
