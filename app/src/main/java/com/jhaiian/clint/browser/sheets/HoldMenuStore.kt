package com.jhaiian.clint.browser.sheets

import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.ui.graphics.vector.ImageVector
import com.jhaiian.clint.R

internal enum class HoldMenuItem(val isImage: Boolean, val titleRes: Int, val icon: ImageVector?) {
    LINK_NEW_TAB(false, R.string.link_open_in_new_tab, Icons.AutoMirrored.Filled.OpenInNew),
    LINK_BACKGROUND(false, R.string.link_open_new_tab_background, Icons.Filled.Tab),
    LINK_GROUP(false, R.string.link_open_in_new_tab_in_group, Icons.Filled.Workspaces),
    LINK_PRIVATE(false, R.string.link_open_incognito, Icons.Filled.VisibilityOff),
    LINK_CURRENT_TAB(false, R.string.preview_link_open_in_current_tab, Icons.Filled.Tab),
    LINK_PREVIEW(false, R.string.link_preview_page, Icons.Filled.ZoomIn),
    LINK_COPY_ADDRESS(false, R.string.link_copy_address, Icons.Filled.ContentCopy),
    LINK_COPY_TEXT(false, R.string.link_copy_text, Icons.Filled.ContentCopy),
    LINK_SHARE(false, R.string.link_share, Icons.Filled.Share),
    LINK_LUCKY(false, R.string.lucky_play_with, null),
    IMAGE_NEW_TAB(true, R.string.image_open_in_new_tab, Icons.AutoMirrored.Filled.OpenInNew),
    IMAGE_PRIVATE(true, R.string.image_open_incognito, Icons.Filled.VisibilityOff),
    IMAGE_DOWNLOAD(true, R.string.image_download, Icons.Filled.Download),
    IMAGE_CURRENT_TAB(true, R.string.image_open_in_current_tab, Icons.Filled.Tab),
    IMAGE_PREVIEW(true, R.string.image_preview, Icons.Filled.ZoomIn),
    IMAGE_COPY(true, R.string.image_copy, Icons.Filled.ContentCopy),
    IMAGE_SHARE(true, R.string.image_share, Icons.Filled.Share)
}

internal class HoldAction(
    val item: HoldMenuItem,
    val titleRes: Int = item.titleRes,
    val icon: ImageVector? = item.icon,
    val onClick: () -> Unit
)

internal data class HoldMenuLayout(val centered: Boolean, val order: List<HoldMenuItem>, val hidden: Set<HoldMenuItem>) {
    fun arrange(vararg actions: HoldAction?): List<HoldAction> =
        actions.filterNotNull().filterNot { it.item in hidden }.sortedBy { order.indexOf(it.item) }
}

internal object HoldMenuStore {
    private const val PREF_CENTERED = "hold_menu_centered"
    private const val PREF_ORDER = "hold_menu_order"
    private const val PREF_HIDDEN = "hold_menu_hidden"

    fun read(prefs: SharedPreferences): HoldMenuLayout {
        val saved = readItems(prefs, PREF_ORDER)
        val order = if (saved.isEmpty()) saved else saved + (HoldMenuItem.entries - saved.toSet())
        return HoldMenuLayout(prefs.getBoolean(PREF_CENTERED, false), order, readItems(prefs, PREF_HIDDEN).toSet())
    }

    fun writeCentered(prefs: SharedPreferences, centered: Boolean) {
        prefs.edit().putBoolean(PREF_CENTERED, centered).apply()
    }

    fun writeOrder(prefs: SharedPreferences, order: List<HoldMenuItem>) {
        writeItems(prefs, PREF_ORDER, order)
    }

    fun writeHidden(prefs: SharedPreferences, hidden: Collection<HoldMenuItem>) {
        writeItems(prefs, PREF_HIDDEN, hidden)
    }

    fun reset(prefs: SharedPreferences) {
        prefs.edit().remove(PREF_CENTERED).remove(PREF_ORDER).remove(PREF_HIDDEN).apply()
    }

    private fun readItems(prefs: SharedPreferences, key: String): List<HoldMenuItem> =
        prefs.getString(key, null).orEmpty().split(",").mapNotNull { name -> HoldMenuItem.entries.find { it.name == name } }

    private fun writeItems(prefs: SharedPreferences, key: String, items: Collection<HoldMenuItem>) {
        prefs.edit().putString(key, items.joinToString(",") { it.name }).apply()
    }
}
