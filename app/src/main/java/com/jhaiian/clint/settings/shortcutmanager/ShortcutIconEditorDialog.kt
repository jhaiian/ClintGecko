package com.jhaiian.clint.settings.shortcutmanager

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.profiles.ProfileRepository
import com.jhaiian.clint.profiles.shortcutProfileFieldVisible
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.shortcuts.ShortcutIcon
import com.jhaiian.clint.shortcuts.ShortcutIconImage
import com.jhaiian.clint.shortcuts.ShortcutIconRenderer
import com.jhaiian.clint.shortcuts.ShortcutIconShape
import com.jhaiian.clint.shortcuts.ShortcutIconStyle
import com.jhaiian.clint.ui.ClintColorSwatchGrid
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintSlider
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val BACKGROUND_PRESETS = listOf(0xFFFFFFFF.toInt(), 0xFF1B1B1F.toInt()) + ProfileRepository.palette

interface ShortcutIconEditorState {
    var iconStyle: ShortcutIconStyle
    var customIcon: Bitmap?
    val iconLabel: String
    val iconThemeColor: Int?
    val iconProfileId: String
    val sourceMaskable: Boolean
}

@Composable
fun rememberShortcutIcon(state: ShortcutIconEditorState, storedIcon: Bitmap?): ShortcutIcon? {
    val context = LocalContext.current
    val source = state.customIcon ?: storedIcon
    val maskable = state.sourceMaskable && state.customIcon == null
    val icon by produceState<ShortcutIcon?>(null, source, state.iconStyle, state.iconLabel, state.iconProfileId, maskable) {
        value = withContext(Dispatchers.Default) {
            ShortcutIconRenderer.render(
                context,
                source,
                state.iconStyle,
                state.iconLabel,
                state.iconThemeColor,
                state.iconProfileId,
                maskable
            )
        }
    }
    return icon
}

@Composable
fun ShortcutIconEditorDialog(
    state: ShortcutIconEditorState,
    storedIcon: Bitmap?,
    onPickIcon: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val initialStyle = remember { state.iconStyle }
    val initialIcon = remember { state.customIcon }
    val cancel = {
        state.iconStyle = initialStyle
        state.customIcon = initialIcon
        onDismiss()
    }
    val style = state.iconStyle
    val source = state.customIcon ?: storedIcon
    val icon = rememberShortcutIcon(state, storedIcon)
    fun update(transform: ShortcutIconStyle.() -> ShortcutIconStyle) {
        state.iconStyle = state.iconStyle.transform()
    }

    ClintDialog(
        title = stringResource(R.string.shortcut_icon_editor_title),
        onDismiss = cancel,
        footer = {
            ClintDialogActionFooter(
                onCancel = cancel,
                positiveLabel = stringResource(R.string.shortcut_icon_apply),
                onPositive = onDismiss
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                icon?.let { ShortcutIconImage(it, 96.dp) }
            }
            TextButton(onClick = onPickIcon, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Filled.Image, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.shortcut_icon_choose_image),
                    color = colors.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        EditorSectionLabel(stringResource(R.string.shortcut_icon_shape))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShortcutIconShape.entries.forEach { shape ->
                ShapeOption(
                    shape = shape,
                    selected = style.shape == shape,
                    modifier = Modifier.weight(1f),
                    onClick = { update { copy(shape = shape) } }
                )
            }
        }

        EditorSectionLabel(stringResource(R.string.shortcut_icon_background))
        SettingsSection(colors.dialogSectionBackground, modifier = Modifier.padding(horizontal = 8.dp), bottomSpacing = 0.dp) {
            EditorSwitchRow(
                title = stringResource(R.string.shortcut_icon_background_fill),
                summary = stringResource(R.string.shortcut_icon_background_fill_summary),
                checked = style.background != null,
                onToggle = {
                    update { copy(background = if (background == null) state.iconThemeColor ?: BACKGROUND_PRESETS.first() else null) }
                }
            )
            style.background?.let { background ->
                ClintColorSwatchGrid(
                    presets = BACKGROUND_PRESETS,
                    selected = background,
                    onSelect = { color -> update { copy(background = color) } },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
                    columns = 6,
                    swatchSize = 36.dp
                )
            }
        }

        EditorSectionLabel(stringResource(R.string.shortcut_icon_padding))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ClintSlider(
                value = style.padding.toFloat(),
                onValueChange = { value -> update { copy(padding = value.toInt()) } },
                modifier = Modifier.weight(1f),
                valueRange = 0f..ShortcutIconStyle.PADDING_MAX.toFloat(),
                steps = ShortcutIconStyle.PADDING_MAX / ShortcutIconStyle.PADDING_STEP - 1
            )
            Text(
                stringResource(R.string.shortcut_icon_padding_value, style.padding),
                color = colors.secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        SettingsSection(colors.dialogSectionBackground, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp), bottomSpacing = 8.dp) {
            val usable = ShortcutIconRenderer.isUsable(source)
            EditorSwitchRow(
                title = stringResource(R.string.shortcut_icon_letter),
                summary = stringResource(if (usable) R.string.shortcut_icon_letter_summary else R.string.shortcut_icon_letter_forced_summary),
                checked = ShortcutIconRenderer.usesLetter(source, style),
                enabled = usable,
                onToggle = { update { copy(letter = !letter) } }
            )
            if (shortcutProfileFieldVisible(context, state.iconProfileId)) {
                EditorSwitchRow(
                    title = stringResource(R.string.shortcut_icon_profile_badge),
                    summary = stringResource(R.string.shortcut_icon_profile_badge_summary),
                    checked = style.profileBadge,
                    onToggle = { update { copy(profileBadge = !profileBadge) } }
                )
            }
        }
    }
}

@Composable
private fun EditorSectionLabel(text: String) {
    Text(
        text,
        color = LocalClintColors.current.primary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
    )
}

@Composable
private fun ShapeOption(shape: ShortcutIconShape, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    val preview: Shape = when (shape) {
        ShortcutIconShape.CIRCLE -> CircleShape
        ShortcutIconShape.SQUARE -> RoundedCornerShape(7.dp)
        ShortcutIconShape.AUTO -> RoundedCornerShape(12.dp)
    }
    val label = stringResource(
        when (shape) {
            ShortcutIconShape.AUTO -> R.string.shortcut_icon_shape_auto
            ShortcutIconShape.CIRCLE -> R.string.shortcut_icon_shape_circle
            ShortcutIconShape.SQUARE -> R.string.shortcut_icon_shape_square
        }
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primary.copy(alpha = 0.12f) else insideGlass(colors.dialogSectionBackground),
        border = if (selected) BorderStroke(1.5.dp, colors.primary) else null,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(preview)
                    .background(if (selected) colors.primary else colors.secondaryText.copy(alpha = 0.35f))
            )
            Text(
                label,
                color = if (selected) colors.primary else colors.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
            )
        }
    }
}

@Composable
private fun EditorSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean = true
) {
    val colors = LocalClintColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Switch, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = if (enabled) colors.onSurface else colors.secondaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(summary, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        ClintSwitch(checked = checked)
    }
}
