package com.jhaiian.clint.settings.lookandfeel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.home.HOMEPAGE_DESIGN_PLAIN
import com.jhaiian.clint.browser.home.readHomepageDesign
import com.jhaiian.clint.profiles.ActiveProfile
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingSpec
import com.jhaiian.clint.settings.common.SettingsGroup
import com.jhaiian.clint.settings.common.SettingsIconTile
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.settings.common.settingsSearchHighlight
import com.jhaiian.clint.ui.ClintRadioButton
import com.jhaiian.clint.ui.ClintSlider
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.GlassLook
import com.jhaiian.clint.ui.glass.GlassLookStore
import com.jhaiian.clint.ui.glass.GlassPrefs
import com.jhaiian.clint.ui.glass.GlassSupport
import com.jhaiian.clint.ui.glass.LocalGlassStyle
import com.jhaiian.clint.ui.listscreen.ConfirmDialogConfig
import com.jhaiian.clint.ui.listscreen.ConfirmDialogHost
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlin.math.roundToInt

@Composable
internal fun glassSummary(): String {
    val look by GlassLookStore.look(LocalContext.current).collectAsState()
    return stringResource(if (look.enabled) look.level.shown.titleRes else R.string.glass_summary_off)
}

@Composable
fun LiquidGlassResetButton() {
    val context = LocalContext.current
    var confirming by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { confirming = true }) {
        Icon(
            Icons.Filled.RestartAlt,
            contentDescription = stringResource(R.string.menu_customization_reset_desc),
            tint = LocalClintColors.current.iconTint
        )
    }
    if (confirming) {
        ConfirmDialogHost(
            ConfirmDialogConfig(
                title = stringResource(R.string.glass_reset_title),
                message = stringResource(R.string.glass_reset_message),
                negativeLabel = stringResource(R.string.action_cancel),
                positiveLabel = stringResource(R.string.menu_customization_reset_action),
                onPositive = { GlassLookStore.update(context, GlassLook(enabled = GlassLookStore.look(context).value.enabled)) }
            )
        ) { confirming = false }
    }
}

@Composable
fun LiquidGlassPane() {
    val context = LocalContext.current
    val look by GlassLookStore.look(context).collectAsState()
    val onChange: (GlassLook) -> Unit = { GlassLookStore.update(context, it) }

    SettingsScreenScaffold {
        SettingsGroup(LiquidGlassSettings.MAIN) {
            SwitchRow(LiquidGlassSettings.ENABLED, look.enabled) { onChange(look.copy(enabled = it)) }
        }
        if (look.enabled) {
            LevelGroup(look, onChange)
            FinishGroup(look, onChange)
            PlacesGroup(look, onChange)
            BackgroundGroup(look, onChange)
            PowerGroup(look, onChange)
        }
    }
}

@Composable
private fun LevelGroup(look: GlassLook, onChange: (GlassLook) -> Unit) {
    val divider = LocalClintColors.current.divider
    SettingsGroup(LiquidGlassSettings.LEVEL) {
        LiquidGlassSettings.levels.entries.forEachIndexed { index, (level, spec) ->
            if (index > 0) RowDivider(divider)
            val chosen = level == look.level.shown
            SettingsRow(
                spec,
                onClick = { if (level.supported) onChange(look.copy(level = level)) },
                summary = stringResource(if (level.supported) level.descRes else R.string.glass_level_liquid_unsupported),
                enabled = level.supported,
                trailing = { ClintRadioButton(selected = chosen, modifier = Modifier.semantics { selected = chosen }) }
            )
        }
    }
}

