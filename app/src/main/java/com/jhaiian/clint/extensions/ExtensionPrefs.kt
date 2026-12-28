package com.jhaiian.clint.extensions

import androidx.annotation.StringRes
import com.jhaiian.clint.R
import com.jhaiian.clint.util.BoolPref
import com.jhaiian.clint.util.EnumPref

enum class ExtensionPopupStyle(val key: String, @StringRes val titleRes: Int, @StringRes val descRes: Int) {
    DIALOG("dialog", R.string.ext_popup_style_dialog, R.string.ext_popup_style_dialog_desc),
    BOTTOM_SHEET("bottom_sheet", R.string.ext_popup_style_bottom_sheet, R.string.ext_popup_style_bottom_sheet_desc),
    FULL_SCREEN("full_screen", R.string.ext_popup_style_full_screen, R.string.ext_popup_style_full_screen_desc),
    COMPACT("compact", R.string.ext_popup_style_compact, R.string.ext_popup_style_compact_desc)
}

object ExtensionPrefs {
    val AUTO_UPDATE = BoolPref("extensions_auto_update", true)
    val AUTO_UPDATE_WIFI_ONLY = BoolPref("extensions_auto_update_wifi_only", true)
    val POPUP_STYLE = EnumPref("extension_popup_style", ExtensionPopupStyle.DIALOG, ExtensionPopupStyle.entries, ExtensionPopupStyle::key)
    const val LAST_AUTO_UPDATE = "extensions_auto_update_last"
}
