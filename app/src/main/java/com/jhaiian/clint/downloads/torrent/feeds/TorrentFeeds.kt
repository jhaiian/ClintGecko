package com.jhaiian.clint.downloads.torrent.feeds

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedDatabase.Companion.ENTRIES
import com.jhaiian.clint.downloads.torrent.feeds.TorrentFeedDatabase.Companion.FEEDS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit

internal object TorrentFeeds {

    private const val SHOWN_ENTRIES = 1000
    private const val KEPT_ENTRIES = 1000
    private val LATE_ARRIVAL_MS = TimeUnit.DAYS.toMillis(1)
    private const val FEED_QUERY =
        "SELECT f.*, (SELECT COUNT(*) FROM $ENTRIES e WHERE e.feed_id = f.id AND e.found_at > f.opened_at) AS new_count FROM $FEEDS f"

    @Volatile private var database: TorrentFeedDatabase? = null

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private fun db(context: Context): SQLiteDatabase =
        (database ?: synchronized(this) { database ?: TorrentFeedDatabase(context).also { database = it } }).writableDatabase

    private fun announce() = _changes.update { it + 1 }

    fun ofProfile(context: Context, profileId: String): List<TorrentFeed> =
        feeds(db(context), "$FEED_QUERY WHERE f.profile_id = ? ORDER BY f.name COLLATE NOCASE, f.id", profileId)

    fun all(context: Context): List<TorrentFeed> = feeds(db(context), "$FEED_QUERY ORDER BY f.id")

    fun find(context: Context, id: Long): TorrentFeed? = find(db(context), id)

    private fun find(db: SQLiteDatabase, id: Long): TorrentFeed? = feeds(db, "$FEED_QUERY WHERE f.id = ?", id.toString()).firstOrNull()

    fun exists(context: Context, url: String, profileId: String, exceptId: Long = 0L): Boolean =
        ofProfile(context, profileId).any { it.url == url && it.id != exceptId }

    fun add(context: Context, url: String, page: TorrentFeedPage, profileId: String): Long {
        val db = db(context)
        val now = System.currentTimeMillis()
        val feedId = db.inTransaction {
            val values = ContentValues().apply {
                put("url", url)
                put("name", page.title.ifBlank { url.toHttpUrlOrNull()?.host ?: url })
                put("profile_id", profileId)
                put("opened_at", now)
            }
            val id = insertOrThrow(FEEDS, null, values)
            record(this, id, page, now)
            id
        }
        announce()
        return feedId
    }

    fun edit(context: Context, id: Long, name: String, url: String) {
        val values = ContentValues().apply {
            put("name", name)
            put("url", url)
        }
        updateFeed(context, id, values)
    }

    fun saveRule(context: Context, feed: TorrentFeed, rule: TorrentFeedRule) {
        val db = db(context)
        db.inTransaction {
            val values = ContentValues().apply {
                put("auto_enabled", if (rule.isEnabled) 1 else 0)
                put("auto_include", rule.include)
                put("auto_exclude", rule.exclude)
                put("auto_once", if (rule.oncePerEpisode) 1 else 0)
                if (!feed.rule.isEnabled) put("auto_since", System.currentTimeMillis())
            }
            update(FEEDS, values, "id = ?", arrayOf(feed.id.toString()))
            entries(this, "WHERE e.feed_id = ? AND e.state = ?", feed.id.toString(), TorrentFeedEntryState.WAITING.name)
                .filterNot { rule.isEnabled && rule.matches(it.title) }
                .forEach { setState(this, it.id, TorrentFeedEntryState.LISTED) }
        }
        announce()
    }

    fun markOpened(context: Context, id: Long) =
        updateFeed(context, id, ContentValues().apply { put("opened_at", System.currentTimeMillis()) })

    fun markFailed(context: Context, id: Long, failure: TorrentFeedFailure) =
        updateFeed(context, id, ContentValues().apply { put("failure", failure.name) })

    private fun updateFeed(context: Context, id: Long, values: ContentValues) {
        db(context).update(FEEDS, values, "id = ?", arrayOf(id.toString()))
        announce()
    }

    fun remove(context: Context, id: Long) {
        db(context).delete(FEEDS, "id = ?", arrayOf(id.toString()))
        announce()
    }

    fun removeProfile(context: Context, profileId: String) {
        db(context).delete(FEEDS, "profile_id = ?", arrayOf(profileId))
        announce()
    }

    fun record(context: Context, feedId: Long, page: TorrentFeedPage) {
        val db = db(context)
        db.inTransaction { record(this, feedId, page, System.currentTimeMillis()) }
        announce()
    }

    private fun record(db: SQLiteDatabase, feedId: Long, page: TorrentFeedPage, now: Long) {
        val feed = find(db, feedId) ?: return
        for (item in page.items.asReversed()) {
            val seen = ContentValues().apply {
                put("link", item.link)
                put("seen_at", now)
            }
            val isKnown = db.update(ENTRIES, seen, "feed_id = ? AND entry_key = ?", arrayOf(feedId.toString(), item.key)) > 0
            if (!isKnown) insert(db, feed, item, now)
        }
        db.execSQL(
            "DELETE FROM $ENTRIES WHERE feed_id = ?1 AND seen_at < ?2 AND state IN ('LISTED', 'FAILED') AND id NOT IN " +
                "(SELECT id FROM $ENTRIES WHERE feed_id = ?1 ORDER BY seen_at DESC, id DESC LIMIT $KEPT_ENTRIES)",
            arrayOf<Any>(feedId, now)
        )
        val checked = ContentValues().apply {
            put("checked_at", now)
            put("failure", "")
        }
        db.update(FEEDS, checked, "id = ?", arrayOf(feedId.toString()))
    }

