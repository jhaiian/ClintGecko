package com.jhaiian.clint.downloads.torrent.feeds

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class TorrentFeedDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $FEEDS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                url TEXT NOT NULL,
                name TEXT NOT NULL,
                profile_id TEXT NOT NULL,
                auto_enabled INTEGER NOT NULL DEFAULT 0,
                auto_include TEXT NOT NULL DEFAULT '',
                auto_exclude TEXT NOT NULL DEFAULT '',
                auto_once INTEGER NOT NULL DEFAULT 1,
                auto_since INTEGER NOT NULL DEFAULT 0,
                checked_at INTEGER NOT NULL DEFAULT 0,
                opened_at INTEGER NOT NULL DEFAULT 0,
                failure TEXT NOT NULL DEFAULT '',
                UNIQUE (url, profile_id)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $ENTRIES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                feed_id INTEGER NOT NULL REFERENCES $FEEDS (id) ON DELETE CASCADE,
                entry_key TEXT NOT NULL,
                title TEXT NOT NULL,
                link TEXT NOT NULL,
                info_hash TEXT NOT NULL,
                episode TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                published_at INTEGER NOT NULL,
                found_at INTEGER NOT NULL,
                seen_at INTEGER NOT NULL,
                state TEXT NOT NULL,
                attempts INTEGER NOT NULL DEFAULT 0,
                UNIQUE (feed_id, entry_key)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX entries_by_state ON $ENTRIES (state)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val DB_NAME = "torrent_feeds.db"
        const val FEEDS = "feeds"
        const val ENTRIES = "entries"
        private const val DB_VERSION = 1
    }
}
