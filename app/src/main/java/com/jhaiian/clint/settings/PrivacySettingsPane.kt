package com.jhaiian.clint.settings

import android.content.Intent
import com.jhaiian.clint.browser.webview.ClintGecko
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.history.HistoryActivity
import com.jhaiian.clint.settings.privacy.PrivacySettingsScreen
import com.jhaiian.clint.settings.privacy.PrivacySettingsUiState
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import android.widget.Toast
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jhaiian.clint.backup.BackupAuthGate
import com.jhaiian.clint.browser.webview.ClintAutofill
import com.jhaiian.clint.browser.webview.SecureDns
import com.jhaiian.clint.parental.ParentalControls
import com.jhaiian.clint.parental.ParentalGateHost
import com.jhaiian.clint.parental.ParentalGateRequest
import com.jhaiian.clint.privacy.DeleteBrowsingDataActivity
import com.jhaiian.clint.privacy.PrivacyGuard
import com.jhaiian.clint.privacy.PrivacyPrefs

private const val PREF_DO_NOT_TRACK = "do_not_track"
private const val DEFAULT_DO_NOT_TRACK = true

private const val PREF_CUSTOM_USER_AGENT = "custom_user_agent"
private const val PREF_HTTPS_ONLY = "https_only"
private const val DEFAULT_CUSTOM_USER_AGENT = true
private const val DEFAULT_HTTPS_ONLY = true