    private fun insert(db: SQLiteDatabase, feed: TorrentFeed, item: TorrentFeedItem, now: Long) {
        val episode = TorrentTitles.episode(item.title)
        val state = if (isWanted(db, feed, item, episode)) TorrentFeedEntryState.WAITING else TorrentFeedEntryState.LISTED
        val values = ContentValues().apply {
            put("feed_id", feed.id)
            put("entry_key", item.key)
            put("title", item.title)
            put("link", item.link)
            put("info_hash", item.infoHash)
            put("episode", episode)
            put("size_bytes", item.sizeBytes)
            put("published_at", item.publishedAt)
            put("found_at", now)
            put("seen_at", now)
            put("state", state.name)
        }
        db.insertOrThrow(ENTRIES, null, values)
    }

    private fun isWanted(db: SQLiteDatabase, feed: TorrentFeed, item: TorrentFeedItem, episode: String): Boolean {
        val isOld = item.publishedAt in 1 until feed.autoSince - LATE_ARRIVAL_MS
        if (!feed.rule.isEnabled || isOld || !feed.rule.matches(item.title)) return false
        return !feed.rule.oncePerEpisode || episode.isEmpty() || !hasEpisode(db, feed.profileId, episode)
    }

    private fun hasEpisode(db: SQLiteDatabase, profileId: String, episode: String): Boolean = db.rawQuery(
        "SELECT 1 FROM $ENTRIES e JOIN $FEEDS f ON f.id = e.feed_id " +
            "WHERE f.profile_id = ? AND e.episode = ? AND e.state IN ('WAITING', 'ADDED') LIMIT 1",
        arrayOf(profileId, episode)
    ).use { it.moveToFirst() }

    fun entries(context: Context, feedId: Long): List<TorrentFeedEntry> = entries(
        db(context), "WHERE e.feed_id = ? ORDER BY e.published_at DESC, e.id DESC LIMIT $SHOWN_ENTRIES", feedId.toString()
    )

    fun waiting(context: Context, feedId: Long, limit: Int): List<TorrentFeedEntry> = entries(
        db(context), "WHERE e.feed_id = ? AND e.state = ? ORDER BY e.attempts, e.id LIMIT $limit",
        feedId.toString(), TorrentFeedEntryState.WAITING.name
    )

    fun wasAdded(context: Context, infoHash: String, profileId: String): Boolean = db(context).rawQuery(
        "SELECT 1 FROM $ENTRIES e JOIN $FEEDS f ON f.id = e.feed_id WHERE f.profile_id = ? AND e.info_hash = ? AND e.state = 'ADDED' LIMIT 1",
        arrayOf(profileId, infoHash)
    ).use { it.moveToFirst() }

    fun markAdded(context: Context, entryId: Long, infoHash: String? = null) {
        setState(db(context), entryId, TorrentFeedEntryState.ADDED, infoHash)
        announce()
    }

    fun markEntryFailed(context: Context, entryId: Long) {
        setState(db(context), entryId, TorrentFeedEntryState.FAILED)
        announce()
    }

    fun countAttempt(context: Context, entryId: Long) =
        db(context).execSQL("UPDATE $ENTRIES SET attempts = attempts + 1 WHERE id = ?", arrayOf<Any>(entryId))

    private fun setState(db: SQLiteDatabase, entryId: Long, state: TorrentFeedEntryState, infoHash: String? = null) {
        val values = ContentValues().apply {
            put("state", state.name)
            if (infoHash != null) put("info_hash", infoHash)
        }
        db.update(ENTRIES, values, "id = ?", arrayOf(entryId.toString()))
    }

    private fun feeds(db: SQLiteDatabase, query: String, vararg arguments: String): List<TorrentFeed> = db.rawQuery(query, arguments).rows {
        TorrentFeed(
            id = long("id"),
            url = text("url"),
            name = text("name"),
            profileId = text("profile_id"),
            rule = TorrentFeedRule(
                isEnabled = long("auto_enabled") == 1L,
                include = text("auto_include"),
                exclude = text("auto_exclude"),
                oncePerEpisode = long("auto_once") == 1L
            ),
            autoSince = long("auto_since"),
            checkedAt = long("checked_at"),
            failure = text("failure").let { name -> TorrentFeedFailure.entries.firstOrNull { it.name == name } },
            newCount = long("new_count").toInt()
        )
    }

    private fun entries(db: SQLiteDatabase, selection: String, vararg arguments: String): List<TorrentFeedEntry> =
        db.rawQuery("SELECT e.* FROM $ENTRIES e $selection", arguments).rows {
            TorrentFeedEntry(
                id = long("id"),
                title = text("title"),
                link = text("link"),
                sizeBytes = long("size_bytes"),
                publishedAt = long("published_at"),
                state = TorrentFeedEntryState.valueOf(text("state")),
                attempts = long("attempts").toInt()
            )
        }

    private fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column))

    private fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))

    private fun <T> Cursor.rows(read: Cursor.() -> T): List<T> = use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.read()) }
    }

    private fun <T> SQLiteDatabase.inTransaction(work: SQLiteDatabase.() -> T): T {
        beginTransaction()
        try {
            return work().also { setTransactionSuccessful() }
        } finally {
            endTransaction()
        }
    }
}
