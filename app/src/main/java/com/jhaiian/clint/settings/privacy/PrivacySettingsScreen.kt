package com.jhaiian.clint.settings.privacy
import com.jhaiian.clint.settings.common.SettingsGroup

import com.jhaiian.clint.ui.ClintSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.webview.SecureDns
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
fun PrivacySettingsScreen(
    state: PrivacySettingsUiState,
    onEtpLevelConfirmed: (String) -> Unit,
    onCookiePolicyConfirmed: (String) -> Unit,
    onCustomUserAgentClick: () -> Unit,
    onHttpsOnlyClick: () -> Unit,
    onDoNotTrackClick: () -> Unit,
    onStrictCertificatesClick: () -> Unit,
    onWebsiteIsolationClick: () -> Unit,
    onStripTrackingParamsClick: () -> Unit,
    onGlobalPrivacyControlClick: () -> Unit,
    onFingerprintingProtectionClick: () -> Unit,
    onWebRtcProtectionClick: () -> Unit,
    onClearOnExitClick: () -> Unit,
    onClearOnExitConfirmed: (history: Boolean, cookies: Boolean, cache: Boolean, tabs: Boolean) -> Unit,
    onAppLockClick: () -> Unit,
    onAppLockTimeoutConfirmed: (Int) -> Unit,
    onScreenshotBlockingClick: () -> Unit,
    onIncognitoKeyboardClick: () -> Unit,
    onClipboardClearConfirmed: (Int) -> Unit,
    onSecureDnsModeConfirmed: (String) -> Unit,
    onSecureDnsProviderConfirmed: (provider: String, customUrl: String) -> Unit,
    onAutofillClick: () -> Unit,
    onAutofillServiceClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onDeleteBrowsingDataClick: () -> Unit
) {
    val colors = LocalClintColors.current
    val historyLabel = stringResource(R.string.clear_on_exit_history)
    val cookiesLabel = stringResource(R.string.clear_on_exit_cookies)
    val cacheLabel = stringResource(R.string.clear_on_exit_cache)
    val tabsLabel = stringResource(R.string.clear_on_exit_tabs)
    val nothingLabel = stringResource(R.string.clear_on_exit_none)

    SettingsScreenScaffold {

        SettingsGroup(PrivacySettings.PRIVACY) {
            SettingsRow(
                PrivacySettings.CUSTOM_USER_AGENT,
                onClick = onCustomUserAgentClick,
                trailing = { ClintSwitch(checked = state.customUserAgent) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.HTTPS_ONLY,
                onClick = onHttpsOnlyClick,
                trailing = { ClintSwitch(checked = state.httpsOnly) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.STRICT_CERTIFICATES,
                onClick = onStrictCertificatesClick,
                trailing = { ClintSwitch(checked = state.strictCertificates) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.WEBSITE_ISOLATION,
                onClick = onWebsiteIsolationClick,
                trailing = { ClintSwitch(checked = state.websiteIsolation) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.DO_NOT_TRACK,
                onClick = onDoNotTrackClick,
                trailing = { ClintSwitch(checked = state.doNotTrack) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.SECURE_DNS,
                onClick = { state.secureDnsModeDialogOpen = true },
                summary = stringResource(
                    when (state.secureDnsMode) {
                        SecureDns.MODE_INCREASED -> R.string.secure_dns_mode_increased
                        SecureDns.MODE_MAX -> R.string.secure_dns_mode_max
                        else -> R.string.secure_dns_mode_off
                    }
                )
            )
            if (state.secureDnsMode != SecureDns.MODE_OFF) {
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.SECURE_DNS_PROVIDER,
                    onClick = { state.secureDnsProviderDialogOpen = true },
                    summary = when (state.secureDnsProvider) {
                        SecureDns.PROVIDER_GOOGLE -> stringResource(R.string.secure_dns_provider_google)
                        SecureDns.PROVIDER_QUAD9 -> stringResource(R.string.secure_dns_provider_quad9)
                        SecureDns.PROVIDER_CUSTOM -> state.secureDnsCustomUrl.ifBlank { stringResource(R.string.secure_dns_provider_custom) }
                        else -> stringResource(R.string.secure_dns_provider_cloudflare)
                    }
                )
            }
        }

        SettingsGroup(PrivacySettings.TRACKING) {
            SettingsRow(
                PrivacySettings.ETP,
                onClick = { state.etpDialogOpen = true },
                summary = stringResource(etpLevelLabel(state.etpLevel))
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.COOKIE_POLICY,
                onClick = { state.cookiePolicyDialogOpen = true },
                summary = stringResource(cookiePolicyLabel(state.cookiePolicy))
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.STRIP_TRACKING_PARAMS,
                onClick = onStripTrackingParamsClick,
                trailing = { ClintSwitch(checked = state.stripTrackingParams) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.FINGERPRINTING_PROTECTION,
                onClick = onFingerprintingProtectionClick,
                trailing = { ClintSwitch(checked = state.fingerprintingProtection) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.GLOBAL_PRIVACY_CONTROL,
                onClick = onGlobalPrivacyControlClick,
                trailing = { ClintSwitch(checked = state.globalPrivacyControl) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.WEBRTC_PROTECTION,
                onClick = onWebRtcProtectionClick,
                trailing = { ClintSwitch(checked = state.webRtcProtection) }
            )
        }

        SettingsGroup(PrivacySettings.DEVICE) {
            SettingsRow(
                PrivacySettings.APP_LOCK,
                onClick = onAppLockClick,
                trailing = { ClintSwitch(checked = state.appLock) }
            )
            if (state.appLock) {
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.APP_LOCK_TIMEOUT,
                    onClick = { state.appLockTimeoutDialogOpen = true },
                    summary = stringResource(appLockTimeoutLabel(state.appLockTimeout))
                )
            }
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.SCREENSHOT_BLOCKING,
                onClick = onScreenshotBlockingClick,
                trailing = { ClintSwitch(checked = state.screenshotBlocking) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.INCOGNITO_KEYBOARD,
                onClick = onIncognitoKeyboardClick,
                trailing = { ClintSwitch(checked = state.incognitoKeyboard) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.CLIPBOARD_CLEAR,
                onClick = { state.clipboardDialogOpen = true },
                summary = stringResource(clipboardClearLabel(state.clipboardClearSeconds))
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.CLEAR_ON_EXIT,
                onClick = onClearOnExitClick,
                trailing = { ClintSwitch(checked = state.clearOnExit) }
            )
            if (state.clearOnExit) {
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.CLEAR_ON_EXIT_ITEMS,
                    onClick = { state.clearOnExitDialogOpen = true },
                    summary = listOfNotNull(
                        historyLabel.takeIf { state.clearHistory },
                        cookiesLabel.takeIf { state.clearCookies },
                        cacheLabel.takeIf { state.clearCache },
                        tabsLabel.takeIf { state.clearTabs }
                    ).joinToString(", ").ifEmpty { nothingLabel }
                )
            }
        }

        if (state.autofillSupported) {
            SettingsGroup(PrivacySettings.AUTOFILL_SECTION) {
                SettingsRow(
                    PrivacySettings.AUTOFILL,
                    onClick = onAutofillClick,
                    trailing = { ClintSwitch(checked = state.autofillEnabled) }
                )
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.AUTOFILL_SERVICE,
                    onClick = onAutofillServiceClick,
                    summary = stringResource(
                        if (state.autofillServiceActive) R.string.autofill_service_summary_active else R.string.autofill_service_summary_none
                    )
                )
            }
        }

        if (state.etpDialogOpen) {
            EtpLevelDialog(
                current = state.etpLevel,
                onConfirm = onEtpLevelConfirmed,
                onDismiss = { state.etpDialogOpen = false }
            )
        }
        if (state.cookiePolicyDialogOpen) {
            CookiePolicyDialog(
                current = state.cookiePolicy,
                onConfirm = onCookiePolicyConfirmed,
                onDismiss = { state.cookiePolicyDialogOpen = false }
            )
        }
        if (state.appLockTimeoutDialogOpen) {
            PrivacyChoiceDialog(
                title = stringResource(R.string.app_lock_timeout_title),
                values = AppLockTimeoutValues,
                labelFor = ::appLockTimeoutLabel,
                current = state.appLockTimeout,
                onConfirm = onAppLockTimeoutConfirmed,
                onDismiss = { state.appLockTimeoutDialogOpen = false }
            )
        }
        if (state.clipboardDialogOpen) {
            PrivacyChoiceDialog(
                title = stringResource(R.string.clipboard_clear_title),
                values = ClipboardClearValues,
                labelFor = ::clipboardClearLabel,
                current = state.clipboardClearSeconds,
                onConfirm = onClipboardClearConfirmed,
                onDismiss = { state.clipboardDialogOpen = false }
            )
        }
        if (state.clearOnExitDialogOpen) {
            ClearOnExitDialog(
                history = state.clearHistory,
                cookies = state.clearCookies,
                cache = state.clearCache,
                tabs = state.clearTabs,
                onConfirm = onClearOnExitConfirmed,
                onDismiss = { state.clearOnExitDialogOpen = false }
            )
        }
        if (state.secureDnsModeDialogOpen) {
            SecureDnsModeDialog(
                current = state.secureDnsMode,
                onConfirm = onSecureDnsModeConfirmed,
                onDismiss = { state.secureDnsModeDialogOpen = false }
            )
        }
        if (state.secureDnsProviderDialogOpen) {
            SecureDnsProviderDialog(
                current = state.secureDnsProvider,
                customUrl = state.secureDnsCustomUrl,
                onConfirm = onSecureDnsProviderConfirmed,
                onDismiss = { state.secureDnsProviderDialogOpen = false }
            )
        }

        SettingsGroup(PrivacySettings.HISTORY_SECTION) {
            SettingsRow(PrivacySettings.HISTORY, onClick = onHistoryClick)
            RowDivider(colors.divider)
            SettingsRow(PrivacySettings.DELETE_DATA, onClick = onDeleteBrowsingDataClick)
        }
    }
}
