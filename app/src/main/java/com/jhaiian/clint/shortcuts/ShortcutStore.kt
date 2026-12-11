package com.jhaiian.clint.shortcuts

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.jhaiian.clint.profiles.WebProfiles
import java.util.concurrent.ConcurrentHashMap

data class WebAppShortcut(
    val id: String,
    val url: String,
    val name: String,
    val iconPath: String?,
    val tabId: String?,
    val frameless: Boolean = true,
    val createdAt: Long = 0L,
    val profileId: String = WebProfiles.DEFAULT_ID,
    val separateApp: Boolean = false,
    val themeColor: Int? = null,
    val iconMaskable: Boolean = false,
    val linkScope: Boolean = false,
    val scopeUrl: String? = null,
    val overrides: ShortcutOverrides = ShortcutOverrides(),
    val iconStyle: ShortcutIconStyle = ShortcutIconStyle(),
    val folder: String? = null,
    val position: Int = 0,
    val lastOpenedAt: Long = 0L,
    val openCount: Int = 0,
    val shareUrl: String? = null
) {
    val opensAsApp: Boolean get() = frameless && separateApp
}

val customShortcutOrder: Comparator<WebAppShortcut> =
    compareBy<WebAppShortcut> { it.position }.thenByDescending { it.createdAt }

val mostUsedShortcutOrder: Comparator<WebAppShortcut> =
    compareByDescending<WebAppShortcut> { it.openCount }.thenByDescending { it.lastOpenedAt }.thenByDescending { it.createdAt }

object ShortcutStore {

    @Volatile private var db: ShortcutDatabase? = null

    private val urlChangedIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun markUrlChanged(id: String) {
        urlChangedIds.add(id)
    }

    fun consumeUrlChanged(id: String): Boolean = urlChangedIds.remove(id)

    private val columns = arrayOf(
        ShortcutDatabase.COL_ID,
        ShortcutDatabase.COL_URL,
        ShortcutDatabase.COL_NAME,
        ShortcutDatabase.COL_ICON_PATH,
        ShortcutDatabase.COL_TAB_ID,
        ShortcutDatabase.COL_FRAMELESS,
        ShortcutDatabase.COL_CREATED_AT,
        ShortcutDatabase.COL_PROFILE_ID,
        ShortcutDatabase.COL_SEPARATE_APP,
        ShortcutDatabase.COL_THEME_COLOR,
        ShortcutDatabase.COL_ICON_MASKABLE,
        ShortcutDatabase.COL_LINK_SCOPE,
        ShortcutDatabase.COL_SCOPE_URL,
        ShortcutDatabase.COL_OVERRIDES,
        ShortcutDatabase.COL_ICON_STYLE,
        ShortcutDatabase.COL_FOLDER,
        ShortcutDatabase.COL_POSITION,
        ShortcutDatabase.COL_LAST_OPENED,
        ShortcutDatabase.COL_OPEN_COUNT,
        ShortcutDatabase.COL_SHARE_URL
    )

    private fun db(context: Context): ShortcutDatabase {
        return db ?: synchronized(this) {
            db ?: ShortcutDatabase(context.applicationContext).also { db = it }
        }
    }

    private fun Cursor.toShortcut() = WebAppShortcut(
        id = getString(0),
        url = getString(1),
        name = getString(2),
        iconPath = getString(3),
        tabId = getString(4),
        frameless = getInt(5) == 1,
        createdAt = getLong(6),
        profileId = getString(7) ?: WebProfiles.DEFAULT_ID,
        separateApp = getInt(8) == 1,
        themeColor = if (isNull(9)) null else getInt(9),
        iconMaskable = getInt(10) == 1,
        linkScope = getInt(11) == 1,
        scopeUrl = getString(12),
        overrides = ShortcutOverrides.fromJson(getString(13)),
        iconStyle = ShortcutIconStyle.fromJson(getString(14)),
        folder = getString(15),
        position = getInt(16),
        lastOpenedAt = getLong(17),
        openCount = getInt(18),
        shareUrl = getString(19)
    )

