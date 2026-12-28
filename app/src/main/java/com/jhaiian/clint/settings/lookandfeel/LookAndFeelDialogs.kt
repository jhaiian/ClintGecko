package com.jhaiian.clint.settings.lookandfeel

import com.jhaiian.clint.ui.theme.SurfaceIntensity
import androidx.annotation.StringRes
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.customtheme.CustomThemeRepository
import com.jhaiian.clint.customtheme.ThemeSlot
import com.jhaiian.clint.customtheme.customAccentFor
import androidx.compose.ui.text.style.TextOverflow
import com.jhaiian.clint.ui.theme.rememberIsLightTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.jhaiian.clint.ui.ClintRadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.scrollToSelection
import com.jhaiian.clint.settings.common.SettingsPickerOptionBottomSpacing
import com.jhaiian.clint.settings.common.SettingsPickerOptionContentPadding
import com.jhaiian.clint.setup.AccentSwatch
import com.jhaiian.clint.setup.AddressBarPreview
import com.jhaiian.clint.ui.CheckSlot
import com.jhaiian.clint.ui.DefaultChip
import com.jhaiian.clint.ui.DrawableImage
import com.jhaiian.clint.extensions.ExtensionPopupStyle
import com.jhaiian.clint.setup.ExtensionPopupStylePreview
import com.jhaiian.clint.setup.MenuStylePreview
import com.jhaiian.clint.setup.ScrollHidePreview
import com.jhaiian.clint.ui.SelectableCard
import com.jhaiian.clint.setup.navBarSlotDescRes
import com.jhaiian.clint.setup.navBarSlotTitleRes
import com.jhaiian.clint.setup.rememberIntensitySwatchColors
import com.jhaiian.clint.setup.scrollCardVisible
import com.jhaiian.clint.ui.ThemeSwatchUtils
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.LocaleHelper
import com.jhaiian.clint.ui.theme.isBuiltInAccent
import com.jhaiian.clint.ui.theme.ACCENT_OPTIONS
import com.jhaiian.clint.tabs.TabBarPlacement

private val OptionContentPadding = SettingsPickerOptionContentPadding
private val OptionBottomSpacing = SettingsPickerOptionBottomSpacing

@Composable
private fun rememberBgSurface(theme: String, accent: String): Pair<Color, Color> {
    val context = LocalContext.current
    val isLight = rememberIsLightTheme(theme)
    return remember(theme, accent, isLight) {
        val swatch = ThemeSwatchUtils.resolveSwatchColors(context, theme, accent)
        Color(swatch.bg) to Color(swatch.surface)
    }
}

