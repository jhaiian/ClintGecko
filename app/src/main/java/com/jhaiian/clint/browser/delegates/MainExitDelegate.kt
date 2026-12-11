package com.jhaiian.clint.browser.delegates

import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.privacy.PrivacyPrefs
import com.jhaiian.clint.profiles.ProfileWiper
import com.jhaiian.clint.tabs.TabSessionManager
import com.jhaiian.clint.util.ClintExit

internal fun MainActivity.exitClint() {
    recordBrowsingMode()
    if (PrivacyPrefs.closesTabsOnExit(prefs)) {
        discardSavedTabs()
    } else {
        saveTabs()
        TabSessionManager.awaitPendingWrites()
    }
    ProfileWiper.purgeTemporary(this, synchronous = true)
    ClintExit.run(this)
}
