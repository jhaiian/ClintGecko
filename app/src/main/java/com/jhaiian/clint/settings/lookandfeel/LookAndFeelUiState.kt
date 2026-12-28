package com.jhaiian.clint.settings.lookandfeel

import com.jhaiian.clint.appicon.AppIcon
import com.jhaiian.clint.extensions.ExtensionPopupStyle
import com.jhaiian.clint.ui.theme.SurfaceIntensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class LookAndFeelDialog {
    THEME, ACCENT, SURFACE_INTENSITY, APP_ICON, ADDRESS_BAR_POSITION, MENU_STYLE, EXTENSION_POPUP_STYLE, SCROLL_HIDE_MODE, EXIT_CONFIRMATION, BACK_CLOSE_TAB, POPUP_ALERT_STYLE, LANGUAGE,
    TAB_STRIP_POSITION, TAB_GROUP_BAR_POSITION
}

class LookAndFeelUiState {
    var theme by mutableStateOf("")
    var accent by mutableStateOf("")
    var intensity by mutableStateOf(SurfaceIntensity.SOFT_TINT)
    var language by mutableStateOf("")
    var appIcon by mutableStateOf(AppIcon.CLASSIC)

    var scrollHideMode by mutableStateOf("")
    var addressBarPosition by mutableStateOf("")
    var menuStyle by mutableStateOf("")
    var extensionPopupStyle by mutableStateOf(ExtensionPopupStyle.DIALOG)
    var menuRememberScroll by mutableStateOf(false)
    var hideStatusBar by mutableStateOf(false)
    var hideSystemNavigation by mutableStateOf(false)
    var showHomeButton by mutableStateOf(false)
    var homeButtonOnRight by mutableStateOf(false)
    var stripUrlScheme by mutableStateOf(false)
    var showTabStrip by mutableStateOf(false)
    var tabStripPosition by mutableStateOf("")
    var tabGroupsEnabled by mutableStateOf(false)
    var tabGroupBarPosition by mutableStateOf("")

    var exitConfirmation by mutableStateOf("")
    var backCloseTab by mutableStateOf("")
    var backReturnHome by mutableStateOf(false)
    var popupAlertStyle by mutableStateOf("")
    var popupExtensionsFirst by mutableStateOf(false)

    var openDialog by mutableStateOf<LookAndFeelDialog?>(null)
}