@Composable
fun PrivacySettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val uiState = remember {
        PrivacySettingsUiState(
            initialEtpLevel = PrivacyPrefs.etpLevel(prefs),
            initialCookiePolicy = PrivacyPrefs.cookiePolicy(prefs),
            initialCustomUserAgent = prefs.getBoolean(PREF_CUSTOM_USER_AGENT, DEFAULT_CUSTOM_USER_AGENT),
            initialHttpsOnly = prefs.getBoolean(PREF_HTTPS_ONLY, DEFAULT_HTTPS_ONLY),
            initialDoNotTrack = prefs.getBoolean(PREF_DO_NOT_TRACK, DEFAULT_DO_NOT_TRACK),
            initialStrictCertificates = prefs.getBoolean(PrivacyPrefs.STRICT_CERTIFICATES, PrivacyPrefs.DEFAULT_STRICT_CERTIFICATES),
            initialWebsiteIsolation = prefs.getBoolean(ClintGecko.PREF_WEBSITE_ISOLATION, ClintGecko.DEFAULT_WEBSITE_ISOLATION),
            initialStripTrackingParams = prefs.getBoolean(PrivacyPrefs.STRIP_TRACKING_PARAMS, PrivacyPrefs.DEFAULT_STRIP_TRACKING_PARAMS),
            initialGlobalPrivacyControl = prefs.getBoolean(PrivacyPrefs.GLOBAL_PRIVACY_CONTROL, PrivacyPrefs.DEFAULT_GLOBAL_PRIVACY_CONTROL),
            initialFingerprintingProtection = prefs.getBoolean(PrivacyPrefs.FINGERPRINTING_PROTECTION, PrivacyPrefs.DEFAULT_FINGERPRINTING_PROTECTION),
            initialWebRtcProtection = prefs.getBoolean(PrivacyPrefs.WEBRTC_PROTECTION, PrivacyPrefs.DEFAULT_WEBRTC_PROTECTION),
            initialClearOnExit = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT),
            initialClearHistory = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_HISTORY, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_HISTORY),
            initialClearCookies = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_COOKIES, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_COOKIES),
            initialClearCache = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_CACHE, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_CACHE),
            initialClearTabs = prefs.getBoolean(PrivacyPrefs.CLEAR_ON_EXIT_TABS, PrivacyPrefs.DEFAULT_CLEAR_ON_EXIT_TABS),
            initialAppLock = prefs.getBoolean(PrivacyPrefs.APP_LOCK, PrivacyPrefs.DEFAULT_APP_LOCK),
            initialAppLockTimeout = prefs.getInt(PrivacyPrefs.APP_LOCK_TIMEOUT, PrivacyPrefs.DEFAULT_APP_LOCK_TIMEOUT),
            initialScreenshotBlocking = prefs.getBoolean(PrivacyPrefs.SCREENSHOT_BLOCKING, PrivacyPrefs.DEFAULT_SCREENSHOT_BLOCKING),
            initialIncognitoKeyboard = prefs.getBoolean(PrivacyPrefs.INCOGNITO_KEYBOARD, PrivacyPrefs.DEFAULT_INCOGNITO_KEYBOARD),
            initialClipboardClearSeconds = prefs.getInt(PrivacyPrefs.CLIPBOARD_CLEAR_SECONDS, PrivacyPrefs.DEFAULT_CLIPBOARD_CLEAR_SECONDS),
            initialAutofillEnabled = prefs.getBoolean(ClintAutofill.PREF_AUTOFILL_ENABLED, ClintAutofill.DEFAULT_AUTOFILL_ENABLED),
            initialAutofillServiceActive = ClintAutofill.hasService(activity),
            autofillSupported = ClintAutofill.isSupported(activity),
            initialSecureDnsMode = prefs.getString(SecureDns.PREF_MODE, SecureDns.MODE_OFF) ?: SecureDns.MODE_OFF,
            initialSecureDnsProvider = prefs.getString(SecureDns.PREF_PROVIDER, SecureDns.PROVIDER_CLOUDFLARE) ?: SecureDns.PROVIDER_CLOUDFLARE,
            initialSecureDnsCustomUrl = prefs.getString(SecureDns.PREF_CUSTOM_URL, "") ?: ""
        )
    }
    var confirmDialog by remember { mutableStateOf<ConfirmDialogConfig?>(null) }
    var parentalGate by remember { mutableStateOf<ParentalGateRequest?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        uiState.autofillServiceActive = ClintAutofill.hasService(activity)
    }

    fun gateHistoryExit(action: () -> Unit) {
        ParentalControls.gate(
            context = activity,
            area = ParentalControls.AREA_HISTORY,
            title = activity.getString(R.string.parental_history_title),
            message = activity.getString(R.string.parental_history_exit_message),
            positiveLabel = activity.getString(R.string.restore_action_continue),
            show = { parentalGate = it },
            action = action
        )
    }

    fun toggle(prefKey: String, current: Boolean, apply: (Boolean) -> Unit) {
        val newValue = !current
        prefs.edit().putBoolean(prefKey, newValue).apply()
        apply(newValue)
    }

    fun onWebsiteIsolationClick() {
        val previous = uiState.websiteIsolation
        val newValue = !previous
        prefs.edit().putBoolean(ClintGecko.PREF_WEBSITE_ISOLATION, newValue).commit()
        uiState.websiteIsolation = newValue
        confirmDialog = ConfirmDialogConfig(
            title = activity.getString(R.string.restart_required_title),
            message = activity.getString(R.string.restart_required_message),
            cancelable = false,
            positiveLabel = activity.getString(R.string.action_later),
            negativeLabel = activity.getString(R.string.action_cancel),
            onNegative = {
                prefs.edit().putBoolean(ClintGecko.PREF_WEBSITE_ISOLATION, previous).commit()
                uiState.websiteIsolation = previous
            },
            neutralLabel = activity.getString(R.string.restart_required_confirm),
            onNeutral = { activity.restartAppAfterRestore() }
        )
    }

    fun applySecureDnsMode(mode: String) {
        prefs.edit().putString(SecureDns.PREF_MODE, mode).apply()
        uiState.secureDnsMode = mode
        SecureDns.apply(activity)
    }

    fun onSecureDnsModeConfirmed(mode: String) {
        uiState.secureDnsModeDialogOpen = false
        if (mode == SecureDns.MODE_MAX && uiState.secureDnsMode != mode) {
            confirmDialog = ConfirmDialogConfig(
                title = activity.getString(R.string.secure_dns_max_warning_title),
                message = activity.getString(R.string.secure_dns_max_warning_message),
                positiveLabel = activity.getString(R.string.action_enable_anyway),
                onPositive = { applySecureDnsMode(mode) },
                negativeLabel = activity.getString(R.string.action_cancel)
            )
        } else {
            applySecureDnsMode(mode)
        }
    }

    fun onSecureDnsProviderConfirmed(provider: String, customUrl: String) {
        prefs.edit()
            .putString(SecureDns.PREF_PROVIDER, provider)
            .putString(SecureDns.PREF_CUSTOM_URL, customUrl)
            .apply()
        uiState.secureDnsProvider = provider
        uiState.secureDnsCustomUrl = customUrl
        uiState.secureDnsProviderDialogOpen = false
        SecureDns.apply(activity)
    }

    PrivacySettingsScreen(
        state = uiState,
        onEtpLevelConfirmed = { level ->
            prefs.edit().putString(PrivacyPrefs.ETP_LEVEL, level).apply()
            uiState.etpLevel = level
            uiState.etpDialogOpen = false
        },
        onCookiePolicyConfirmed = { policy ->
            PrivacyPrefs.setCookiePolicy(prefs, policy)
            uiState.cookiePolicy = policy
            uiState.cookiePolicyDialogOpen = false
        },
        onCustomUserAgentClick = { toggle(PREF_CUSTOM_USER_AGENT, uiState.customUserAgent) { uiState.customUserAgent = it } },
        onHttpsOnlyClick = { toggle(PREF_HTTPS_ONLY, uiState.httpsOnly) { uiState.httpsOnly = it } },
        onDoNotTrackClick = { toggle(PREF_DO_NOT_TRACK, uiState.doNotTrack) { uiState.doNotTrack = it } },
        onStrictCertificatesClick = { toggle(PrivacyPrefs.STRICT_CERTIFICATES, uiState.strictCertificates) { uiState.strictCertificates = it } },
        onWebsiteIsolationClick = ::onWebsiteIsolationClick,
        onStripTrackingParamsClick = { toggle(PrivacyPrefs.STRIP_TRACKING_PARAMS, uiState.stripTrackingParams) { uiState.stripTrackingParams = it } },
        onGlobalPrivacyControlClick = {
            toggle(PrivacyPrefs.GLOBAL_PRIVACY_CONTROL, uiState.globalPrivacyControl) { uiState.globalPrivacyControl = it }
            PrivacyPrefs.applyGeckoPrefs(activity)
        },
        onFingerprintingProtectionClick = {
            toggle(PrivacyPrefs.FINGERPRINTING_PROTECTION, uiState.fingerprintingProtection) { uiState.fingerprintingProtection = it }
            PrivacyPrefs.applyGeckoPrefs(activity)
        },
        onWebRtcProtectionClick = {
            toggle(PrivacyPrefs.WEBRTC_PROTECTION, uiState.webRtcProtection) { uiState.webRtcProtection = it }
            PrivacyPrefs.applyGeckoPrefs(activity)
        },
        onClearOnExitClick = {
            val applyToggle = { toggle(PrivacyPrefs.CLEAR_ON_EXIT, uiState.clearOnExit) { uiState.clearOnExit = it } }
            if (!uiState.clearOnExit && uiState.clearHistory) gateHistoryExit(applyToggle) else applyToggle()
        },
        onClearOnExitConfirmed = { history, cookies, cache, tabs ->
            val applyChoices = {
                prefs.edit()
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_HISTORY, history)
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_COOKIES, cookies)
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_CACHE, cache)
                    .putBoolean(PrivacyPrefs.CLEAR_ON_EXIT_TABS, tabs)
                    .apply()
                uiState.clearHistory = history
                uiState.clearCookies = cookies
                uiState.clearCache = cache
                uiState.clearTabs = tabs
                uiState.clearOnExitDialogOpen = false
            }
            if (history && !uiState.clearHistory && uiState.clearOnExit) gateHistoryExit(applyChoices) else applyChoices()
        },
        onAppLockClick = {
            if (!uiState.appLock && !BackupAuthGate.isAuthenticationAvailable(activity)) {
                Toast.makeText(activity, R.string.app_lock_unavailable, Toast.LENGTH_LONG).show()
            } else {
                toggle(PrivacyPrefs.APP_LOCK, uiState.appLock) { uiState.appLock = it }
            }
        },
        onAppLockTimeoutConfirmed = { seconds ->
            prefs.edit().putInt(PrivacyPrefs.APP_LOCK_TIMEOUT, seconds).apply()
            uiState.appLockTimeout = seconds
            uiState.appLockTimeoutDialogOpen = false
        },
        onScreenshotBlockingClick = {
            toggle(PrivacyPrefs.SCREENSHOT_BLOCKING, uiState.screenshotBlocking) { uiState.screenshotBlocking = it }
            PrivacyGuard.refreshScreenGuard(activity)
        },
        onIncognitoKeyboardClick = { toggle(PrivacyPrefs.INCOGNITO_KEYBOARD, uiState.incognitoKeyboard) { uiState.incognitoKeyboard = it } },
        onClipboardClearConfirmed = { seconds ->
            prefs.edit().putInt(PrivacyPrefs.CLIPBOARD_CLEAR_SECONDS, seconds).apply()
            uiState.clipboardClearSeconds = seconds
            uiState.clipboardDialogOpen = false
        },
        onSecureDnsModeConfirmed = ::onSecureDnsModeConfirmed,
        onSecureDnsProviderConfirmed = ::onSecureDnsProviderConfirmed,
        onAutofillClick = { toggle(ClintAutofill.PREF_AUTOFILL_ENABLED, uiState.autofillEnabled) { uiState.autofillEnabled = it } },
        onAutofillServiceClick = {
            if (!ClintAutofill.openServicePicker(activity)) {
                Toast.makeText(activity, R.string.autofill_service_open_failed, Toast.LENGTH_LONG).show()
            }
        },
        onHistoryClick = { activity.startActivity(Intent(activity, HistoryActivity::class.java)) },
        onDeleteBrowsingDataClick = { activity.startActivity(Intent(activity, DeleteBrowsingDataActivity::class.java)) }
    )
    ConfirmDialogHost(confirmDialog) { confirmDialog = null }
    ParentalGateHost(parentalGate) { parentalGate = null }
}