@Composable
fun ThemeSelectorDialog(current: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val scrollState = rememberScrollState()
    ClintDialog(title = stringResource(R.string.pref_app_theme_title), onDismiss = onDismiss, scrollState = scrollState) {
        data class ThemeOption(val key: String, val titleRes: Int, val descRes: Int, val drawableRes: Int)
        listOf(
            ThemeOption("system", R.string.theme_system, R.string.theme_system_desc, R.drawable.theme_swatch_system),
            ThemeOption("dark", R.string.theme_dark, R.string.theme_dark_desc, R.drawable.theme_swatch_dark),
            ThemeOption("light", R.string.theme_light, R.string.theme_light_desc, R.drawable.theme_swatch_light)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                DrawableImage(option.drawableRes, modifier = Modifier.size(44.dp))
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
private fun AccentSectionLabel(text: String) {
    Text(
        text,
        color = LocalClintColors.current.primary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 8.dp)
    )
}

@Composable
fun AccentColorDialog(current: String, theme: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    ClintDialog(title = stringResource(R.string.pref_accent_color_title), onDismiss = onDismiss, scrollState = scrollState) {
        val customThemes = remember { CustomThemeRepository.all(context) }
        if (customThemes.isNotEmpty()) {
            AccentSectionLabel(stringResource(R.string.custom_themes_title))
            customThemes.forEach { theme ->
                val key = customAccentFor(theme.id)
                val palette = theme.palette(colors.isLight)
                SelectableCard(
                    selected = current == key, onClick = { onSelect(key) },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                    modifier = Modifier.scrollToSelection(scrollState, current == key)
                ) {
                    AccentSwatch(palette.color(ThemeSlot.BACKGROUND), palette.color(ThemeSlot.SURFACE), palette.color(ThemeSlot.PRIMARY))
                    Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                        Text(theme.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            theme.description.ifBlank { stringResource(R.string.custom_theme_tap_to_apply) },
                            color = colors.secondaryText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    CheckSlot(current == key, colors.primary)
                }
            }
            AccentSectionLabel(stringResource(R.string.accent_section_presets))
        }
        ACCENT_OPTIONS.forEach { option ->
            val swatch = remember(theme, option.key, colors.isLight) {
                ThemeSwatchUtils.resolveSwatchColors(context, theme, option.key)
            }
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                AccentSwatch(Color(swatch.bg), Color(swatch.surface), Color(swatch.accent))
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun SurfaceIntensityDialog(
    current: SurfaceIntensity,
    theme: String,
    accent: String,
    onSelect: (SurfaceIntensity) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val swatches = rememberIntensitySwatchColors(theme, accent)
    val scrollState = rememberScrollState()
    val options = buildList {
        add(IntensityOption(SurfaceIntensity.NO_TINT, swatches.noTintBg, swatches.noTintSurface, R.string.surface_intensity_no_tint_desc))
        add(IntensityOption(SurfaceIntensity.SOFT_TINT, swatches.softBg, swatches.softSurface, R.string.surface_intensity_soft_desc))
        if (isBuiltInAccent(accent)) {
            add(IntensityOption(SurfaceIntensity.STRONG_TINT, swatches.strongBg, swatches.strongSurface, R.string.surface_intensity_strong_desc))
        }
        add(
            IntensityOption(
                SurfaceIntensity.PURE_MODE, swatches.pureBg, swatches.pureSurface,
                if (colors.isLight) R.string.surface_intensity_pure_light_desc else R.string.surface_intensity_pure_dark_desc
            )
        )
        add(
            IntensityOption(
                SurfaceIntensity.AMOLED_NO_TINT, swatches.pureBg, swatches.pureSurface,
                if (colors.isLight) R.string.surface_intensity_amoled_no_tint_light_desc else R.string.surface_intensity_amoled_no_tint_dark_desc
            )
        )
    }

    ClintDialog(title = stringResource(R.string.pref_surface_intensity_title), onDismiss = onDismiss, scrollState = scrollState) {
        options.forEach { option ->
            val selected = current == option.intensity
            SelectableCard(
                selected = selected, onClick = { onSelect(option.intensity) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                AccentSwatch(option.background, option.surface, swatches.accent)
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                    Text(stringResource(option.intensity.labelRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(selected, colors.primary)
            }
        }
    }
}

private class IntensityOption(val intensity: SurfaceIntensity, val background: Color, val surface: Color, @StringRes val descRes: Int)

@Composable
fun AddressBarPositionDialog(
    current: String,
    theme: String,
    accent: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val (bg, surface) = rememberBgSurface(theme, accent)
    val onSurface = colors.onSurface
    val scrollState = rememberScrollState()

    ClintDialog(title = stringResource(R.string.pref_address_bar_position_title), onDismiss = onDismiss, scrollState = scrollState) {
        data class AddrOption(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            AddrOption("top", R.string.address_bar_position_top, R.string.address_bar_position_top_desc),
            AddrOption("bottom", R.string.address_bar_position_bottom, R.string.address_bar_position_bottom_desc),
            AddrOption("split", R.string.address_bar_position_split, R.string.address_bar_position_split_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                AddressBarPreview(option.key, bg, surface, onSurface)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun TabBarPositionDialog(
    title: String,
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val scrollState = rememberScrollState()
    ClintDialog(title = title, onDismiss = onDismiss, scrollState = scrollState) {
        listOf(
            Triple(TabBarPlacement.FOLLOW, R.string.tab_bar_position_follow, R.string.tab_bar_position_follow_desc),
            Triple(TabBarPlacement.TOP, R.string.address_bar_position_top, R.string.tab_bar_position_top_desc),
            Triple(TabBarPlacement.BOTTOM, R.string.address_bar_position_bottom, R.string.tab_bar_position_bottom_desc)
        ).forEach { (key, titleRes, descRes) ->
            SelectableCard(
                selected = current == key, onClick = { onSelect(key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == key)
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == key, colors.primary)
            }
        }
    }
}

@Composable
fun MenuStyleDialog(
    current: String,
    addressBarPosition: String,
    theme: String,
    accent: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val (bg, surface) = rememberBgSurface(theme, accent)
    val onSurface = colors.onSurface
    val panelBg = colors.popupBackground
    val scrollState = rememberScrollState()

    ClintDialog(title = stringResource(R.string.pref_menu_style_title), onDismiss = onDismiss, scrollState = scrollState) {
        data class MenuOption(val key: String, val variant: String, val titleRes: Int, val descRes: Int)
        listOf(
            MenuOption("popup", "popup", R.string.menu_style_popup, R.string.menu_style_popup_desc),
            MenuOption("bottom_sheet", "sheet", R.string.menu_style_bottom_sheet, R.string.menu_style_bottom_sheet_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, current == option.key)
            ) {
                MenuStylePreview(option.variant, addressBarPosition, bg, surface, onSurface, panelBg)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun ExtensionPopupStyleDialog(
    current: ExtensionPopupStyle,
    addressBarPosition: String,
    theme: String,
    accent: String,
    onSelect: (ExtensionPopupStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val (bg, surface) = rememberBgSurface(theme, accent)
    val scrollState = rememberScrollState()

    ClintDialog(title = stringResource(R.string.pref_ext_popup_style_title), onDismiss = onDismiss, scrollState = scrollState) {
        ExtensionPopupStyle.entries.forEach { style ->
            val selected = current == style
            SelectableCard(
                selected = selected, onClick = { onSelect(style) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                ExtensionPopupStylePreview(style, addressBarPosition, bg, surface, colors.onSurface, colors.popupBackground)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(style.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(style.descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(selected, colors.primary)
            }
        }
    }
}

@Composable
fun ScrollHideModeDialog(
    current: String,
    addressBarPosition: String,
    theme: String,
    accent: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val (bg, surface) = rememberBgSurface(theme, accent)
    val onSurface = colors.onSurface
    val scrollState = rememberScrollState()

    ClintDialog(title = stringResource(R.string.pref_nested_scroll_title), onDismiss = onDismiss, scrollState = scrollState) {
        listOf("off", "search_bar", "navigation_bar", "both").forEach { kind ->
            if (scrollCardVisible(kind, addressBarPosition)) {
                val (titleRes, descRes) = when (kind) {
                    "off" -> R.string.nested_scroll_off to R.string.nested_scroll_off_desc
                    "search_bar" -> R.string.nested_scroll_search_bar to R.string.nested_scroll_search_bar_desc
                    "navigation_bar" -> navBarSlotTitleRes(addressBarPosition) to navBarSlotDescRes(addressBarPosition)
                    else -> R.string.nested_scroll_both to R.string.nested_scroll_both_desc
                }
                val selected = when (kind) {
                    "search_bar" -> current == "search_bar" && addressBarPosition != "bottom"
                    "navigation_bar" -> (current == "search_bar" && addressBarPosition == "bottom") ||
                        (current == "navigation_bar" && addressBarPosition == "split")
                    else -> current == kind
                }
                SelectableCard(
                    selected = selected, onClick = { onSelect(kind) },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                    modifier = Modifier.scrollToSelection(scrollState, selected)
                ) {
                    ScrollHidePreview(kind, addressBarPosition, bg, surface, onSurface, animate = kind != "off")
                    Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        Text(stringResource(titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(stringResource(descRes), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    CheckSlot(selected, colors.primary)
                }
            }
        }
    }
}

@Composable
fun ExitConfirmationDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    var selected by remember(current) { mutableStateOf(current) }
    val scrollState = rememberScrollState()

    ClintDialog(
        title = stringResource(R.string.exit_confirmation_title),
        onDismiss = onDismiss,
        scrollState = scrollState,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        data class ExitOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            ExitOption("off", R.string.exit_confirmation_off, R.string.exit_confirmation_off_desc, false),
            ExitOption("toast", R.string.exit_confirmation_toast, R.string.exit_confirmation_toast_desc, true),
            ExitOption("dialog", R.string.exit_confirmation_dialog, R.string.exit_confirmation_dialog_desc, false)
        ).forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, sel)
            ) {
                ClintRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun BackCloseTabDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val scrollState = rememberScrollState()

    ClintDialog(
        title = stringResource(R.string.back_close_tab_title),
        onDismiss = onDismiss,
        scrollState = scrollState
    ) {
        data class BackOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            BackOption("opener", R.string.back_close_tab_opener, R.string.back_close_tab_opener_desc, true),
            BackOption("any", R.string.back_close_tab_any, R.string.back_close_tab_any_desc, false),
            BackOption("never", R.string.back_close_tab_never, R.string.back_close_tab_never_desc, false)
        ).forEach { option ->
            val sel = current == option.key
            SelectableCard(
                selected = sel, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, sel)
            ) {
                ClintRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun PopupAlertStyleDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val scrollState = rememberScrollState()

    ClintDialog(
        title = stringResource(R.string.pref_popup_alert_style_title),
        onDismiss = onDismiss,
        scrollState = scrollState
    ) {
        data class StyleOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            StyleOption("dialog", R.string.popup_alert_style_dialog, R.string.popup_alert_style_dialog_desc, true),
            StyleOption("snackbar", R.string.popup_alert_style_snackbar, R.string.popup_alert_style_snackbar_desc, false)
        ).forEach { option ->
            val sel = current == option.key
            SelectableCard(
                selected = sel, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, sel)
            ) {
                ClintRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun LanguageSelectorDialog(current: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val scrollState = rememberScrollState()

    ClintDialog(title = stringResource(R.string.pref_language_title), onDismiss = onDismiss, scrollState = scrollState) {
        val systemSelected = current == LocaleHelper.LANGUAGE_SYSTEM
        SelectableCard(
            selected = systemSelected, onClick = { onSelect(LocaleHelper.LANGUAGE_SYSTEM) },
            cardBackground = colors.surfaceVariant, primary = colors.primary,
            contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
            modifier = Modifier.scrollToSelection(scrollState, systemSelected)
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(stringResource(R.string.language_system), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.language_system_desc), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            CheckSlot(systemSelected, colors.primary)
        }
        languageOptions.forEach { option ->
            val selected = current == option.tag
            SelectableCard(
                selected = selected, onClick = { onSelect(option.tag) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(option.nameRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    if (option.tag == LocaleHelper.BASE_LANGUAGE_TAG) {
                        Text(
                            stringResource(R.string.language_base_desc),
                            color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                CheckSlot(selected, colors.primary)
            }
        }
    }
}
