package com.jhaiian.clint.settings.privacy

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentPasteOff
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.webview.ClintAutofill
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroupSpec

object PrivacySettings {
    val CUSTOM_USER_AGENT = SettingSpec(R.string.custom_user_agent, Icons.Filled.Language, R.string.custom_user_agent_summary)
    val HTTPS_ONLY = SettingSpec(R.string.https_only, Icons.Filled.Lock, R.string.https_only_summary)
    val STRICT_CERTIFICATES = SettingSpec(R.string.strict_certificates_title, Icons.Filled.VerifiedUser, R.string.strict_certificates_summary)
    val WEBSITE_ISOLATION = SettingSpec(R.string.website_isolation_title, Icons.Filled.Security, R.string.website_isolation_summary)
    val DO_NOT_TRACK = SettingSpec(R.string.do_not_track_title, Icons.Filled.VisibilityOff, R.string.do_not_track_summary)
    val SECURE_DNS = SettingSpec(R.string.secure_dns_title, Icons.Filled.Dns)
    val SECURE_DNS_PROVIDER = SettingSpec(R.string.secure_dns_provider_title, Icons.Filled.Dns)
    val ETP = SettingSpec(R.string.etp_title, Icons.Filled.Shield, keywords = listOf(R.string.etp_level_standard, R.string.etp_level_strict, R.string.etp_level_off))
    val COOKIE_POLICY = SettingSpec(R.string.cookie_policy_title, Icons.Filled.Cookie, keywords = listOf(R.string.cookie_policy_allow_all, R.string.cookie_policy_isolate, R.string.block_third_party_cookies))
    val STRIP_TRACKING_PARAMS = SettingSpec(R.string.strip_tracking_params_title, Icons.Filled.LinkOff, R.string.strip_tracking_params_summary)
    val FINGERPRINTING_PROTECTION = SettingSpec(R.string.fingerprinting_protection_title, Icons.Filled.Fingerprint, R.string.fingerprinting_protection_summary)
    val GLOBAL_PRIVACY_CONTROL = SettingSpec(R.string.global_privacy_control_title, Icons.Filled.GppGood, R.string.global_privacy_control_summary)
    val WEBRTC_PROTECTION = SettingSpec(R.string.webrtc_protection_title, Icons.Filled.Videocam, R.string.webrtc_protection_summary)
    val APP_LOCK = SettingSpec(R.string.app_lock_title, Icons.Filled.PhonelinkLock, R.string.app_lock_summary)
    val APP_LOCK_TIMEOUT = SettingSpec(R.string.app_lock_timeout_title, Icons.Filled.Timer)
    val SCREENSHOT_BLOCKING = SettingSpec(R.string.screenshot_blocking_title, Icons.Filled.HideImage, R.string.screenshot_blocking_summary)
    val INCOGNITO_KEYBOARD = SettingSpec(R.string.incognito_keyboard_title, Icons.Filled.Keyboard, R.string.incognito_keyboard_summary)
    val CLIPBOARD_CLEAR = SettingSpec(R.string.clipboard_clear_title, Icons.Filled.ContentPasteOff)
    val CLEAR_ON_EXIT = SettingSpec(R.string.clear_on_exit_title, Icons.Filled.DeleteSweep, R.string.clear_on_exit_summary)
    val CLEAR_ON_EXIT_ITEMS = SettingSpec(R.string.clear_on_exit_items_title, Icons.Filled.Checklist)
    val AUTOFILL = SettingSpec(R.string.autofill_title, Icons.Filled.Password, R.string.autofill_summary, isAvailable = ClintAutofill::isSupported)
    val AUTOFILL_SERVICE = SettingSpec(R.string.autofill_service_title, Icons.Filled.ManageAccounts, isAvailable = ClintAutofill::isSupported)
    val HISTORY = SettingSpec(R.string.history_title, Icons.Filled.History, R.string.history_summary)
    val DELETE_DATA = SettingSpec(R.string.delete_data_title, Icons.Filled.DeleteSweep, R.string.delete_data_settings_summary)

    val PRIVACY = SettingsGroupSpec(R.string.privacy_section_privacy, CUSTOM_USER_AGENT, HTTPS_ONLY, STRICT_CERTIFICATES, WEBSITE_ISOLATION, DO_NOT_TRACK, SECURE_DNS, SECURE_DNS_PROVIDER)
    val TRACKING = SettingsGroupSpec(R.string.privacy_section_tracking, ETP, COOKIE_POLICY, STRIP_TRACKING_PARAMS, FINGERPRINTING_PROTECTION, GLOBAL_PRIVACY_CONTROL, WEBRTC_PROTECTION)
    val DEVICE = SettingsGroupSpec(R.string.privacy_section_device, APP_LOCK, APP_LOCK_TIMEOUT, SCREENSHOT_BLOCKING, INCOGNITO_KEYBOARD, CLIPBOARD_CLEAR, CLEAR_ON_EXIT, CLEAR_ON_EXIT_ITEMS)
    val AUTOFILL_SECTION = SettingsGroupSpec(R.string.privacy_section_autofill, AUTOFILL, AUTOFILL_SERVICE)
    val HISTORY_SECTION = SettingsGroupSpec(R.string.privacy_section_history, HISTORY, DELETE_DATA)

    val groups = listOf(PRIVACY, TRACKING, DEVICE, AUTOFILL_SECTION, HISTORY_SECTION)
}