    fun save(context: Context, shortcut: WebAppShortcut) {
        val values = ContentValues().apply {
            put(ShortcutDatabase.COL_ID, shortcut.id)
            put(ShortcutDatabase.COL_URL, shortcut.url)
            put(ShortcutDatabase.COL_NAME, shortcut.name)
            put(ShortcutDatabase.COL_ICON_PATH, shortcut.iconPath)
            put(ShortcutDatabase.COL_TAB_ID, shortcut.tabId)
            put(ShortcutDatabase.COL_CREATED_AT, if (shortcut.createdAt > 0L) shortcut.createdAt else System.currentTimeMillis())
            put(ShortcutDatabase.COL_FRAMELESS, if (shortcut.frameless) 1 else 0)
            put(ShortcutDatabase.COL_PROFILE_ID, shortcut.profileId)
            put(ShortcutDatabase.COL_SEPARATE_APP, if (shortcut.separateApp) 1 else 0)
            put(ShortcutDatabase.COL_THEME_COLOR, shortcut.themeColor)
            put(ShortcutDatabase.COL_ICON_MASKABLE, if (shortcut.iconMaskable) 1 else 0)
            put(ShortcutDatabase.COL_LINK_SCOPE, if (shortcut.linkScope) 1 else 0)
            put(ShortcutDatabase.COL_SCOPE_URL, shortcut.scopeUrl)
            put(ShortcutDatabase.COL_OVERRIDES, shortcut.overrides.toJson())
            put(ShortcutDatabase.COL_ICON_STYLE, shortcut.iconStyle.toJson())
            put(ShortcutDatabase.COL_FOLDER, shortcut.folder)
            put(ShortcutDatabase.COL_POSITION, topPosition(context))
            put(ShortcutDatabase.COL_SHARE_URL, shortcut.shareUrl)
        }
        db(context).writableDatabase.insertWithOnConflict(
            ShortcutDatabase.TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private fun topPosition(context: Context): Int =
        db(context).readableDatabase.rawQuery(
            "SELECT MIN(${ShortcutDatabase.COL_POSITION}) FROM ${ShortcutDatabase.TABLE}", null
        ).use { if (it.moveToFirst() && !it.isNull(0)) it.getInt(0) - 1 else 0 }

    fun get(context: Context, id: String): WebAppShortcut? {
        val cursor = db(context).readableDatabase.query(
            ShortcutDatabase.TABLE, columns,
            "${ShortcutDatabase.COL_ID} = ?", arrayOf(id), null, null, null
        )
        return cursor.use { if (it.moveToFirst()) it.toShortcut() else null }
    }

    fun getAll(context: Context): List<WebAppShortcut> {
        val cursor = db(context).readableDatabase.query(
            ShortcutDatabase.TABLE, columns, null, null, null, null,
            "${ShortcutDatabase.COL_CREATED_AT} DESC"
        )
        val list = mutableListOf<WebAppShortcut>()
        cursor.use { while (it.moveToNext()) list.add(it.toShortcut()) }
        return list
    }

    fun framelessIds(context: Context): Set<String> {
        val cursor = db(context).readableDatabase.query(
            ShortcutDatabase.TABLE, arrayOf(ShortcutDatabase.COL_ID),
            "${ShortcutDatabase.COL_FRAMELESS} = 1", null, null, null, null
        )
        val ids = mutableSetOf<String>()
        cursor.use { while (it.moveToNext()) ids.add(it.getString(0)) }
        return ids
    }

    fun separateAppIds(context: Context): Set<String> {
        val cursor = db(context).readableDatabase.query(
            ShortcutDatabase.TABLE, arrayOf(ShortcutDatabase.COL_ID),
            "${ShortcutDatabase.COL_FRAMELESS} = 1 AND ${ShortcutDatabase.COL_SEPARATE_APP} = 1", null, null, null, null
        )
        val ids = mutableSetOf<String>()
        cursor.use { while (it.moveToNext()) ids.add(it.getString(0)) }
        return ids
    }

    fun update(context: Context, shortcut: WebAppShortcut) {
        val values = ContentValues().apply {
            put(ShortcutDatabase.COL_URL, shortcut.url)
            put(ShortcutDatabase.COL_NAME, shortcut.name)
            put(ShortcutDatabase.COL_ICON_PATH, shortcut.iconPath)
            put(ShortcutDatabase.COL_FRAMELESS, if (shortcut.frameless) 1 else 0)
            put(ShortcutDatabase.COL_PROFILE_ID, shortcut.profileId)
            put(ShortcutDatabase.COL_SEPARATE_APP, if (shortcut.separateApp) 1 else 0)
            put(ShortcutDatabase.COL_THEME_COLOR, shortcut.themeColor)
            put(ShortcutDatabase.COL_ICON_MASKABLE, if (shortcut.iconMaskable) 1 else 0)
            put(ShortcutDatabase.COL_LINK_SCOPE, if (shortcut.linkScope) 1 else 0)
            put(ShortcutDatabase.COL_SCOPE_URL, shortcut.scopeUrl)
            put(ShortcutDatabase.COL_OVERRIDES, shortcut.overrides.toJson())
            put(ShortcutDatabase.COL_ICON_STYLE, shortcut.iconStyle.toJson())
            put(ShortcutDatabase.COL_SHARE_URL, shortcut.shareUrl)
        }
        db(context).writableDatabase.update(
            ShortcutDatabase.TABLE, values, "${ShortcutDatabase.COL_ID} = ?", arrayOf(shortcut.id)
        )
    }

    fun clearProfile(context: Context, profileId: String) {
        val values = ContentValues().apply { put(ShortcutDatabase.COL_PROFILE_ID, WebProfiles.DEFAULT_ID) }
        db(context).writableDatabase.update(
            ShortcutDatabase.TABLE, values, "${ShortcutDatabase.COL_PROFILE_ID} = ?", arrayOf(profileId)
        )
    }

    fun updateTabId(context: Context, id: String, tabId: String) {
        val values = ContentValues().apply { put(ShortcutDatabase.COL_TAB_ID, tabId) }
        db(context).writableDatabase.update(
            ShortcutDatabase.TABLE, values, "${ShortcutDatabase.COL_ID} = ?", arrayOf(id)
        )
    }

    fun recordOpen(context: Context, id: String) {
        db(context).writableDatabase.execSQL(
            "UPDATE ${ShortcutDatabase.TABLE} SET ${ShortcutDatabase.COL_LAST_OPENED} = ?, " +
                "${ShortcutDatabase.COL_OPEN_COUNT} = ${ShortcutDatabase.COL_OPEN_COUNT} + 1 WHERE ${ShortcutDatabase.COL_ID} = ?",
            arrayOf<Any>(System.currentTimeMillis(), id)
        )
    }

    fun setPositions(context: Context, orderedIds: List<String>) {
        val database = db(context).writableDatabase
        database.beginTransaction()
        try {
            orderedIds.forEachIndexed { index, id ->
                val values = ContentValues().apply { put(ShortcutDatabase.COL_POSITION, index) }
                database.update(ShortcutDatabase.TABLE, values, "${ShortcutDatabase.COL_ID} = ?", arrayOf(id))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    fun setFolder(context: Context, ids: Collection<String>, folder: String?) {
        val database = db(context).writableDatabase
        val values = ContentValues().apply { put(ShortcutDatabase.COL_FOLDER, folder) }
        database.beginTransaction()
        try {
            ids.forEach { id ->
                database.update(ShortcutDatabase.TABLE, values, "${ShortcutDatabase.COL_ID} = ?", arrayOf(id))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    fun renameFolder(context: Context, from: String, to: String?) {
        val values = ContentValues().apply { put(ShortcutDatabase.COL_FOLDER, to) }
        db(context).writableDatabase.update(
            ShortcutDatabase.TABLE, values, "${ShortcutDatabase.COL_FOLDER} = ?", arrayOf(from)
        )
    }

    fun delete(context: Context, id: String) {
        db(context).writableDatabase.delete(
            ShortcutDatabase.TABLE, "${ShortcutDatabase.COL_ID} = ?", arrayOf(id)
        )
    }
}