@Composable
private fun FinishGroup(look: GlassLook, onChange: (GlassLook) -> Unit) {
    val divider = LocalClintColors.current.divider
    SettingsGroup(LiquidGlassSettings.FINISH) {
        if (GlassSupport.blur) {
            SliderRow(LiquidGlassSettings.BLUR, look.blur, GlassPrefs.MAX_BLUR, { it.toString() }) { onChange(look.copy(blur = it)) }
            RowDivider(divider)
        }
        PercentRow(LiquidGlassSettings.TINT, look.tint) { onChange(look.copy(tint = it)) }
        RowDivider(divider)
        PercentRow(LiquidGlassSettings.HIGHLIGHT, look.highlight) { onChange(look.copy(highlight = it)) }
        RowDivider(divider)
        PercentRow(LiquidGlassSettings.SHADOW, look.shadow) { onChange(look.copy(shadow = it)) }
        if (look.isLiquid) {
            RowDivider(divider)
            PercentRow(LiquidGlassSettings.REFRACTION, look.refraction) { onChange(look.copy(refraction = it)) }
            RowDivider(divider)
            SwitchRow(LiquidGlassSettings.DEPTH, look.depth) { onChange(look.copy(depth = it)) }
            RowDivider(divider)
            SwitchRow(LiquidGlassSettings.FRINGE, look.fringe) { onChange(look.copy(fringe = it)) }
        }
        RowDivider(divider)
        Hint(stringResource(R.string.glass_finish_hint))
        Hint(stringResource(if (GlassSupport.blur) R.string.glass_readable_hint else R.string.glass_blur_unsupported))
    }
}

@Composable
private fun PlacesGroup(look: GlassLook, onChange: (GlassLook) -> Unit) {
    val divider = LocalClintColors.current.divider
    SettingsGroup(LiquidGlassSettings.PLACES) {
        LiquidGlassSettings.surfaces.entries.forEachIndexed { index, (surface, spec) ->
            if (index > 0) RowDivider(divider)
            SwitchRow(spec, surface in look.surfaces) { on ->
                onChange(look.copy(surfaces = if (on) look.surfaces + surface else look.surfaces - surface))
            }
        }
    }
}

@Composable
private fun BackgroundGroup(look: GlassLook, onChange: (GlassLook) -> Unit) {
    val context = LocalContext.current
    val divider = LocalClintColors.current.divider
    val homepageHasBackground = remember(context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        readHomepageDesign(context, prefs, ActiveProfile.id(context)) != HOMEPAGE_DESIGN_PLAIN
    }
    SettingsGroup(LiquidGlassSettings.BACKGROUND) {
        SwitchRow(LiquidGlassSettings.AMBIENT, look.ambient) { onChange(look.copy(ambient = it)) }
        if (look.ambient) {
            RowDivider(divider)
            PercentRow(LiquidGlassSettings.AMBIENT_STRENGTH, look.ambientStrength) { onChange(look.copy(ambientStrength = it)) }
            if (homepageHasBackground) {
                RowDivider(divider)
                Hint(stringResource(R.string.glass_ambient_homepage_hint))
            }
        }
    }
}

@Composable
private fun PowerGroup(look: GlassLook, onChange: (GlassLook) -> Unit) {
    val savingNow = GlassSupport.blur && LocalGlassStyle.current?.live == false
    SettingsGroup(LiquidGlassSettings.POWER) {
        SwitchRow(LiquidGlassSettings.SAVER, look.saver) { onChange(look.copy(saver = it)) }
        if (savingNow) {
            RowDivider(LocalClintColors.current.divider)
            Hint(stringResource(R.string.glass_saver_active))
        }
    }
}

@Composable
private fun SwitchRow(spec: SettingSpec, checked: Boolean, onToggle: (Boolean) -> Unit) {
    SettingsRow(spec, onClick = { onToggle(!checked) }, trailing = { ClintSwitch(checked = checked) })
}

@Composable
private fun PercentRow(spec: SettingSpec, percent: Int, onPick: (Int) -> Unit) {
    SliderRow(spec, percent, GlassPrefs.MAX_PERCENT, { stringResource(R.string.homepage_percent_value, it) }, onPick)
}

@Composable
private fun SliderRow(spec: SettingSpec, value: Int, max: Int, label: @Composable (Int) -> String, onPick: (Int) -> Unit) {
    val colors = LocalClintColors.current
    val title = stringResource(spec.title)
    var dragged by remember { mutableStateOf<Float?>(null) }
    val shown = dragged ?: value.toFloat()
    Row(
        Modifier
            .fillMaxWidth()
            .settingsSearchHighlight(title, colors.primary)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(spec.icon, colors)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Row {
                Text(
                    title,
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 21.sp,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Text(label(shown.roundToInt()), color = colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
            }
            ClintSlider(
                value = shown,
                onValueChange = { dragged = it },
                onValueChangeFinished = {
                    dragged?.let { onPick(it.roundToInt()) }
                    dragged = null
                },
                valueRange = 0f..max.toFloat(),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = title }
            )
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        color = LocalClintColors.current.secondaryText,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}
