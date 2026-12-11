package com.jhaiian.clint.shortcuts

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.WebAppActivity
import com.jhaiian.clint.util.ignoreErrors

class ShortcutLaunchActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shortcutId = intent?.getStringExtra(MainActivity.EXTRA_SHORTCUT_ID)
        if (shortcutId != null) {
            ShortcutSurfaces.recordLaunch(this, shortcutId)
            val forward = if (ShortcutStore.get(this, shortcutId)?.opensAsApp == true) {
                WebAppActivity.launchIntent(this, shortcutId)
            } else {
                Intent(Intent.ACTION_VIEW, intent.data).apply {
                    setClass(this@ShortcutLaunchActivity, MainActivity::class.java)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(MainActivity.EXTRA_SHORTCUT_ID, shortcutId)
                }
            }
            intent.getStringExtra(MainActivity.EXTRA_SHORTCUT_TARGET_URL)?.let {
                forward.putExtra(MainActivity.EXTRA_SHORTCUT_TARGET_URL, it)
            }
            ignoreErrors { startActivity(forward) }
        }
        finish()
    }
}
