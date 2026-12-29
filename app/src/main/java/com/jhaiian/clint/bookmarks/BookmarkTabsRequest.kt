package com.jhaiian.clint.bookmarks

import android.content.Context
import android.content.Intent
import com.jhaiian.clint.browser.MainActivity

internal object BookmarkTabsRequest {

    private const val ACTION = "com.jhaiian.clint.action.OPEN_BOOKMARKS"

    class Tabs(val bookmarks: List<Bookmark>, val incognito: Boolean)

    private var pending: Tabs? = null

    fun open(context: Context, bookmarks: List<Bookmark>, incognito: Boolean) {
        pending = Tabs(bookmarks, incognito)
        context.startActivity(Intent(context, MainActivity::class.java).setAction(ACTION))
    }

    fun take(intent: Intent?): Tabs? {
        if (intent?.action != ACTION) return null
        return pending.also { pending = null }
    }
}
