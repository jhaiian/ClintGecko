package com.jhaiian.clint.shortcuts

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.preference.PreferenceManager
import com.jhaiian.clint.profiles.WebProfiles

internal class ShortcutDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val appContext: Context = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE $TABLE (
                $COL_ID         TEXT    PRIMARY KEY,
                $COL_URL        TEXT    NOT NULL,
                $COL_NAME       TEXT    NOT NULL,
                $COL_ICON_PATH  TEXT,
                $COL_TAB_ID     TEXT,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_FRAMELESS  INTEGER NOT NULL DEFAULT 1,
                $COL_PROFILE_ID TEXT    NOT NULL DEFAULT '${WebProfiles.DEFAULT_ID}',
                $COL_SEPARATE_APP INTEGER NOT NULL DEFAULT 0,
                $COL_THEME_COLOR INTEGER,
                $COL_ICON_MASKABLE INTEGER NOT NULL DEFAULT 0,
                $COL_LINK_SCOPE INTEGER NOT NULL DEFAULT 0,
                $COL_SCOPE_URL TEXT,
                $COL_OVERRIDES TEXT,
                $COL_ICON_STYLE TEXT,
                $COL_FOLDER TEXT,
                $COL_POSITION INTEGER NOT NULL DEFAULT 0,
                $COL_LAST_OPENED INTEGER NOT NULL DEFAULT 0,
                $COL_OPEN_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_SHARE_URL TEXT
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_FRAMELESS INTEGER NOT NULL DEFAULT 1")
            val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
            if (!prefs.getBoolean(LEGACY_FRAMELESS_PREF, true)) {
                db.execSQL("UPDATE $TABLE SET $COL_FRAMELESS = 0")
            }
            prefs.edit().remove(LEGACY_FRAMELESS_PREF).apply()
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_PROFILE_ID TEXT NOT NULL DEFAULT '${WebProfiles.DEFAULT_ID}'")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_SEPARATE_APP INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_THEME_COLOR INTEGER")
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_ICON_MASKABLE INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_LINK_SCOPE INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_SCOPE_URL TEXT")
        }
        if (oldVersion < 7) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_OVERRIDES TEXT")
        }
        if (oldVersion < 8) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_ICON_STYLE TEXT")
        }
        if (oldVersion < 9) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_FOLDER TEXT")
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_POSITION INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_LAST_OPENED INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_OPEN_COUNT INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE $TABLE SET $COL_POSITION = (SELECT COUNT(*) FROM $TABLE AS other WHERE other.$COL_CREATED_AT > $TABLE.$COL_CREATED_AT)")
        }
        if (oldVersion < 10) {
            db.execSQL("ALTER TABLE $TABLE ADD COLUMN $COL_SHARE_URL TEXT")
        }
    }

    companion object {
        const val DB_NAME = "clint_shortcuts.db"
        const val DB_VERSION = 10
        const val TABLE = "shortcuts"
        const val COL_ID = "id"
        const val COL_URL = "url"
        const val COL_NAME = "name"
        const val COL_ICON_PATH = "icon_path"
        const val COL_TAB_ID = "tab_id"
        const val COL_CREATED_AT = "created_at"
        const val COL_FRAMELESS = "frameless"
        const val COL_PROFILE_ID = "profile_id"
        const val COL_SEPARATE_APP = "separate_app"
        const val COL_THEME_COLOR = "theme_color"
        const val COL_ICON_MASKABLE = "icon_maskable"
        const val COL_LINK_SCOPE = "link_scope"
        const val COL_SCOPE_URL = "scope_url"
        const val COL_OVERRIDES = "overrides"
        const val COL_ICON_STYLE = "icon_style"
        const val COL_FOLDER = "folder"
        const val COL_POSITION = "position"
        const val COL_LAST_OPENED = "last_opened"
        const val COL_OPEN_COUNT = "open_count"
        const val COL_SHARE_URL = "share_url"
        private const val LEGACY_FRAMELESS_PREF = "shortcut_frameless_enabled"
    }
}
