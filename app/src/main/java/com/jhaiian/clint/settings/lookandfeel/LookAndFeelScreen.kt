package com.jhaiian.clint.settings.lookandfeel
import com.jhaiian.clint.extensions.ExtensionPopupStyle
import com.jhaiian.clint.ui.theme.SurfaceIntensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.jhaiian.clint.ui.theme.ClintColors
import com.jhaiian.clint.ui.ClintSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.appicon.AppIcon
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.ui.theme.isBuiltInAccent
import com.jhaiian.clint.ui.theme.accentTitleRes
import com.jhaiian.clint.customtheme.customAccentLabel
import com.jhaiian.clint.customtheme.isCustomAccent
import com.jhaiian.clint.tabs.TabBarPlacement
import java.util.Locale
import com.jhaiian.clint.util.copyToClipboard

@Composable
fun LookAndFeelScreen(
    state: LookAndFeelUiState,
    onThemeSelected: (String) -> Unit,
    onCustomThemesClicked: () -> Unit,
    onAccentSelected: (String) -> Unit,
    onIntensitySelected: (SurfaceIntensity) -> Unit,
    onLiquidGlassRowClicked: () -> Unit,
    onLanguageSelected: (String) -> Unit,
    onAppIconSelected: (AppIcon) -> Unit,
    onAddressBarPositionSelected: (String) -> Unit,
    onMenuStyleSelected: (String) -> Unit,
    onExtensionPopupStyleSelected: (ExtensionPopupStyle) -> Unit,
    onScrollHideModeSelected: (String) -> Unit,
    onHideStatusBarRowClicked: () -> Unit,
    onHideSystemNavigationRowClicked: () -> Unit,
    onShowHomeButtonRowClicked: () -> Unit,
    onHomeButtonOnRightRowClicked: () -> Unit,
    onStripUrlSchemeRowClicked: () -> Unit,
    onShowTabStripRowClicked: () -> Unit,
    onTabStripPositionSelected: (String) -> Unit,
    onTabGroupsRowClicked: () -> Unit,
    onTabGroupBarPositionSelected: (String) -> Unit,
    onMenuRememberScrollRowClicked: () -> Unit,
    onCustomizeMenuRowClicked: () -> Unit,
    onHoldMenuRowClicked: () -> Unit,
    onCustomizeToolbarRowClicked: () -> Unit,
    onExitConfirmationConfirmed: (String) -> Unit,
    onBackCloseTabSelected: (String) -> Unit,
    onBackReturnHomeRowClicked: () -> Unit,
    onPopupAlertStyleSelected: (String) -> Unit,
    onPopupExtensionsFirstRowClicked: () -> Unit
) {
    val colors = LocalClintColors.current
    val intensityEnabled = isBuiltInAccent(state.accent)

    SettingsScreenScaffold(
        overlay = {
            when (state.openDialog) {
                LookAndFeelDialog.THEME -> ThemeSelectorDialog(
                    current = state.theme, onSelect = onThemeSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.ACCENT -> AccentColorDialog(
                    current = state.accent, theme = state.theme, onSelect = onAccentSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.SURFACE_INTENSITY -> SurfaceIntensityDialog(
                    current = state.intensity, theme = state.theme, accent = state.accent, onSelect = onIntensitySelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.APP_ICON -> AppIconDialog(
                    current = state.appIcon, onSelect = onAppIconSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.ADDRESS_BAR_POSITION -> AddressBarPositionDialog(
                    current = state.addressBarPosition, theme = state.theme, accent = state.accent, onSelect = onAddressBarPositionSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.MENU_STYLE -> MenuStyleDialog(
                    current = state.menuStyle, addressBarPosition = state.addressBarPosition, theme = state.theme, accent = state.accent,
                    onSelect = onMenuStyleSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.EXTENSION_POPUP_STYLE -> ExtensionPopupStyleDialog(
                    current = state.extensionPopupStyle, addressBarPosition = state.addressBarPosition, theme = state.theme, accent = state.accent,
                    onSelect = onExtensionPopupStyleSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.SCROLL_HIDE_MODE -> ScrollHideModeDialog(
                    current = state.scrollHideMode, addressBarPosition = state.addressBarPosition, theme = state.theme, accent = state.accent,
                    onSelect = onScrollHideModeSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.EXIT_CONFIRMATION -> ExitConfirmationDialog(
                    current = state.exitConfirmation, onConfirm = onExitConfirmationConfirmed, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.BACK_CLOSE_TAB -> BackCloseTabDialog(
                    current = state.backCloseTab, onSelect = onBackCloseTabSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.TAB_STRIP_POSITION -> TabBarPositionDialog(
                    title = stringResource(LookAndFeelSettings.TAB_STRIP_POSITION.title),
                    current = state.tabStripPosition, onSelect = onTabStripPositionSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.TAB_GROUP_BAR_POSITION -> TabBarPositionDialog(
                    title = stringResource(LookAndFeelSettings.TAB_GROUP_BAR_POSITION.title),
                    current = state.tabGroupBarPosition, onSelect = onTabGroupBarPositionSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.POPUP_ALERT_STYLE -> PopupAlertStyleDialog(
                    current = state.popupAlertStyle, onSelect = onPopupAlertStyleSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.LANGUAGE -> LanguageSelectorDialog(
                    current = state.language, onSelect = onLanguageSelected, onDismiss = { state.openDialog = null }
                )
                null -> {}
            }
        }
    ) {
        SettingsGroup(LookAndFeelSettings.LANGUAGE) {
            SettingsRow(
                LookAndFeelSettings.APP_LANGUAGE,
                onClick = { state.openDialog = LookAndFeelDialog.LANGUAGE },
                summary = languageSummaryText(state.language)
            )
        }

        SettingsGroup(LookAndFeelSettings.APPEARANCE) {
            SettingsRow(LookAndFeelSettings.THEME, onClick = { state.openDialog = LookAndFeelDialog.THEME })
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.ACCENT,
                onClick = { state.openDialog = LookAndFeelDialog.ACCENT },
                summary = if (isCustomAccent(state.accent)) {
                    customAccentLabel(LocalContext.current, state.accent)
                } else {
                    stringResource(accentTitleRes(state.accent))
                }
            )
            RowDivider(colors.divider)
            SettingsRow(LookAndFeelSettings.CUSTOM_THEMES, onClick = onCustomThemesClicked)
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.SURFACE_INTENSITY,
                onClick = { if (intensityEnabled) state.openDialog = LookAndFeelDialog.SURFACE_INTENSITY },
                summary = if (intensityEnabled) stringResource(state.intensity.labelRes) else stringResource(R.string.pref_surface_intensity_disabled_summary),
                enabled = intensityEnabled
            )
            RowDivider(colors.divider)
            SettingsRow(LookAndFeelSettings.LIQUID_GLASS, onClick = onLiquidGlassRowClicked, summary = glassSummary())
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.APP_ICON,
                onClick = { state.openDialog = LookAndFeelDialog.APP_ICON },
                summary = stringResource(state.appIcon.titleRes),
                trailing = { AppIconPreview(state.appIcon, 28.dp) }
            )
        }
        DarkReaderColorHint(colors)

        SettingsGroup(LookAndFeelSettings.ADDRESS_BAR) {
            SettingsRow(
                LookAndFeelSettings.ADDRESS_BAR_POSITION,
                onClick = { state.openDialog = LookAndFeelDialog.ADDRESS_BAR_POSITION },
                summary = stringResource(addressBarPositionSummaryRes(state.addressBarPosition))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.SCROLL_HIDE_MODE,
                onClick = { state.openDialog = LookAndFeelDialog.SCROLL_HIDE_MODE },
                summary = stringResource(nestedScrollSummaryRes(state.scrollHideMode))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.SHOW_HOME_BUTTON,
                onClick = onShowHomeButtonRowClicked,
                trailing = { ClintSwitch(checked = state.showHomeButton) }
            )
            RowDivider(colors.divider)
            val homeButtonOnRightEnabled = state.addressBarPosition == "bottom" && state.showHomeButton
            SettingsRow(
                LookAndFeelSettings.HOME_BUTTON_RIGHT,
                onClick = onHomeButtonOnRightRowClicked,
                summary = stringResource(if (homeButtonOnRightEnabled) R.string.pref_home_button_right_summary else R.string.pref_home_button_right_unavailable),
                enabled = homeButtonOnRightEnabled,
                trailing = { ClintSwitch(checked = state.homeButtonOnRight && homeButtonOnRightEnabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.STRIP_URL_SCHEME,
                onClick = onStripUrlSchemeRowClicked,
                trailing = { ClintSwitch(checked = state.stripUrlScheme) }
            )
            RowDivider(colors.divider)
            SettingsRow(LookAndFeelSettings.TOOLBAR_CUSTOMIZATION, onClick = onCustomizeToolbarRowClicked)
        }

        SettingsGroup(LookAndFeelSettings.TABS) {
            SettingsRow(
                LookAndFeelSettings.TAB_STRIP,
                onClick = onShowTabStripRowClicked,
                trailing = { ClintSwitch(checked = state.showTabStrip) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.TAB_STRIP_POSITION,
                onClick = { state.openDialog = LookAndFeelDialog.TAB_STRIP_POSITION },
                summary = stringResource(tabBarPositionSummaryRes(state.tabStripPosition))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.TAB_GROUPS,
                onClick = onTabGroupsRowClicked,
                trailing = { ClintSwitch(checked = state.tabGroupsEnabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.TAB_GROUP_BAR_POSITION,
                onClick = { if (state.tabGroupsEnabled) state.openDialog = LookAndFeelDialog.TAB_GROUP_BAR_POSITION },
                summary = stringResource(tabBarPositionSummaryRes(state.tabGroupBarPosition)),
                enabled = state.tabGroupsEnabled
            )
        }

        SettingsGroup(LookAndFeelSettings.MENU) {
            SettingsRow(
                LookAndFeelSettings.MENU_STYLE,
                onClick = { state.openDialog = LookAndFeelDialog.MENU_STYLE },
                summary = stringResource(menuStyleSummaryRes(state.menuStyle))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.EXTENSION_POPUP_STYLE,
                onClick = { state.openDialog = LookAndFeelDialog.EXTENSION_POPUP_STYLE },
                summary = stringResource(state.extensionPopupStyle.titleRes)
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.MENU_REMEMBER_SCROLL,
                onClick = onMenuRememberScrollRowClicked,
                trailing = { ClintSwitch(checked = state.menuRememberScroll) }
            )
            RowDivider(colors.divider)
            SettingsRow(LookAndFeelSettings.MENU_CUSTOMIZATION, onClick = onCustomizeMenuRowClicked)
            RowDivider(colors.divider)
            SettingsRow(LookAndFeelSettings.HOLD_MENU, onClick = onHoldMenuRowClicked)
        }

        SettingsGroup(LookAndFeelSettings.FULLSCREEN) {
            SettingsRow(
                LookAndFeelSettings.HIDE_STATUS_BAR,
                onClick = onHideStatusBarRowClicked,
                trailing = { ClintSwitch(checked = state.hideStatusBar) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.HIDE_SYSTEM_NAVIGATION,
                onClick = onHideSystemNavigationRowClicked,
                trailing = { ClintSwitch(checked = state.hideSystemNavigation) }
            )
        }

        SettingsGroup(LookAndFeelSettings.NAVIGATION) {
            SettingsRow(
                LookAndFeelSettings.EXIT_CONFIRMATION,
                onClick = { state.openDialog = LookAndFeelDialog.EXIT_CONFIRMATION },
                summary = stringResource(exitConfirmationSummaryRes(state.exitConfirmation))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.BACK_CLOSE_TAB,
                onClick = { state.openDialog = LookAndFeelDialog.BACK_CLOSE_TAB },
                summary = stringResource(backCloseTabSummaryRes(state.backCloseTab))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.BACK_RETURN_HOME,
                onClick = onBackReturnHomeRowClicked,
                trailing = { ClintSwitch(checked = state.backReturnHome) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.POPUP_ALERT_STYLE,
                onClick = { state.openDialog = LookAndFeelDialog.POPUP_ALERT_STYLE },
                summary = stringResource(popupAlertStyleSummaryRes(state.popupAlertStyle))
            )
            RowDivider(colors.divider)
            SettingsRow(
                LookAndFeelSettings.POPUP_EXTENSIONS_FIRST,
                onClick = onPopupExtensionsFirstRowClicked,
                trailing = { ClintSwitch(checked = state.popupExtensionsFirst) }
            )
        }
    }
}

private fun nestedScrollSummaryRes(mode: String): Int = when (mode) {
    "off" -> R.string.nested_scroll_off
    "navigation_bar" -> R.string.nested_scroll_nav_bar
    "both" -> R.string.nested_scroll_both
    else -> R.string.nested_scroll_search_bar
}

private fun tabBarPositionSummaryRes(position: String): Int = when (position) {
    TabBarPlacement.TOP -> R.string.address_bar_position_top
    TabBarPlacement.BOTTOM -> R.string.address_bar_position_bottom
    else -> R.string.tab_bar_position_follow
}

private fun addressBarPositionSummaryRes(position: String): Int = when (position) {
    "top" -> R.string.address_bar_position_top
    "bottom" -> R.string.address_bar_position_bottom
    else -> R.string.address_bar_position_split
}

private fun menuStyleSummaryRes(style: String): Int =
    if (style == "bottom_sheet") R.string.menu_style_bottom_sheet else R.string.menu_style_popup

private fun exitConfirmationSummaryRes(value: String): Int = when (value) {
    "off" -> R.string.exit_confirmation_off
    "dialog" -> R.string.exit_confirmation_dialog
    else -> R.string.exit_confirmation_toast
}

private fun backCloseTabSummaryRes(value: String): Int = when (value) {
    "any" -> R.string.back_close_tab_any
    "never" -> R.string.back_close_tab_never
    else -> R.string.back_close_tab_opener
}

private fun popupAlertStyleSummaryRes(value: String): Int =
    if (value == "snackbar") R.string.popup_alert_style_snackbar else R.string.popup_alert_style_dialog

@Composable
fun languageSummaryText(language: String): String {
    val option = languageOptions.firstOrNull { it.tag == language }
    return stringResource(option?.nameRes ?: R.string.language_system)
}

private fun Color.toHex(): String = String.format(Locale.ROOT, "#%06X", toArgb() and 0xFFFFFF)

@Composable
private fun DarkReaderColorHint(colors: ClintColors) {
    val context = LocalContext.current
    val copiedText = stringResource(R.string.download_props_copied)
    val entries = listOf(
        stringResource(R.string.pref_dark_reader_label_background) to colors.background,
        stringResource(R.string.pref_dark_reader_label_text) to colors.onSurface,
        stringResource(R.string.pref_dark_reader_label_scrollbar) to colors.primary,
        stringResource(R.string.pref_dark_reader_label_selection) to colors.primary
    )
    Text(
        text = stringResource(R.string.pref_dark_reader_theme_hint),
        color = colors.secondaryText,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 6.dp)
    )
    SettingsSection(colors.cardBackground, bottomSpacing = 10.dp) {
        entries.forEachIndexed { index, (label, color) ->
            if (index > 0) RowDivider(colors.divider)
            val hex = color.toHex()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        context.copyToClipboard(label, hex, copiedText)
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(1.dp, colors.divider, CircleShape)
                )
                Text(
                    text = label,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f).padding(start = 14.dp)
                )
                Text(
                    text = hex,
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace
                )
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = colors.iconTint,
                    modifier = Modifier.padding(start = 12.dp).size(18.dp)
                )
            }
        }
    }
    Text(
        text = stringResource(R.string.pref_dark_reader_detect_hint),
        color = colors.secondaryText,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 24.dp)
    )
}
