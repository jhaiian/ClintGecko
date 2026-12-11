package com.jhaiian.clint.settings.lookandfeel

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.appicon.AppIcon
import com.jhaiian.clint.settings.common.SettingsPickerOptionBottomSpacing
import com.jhaiian.clint.settings.common.SettingsPickerOptionContentPadding
import com.jhaiian.clint.ui.CheckSlot
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.SelectableCard
import com.jhaiian.clint.ui.scrollToSelection
import com.jhaiian.clint.ui.theme.LocalClintColors

private val AppIconShape = RoundedCornerShape(30)

@Composable
fun AppIconPreview(icon: AppIcon, size: Dp, modifier: Modifier = Modifier) {
    val colors = LocalClintColors.current
    Box(
        modifier
            .size(size)
            .clip(AppIconShape)
            .background(colorResource(icon.backgroundRes))
            .border(1.dp, colors.divider, AppIconShape)
    ) {
        Image(
            painter = painterResource(icon.foregroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(1.5f)
        )
    }
}

@Composable
fun AppIconDialog(current: AppIcon, onSelect: (AppIcon) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val scrollState = rememberScrollState()
    ClintDialog(title = stringResource(R.string.pref_app_icon_title), onDismiss = onDismiss, scrollState = scrollState) {
        Text(
            stringResource(R.string.app_icon_dialog_note),
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        )
        AppIcon.entries.forEach { icon ->
            val selected = current == icon
            SelectableCard(
                selected = selected, onClick = { onSelect(icon) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                AppIconPreview(icon, 44.dp)
                Text(
                    stringResource(icon.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)
                )
                CheckSlot(selected, colors.primary)
            }
        }
    }
}
