package com.jhaiian.clint.widget

import android.content.Context

internal enum class BookmarksWidgetLayout { LIST, GRID }

internal sealed interface BookmarksWidgetSource {
    data object AllBookmarks : BookmarksWidgetSource
    data object HomeFavorites : BookmarksWidgetSource
    data class Folder(val id: Long) : BookmarksWidgetSource
}

internal class BookmarksWidgetSettings(val source: BookmarksWidgetSource, val layout: BookmarksWidgetLayout)

internal object BookmarksWidgetConfig {

    private const val FILE = "bookmarks_widget"
    private const val ALL_BOOKMARKS = -1L
    private const val HOME_FAVORITES = -2L

    fun read(context: Context, appWidgetId: Int): BookmarksWidgetSettings {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val source = when (val stored = prefs.getLong(sourceKey(appWidgetId), ALL_BOOKMARKS)) {
            HOME_FAVORITES -> BookmarksWidgetSource.HomeFavorites
            in 0L..Long.MAX_VALUE -> BookmarksWidgetSource.Folder(stored)
            else -> BookmarksWidgetSource.AllBookmarks
        }
        val layout = BookmarksWidgetLayout.entries.firstOrNull { it.name == prefs.getString(layoutKey(appWidgetId), null) }
        return BookmarksWidgetSettings(source, layout ?: BookmarksWidgetLayout.LIST)
    }

    fun write(context: Context, appWidgetId: Int, settings: BookmarksWidgetSettings) {
        val stored = when (val source = settings.source) {
            BookmarksWidgetSource.AllBookmarks -> ALL_BOOKMARKS
            BookmarksWidgetSource.HomeFavorites -> HOME_FAVORITES
            is BookmarksWidgetSource.Folder -> source.id
        }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putLong(sourceKey(appWidgetId), stored)
            .putString(layoutKey(appWidgetId), settings.layout.name)
            .apply()
    }

    fun remove(context: Context, appWidgetIds: IntArray) {
        val editor = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { editor.remove(sourceKey(it)).remove(layoutKey(it)) }
        editor.apply()
    }

    private fun sourceKey(appWidgetId: Int) = "folder_$appWidgetId"

    private fun layoutKey(appWidgetId: Int) = "layout_$appWidgetId"
}
