package com.jhaiian.clint.settings.main
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.settings.SettingsDestination
import com.jhaiian.clint.settings.SettingsListGroup
import com.jhaiian.clint.settings.common.RowDivider
import com.jhaiian.clint.settings.common.SettingsRow
import com.jhaiian.clint.settings.common.SettingsScreenScaffold
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.SettingsSectionLabel
import com.jhaiian.clint.settings.common.settingsSearchHighlight
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.glassCard
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.material.icons.Icons

@Composable
fun MainSettingsScreen(
    versionName: String,
    selected: SettingsDestination?,
    onSearchClick: () -> Unit,
    onDestinationClick: (SettingsDestination) -> Unit
) {
    SettingsScreenScaffold {
        SettingsSearchPill(onClick = onSearchClick)
        SupportClintCard(onClick = { onDestinationClick(SettingsDestination.SUPPORT_CLINT) })
        SettingsListGroup.entries.forEach { group ->
            group.label?.let { SettingsSectionLabel(stringResource(it)) }
            MainSettingsGroup(
                destinations = SettingsDestination.entries.filter { it.group == group },
                versionName = versionName,
                selected = selected,
                onDestinationClick = onDestinationClick
            )
        }
    }
}

@Composable
private fun MainSettingsGroup(
    destinations: List<SettingsDestination>,
    versionName: String,
    selected: SettingsDestination?,
    onDestinationClick: (SettingsDestination) -> Unit
) {
    val colors = LocalClintColors.current
    SettingsSection(colors.cardBackground) {
        destinations.forEachIndexed { index, destination ->
            if (index > 0) RowDivider(colors.divider)
            SettingsRow(
                icon = destination.icon,
                title = stringResource(destination.title),
                summary = destination.summary?.let { summaryRes ->
                    if (destination.summaryShowsVersion) stringResource(summaryRes, versionName) else stringResource(summaryRes)
                }.orEmpty(),
                colors = colors,
                selected = destination == selected,
                onClick = { onDestinationClick(destination) }
            )
        }
    }
}

@Composable
private fun SupportClintCard(onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(24.dp), lerp(colors.cardBackground, colors.primary, 0.16f))
            .settingsSearchHighlight(stringResource(SettingsDestination.SUPPORT_CLINT.title), colors.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(colors.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                SettingsDestination.SUPPORT_CLINT.icon,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
            Text(
                stringResource(SettingsDestination.SUPPORT_CLINT.title),
                color = colors.onSurface,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.support_clint_summary),
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun SettingsSearchPill(onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .height(56.dp)
            .glassCard(GlassSurface.SETTINGS_CARDS, RoundedCornerShape(28.dp), colors.cardBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp)
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = colors.iconTint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            stringResource(R.string.settings_search),
            color = colors.secondaryText,
            fontSize = 16.sp,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
