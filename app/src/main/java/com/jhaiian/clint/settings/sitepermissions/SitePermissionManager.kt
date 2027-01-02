package com.jhaiian.clint.settings.sitepermissions

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.jhaiian.clint.profiles.ActiveProfile
import androidx.preference.PreferenceManager
import com.jhaiian.clint.util.registeredDomain

enum class SiteDecision { ALLOW, DENY, ASK }

object SitePermissionManager {

    fun defaultBehaviorKey(type: String): String = "site_perm_default_$type"

    fun defaultBehavior(context: Context, type: String): String =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(defaultBehaviorKey(type), SitePermissionActivity.PREF_VALUE_ASK)
            ?: SitePermissionActivity.PREF_VALUE_ASK

    fun decide(context: Context, origin: String, type: String): SiteDecision {
        when (getState(context, origin, type)) {
            SitePermissionDatabase.STATE_ALLOW -> return SiteDecision.ALLOW
            SitePermissionDatabase.STATE_DENY -> return SiteDecision.DENY
        }
        return when (defaultBehavior(context, type)) {
            SitePermissionActivity.PREF_VALUE_ALLOW -> SiteDecision.ALLOW
            SitePermissionActivity.PREF_VALUE_DENY -> SiteDecision.DENY
            else -> SiteDecision.ASK
        }
    }

    fun isPopupsAllowed(context: Context, url: String?): Boolean {
        val host = url?.let { Uri.parse(it).host } ?: return false
        return getState(context, host, SitePermissionDatabase.TYPE_POPUPS) == SitePermissionDatabase.STATE_ALLOW
    }

    fun isPopupsBlocked(context: Context, url: String?): Boolean {
        val host = url?.let { Uri.parse(it).host } ?: return false
        return getState(context, host, SitePermissionDatabase.TYPE_POPUPS) == SitePermissionDatabase.STATE_DENY
    }

    @Volatile private var db: SitePermissionDatabase? = null

    private fun db(context: Context): SitePermissionDatabase {
        return db ?: synchronized(this) {
            db ?: SitePermissionDatabase(context.applicationContext).also { db = it }
        }
    }

    private fun pid(context: Context): String = ActiveProfile.id(context)

    private const val IN_PROFILE = "${SitePermissionDatabase.COL_PROFILE_ID} = ?"

    private fun normalizeOrigin(origin: String): String = registeredDomain(origin)

    fun getState(context: Context, origin: String, type: String): String? {
        val key = normalizeOrigin(origin)
        val cursor = db(context).readableDatabase.query(
            SitePermissionDatabase.TABLE,
            arrayOf(SitePermissionDatabase.COL_STATE),
            "${SitePermissionDatabase.COL_ORIGIN} = ? AND ${SitePermissionDatabase.COL_TYPE} = ? AND $IN_PROFILE",
            arrayOf(key, type, pid(context)),
            null, null, null
        )
        return cursor.use { if (it.moveToFirst()) it.getString(0) else null }
    }

    fun setState(context: Context, origin: String, type: String, state: String) {
        val key = normalizeOrigin(origin)
        val values = ContentValues().apply {
            put(SitePermissionDatabase.COL_ORIGIN, key)
            put(SitePermissionDatabase.COL_TYPE, type)
            put(SitePermissionDatabase.COL_STATE, state)
            put(SitePermissionDatabase.COL_UPDATED, System.currentTimeMillis())
            put(SitePermissionDatabase.COL_PROFILE_ID, pid(context))
        }
        db(context).writableDatabase.insertWithOnConflict(
            SitePermissionDatabase.TABLE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getAllByType(context: Context, type: String): List<Triple<String, String, Long>> {
        val cursor = db(context).readableDatabase.query(
            SitePermissionDatabase.TABLE,
            arrayOf(SitePermissionDatabase.COL_ORIGIN, SitePermissionDatabase.COL_STATE, SitePermissionDatabase.COL_ID),
            "${SitePermissionDatabase.COL_TYPE} = ? AND $IN_PROFILE",
            arrayOf(type, pid(context)),
            null, null,
            "${SitePermissionDatabase.COL_ORIGIN} ASC"
        )
        return cursor.use { c ->
            val result = mutableListOf<Triple<String, String, Long>>()
            while (c.moveToNext()) {
                result.add(Triple(c.getString(0), c.getString(1), c.getLong(2)))
            }
            result
        }
    }

    fun countOrigins(context: Context): Int {
        val cursor = db(context).readableDatabase.rawQuery(
            "SELECT COUNT(DISTINCT ${SitePermissionDatabase.COL_ORIGIN}) FROM ${SitePermissionDatabase.TABLE} WHERE $IN_PROFILE",
            arrayOf(pid(context))
        )
        return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    fun countOriginsSince(context: Context, since: Long): Int {
        val cursor = db(context).readableDatabase.rawQuery(
            "SELECT COUNT(DISTINCT ${SitePermissionDatabase.COL_ORIGIN}) FROM ${SitePermissionDatabase.TABLE} WHERE ${SitePermissionDatabase.COL_UPDATED} >= ? AND $IN_PROFILE",
            arrayOf(since.toString(), pid(context))
        )
        return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    fun deleteSince(context: Context, since: Long): Set<String> {
        val writable = db(context).writableDatabase
        val origins = writable.rawQuery(
            "SELECT DISTINCT ${SitePermissionDatabase.COL_ORIGIN} FROM ${SitePermissionDatabase.TABLE} WHERE ${SitePermissionDatabase.COL_UPDATED} >= ? AND $IN_PROFILE",
            arrayOf(since.toString(), pid(context))
        ).use { c ->
            val result = mutableSetOf<String>()
            while (c.moveToNext()) result.add(c.getString(0))
            result
        }
        writable.delete(
            SitePermissionDatabase.TABLE,
            "${SitePermissionDatabase.COL_UPDATED} >= ? AND $IN_PROFILE",
            arrayOf(since.toString(), pid(context))
        )
        return origins
    }

    fun clearAll(context: Context) {
        db(context).writableDatabase.delete(SitePermissionDatabase.TABLE, IN_PROFILE, arrayOf(pid(context)))
    }

    fun clearAllProfiles(context: Context) {
        db(context).writableDatabase.delete(SitePermissionDatabase.TABLE, null, null)
    }

    fun removeProfile(context: Context, profileId: String) {
        db(context).writableDatabase.delete(SitePermissionDatabase.TABLE, IN_PROFILE, arrayOf(profileId))
    }

    fun deleteEntry(context: Context, origin: String, type: String) {
        val key = normalizeOrigin(origin)
        db(context).writableDatabase.delete(
            SitePermissionDatabase.TABLE,
            "${SitePermissionDatabase.COL_ORIGIN} IN (?, ?) AND ${SitePermissionDatabase.COL_TYPE} = ? AND $IN_PROFILE",
            arrayOf(key, origin, type, pid(context))
        )
    }
}
