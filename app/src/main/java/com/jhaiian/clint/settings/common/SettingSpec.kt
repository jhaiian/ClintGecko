package com.jhaiian.clint.settings.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.ui.theme.LocalClintColors

class SettingSpec(
    @StringRes val title: Int,
    val icon: ImageVector,
    @StringRes val summary: Int? = null,
    val keywords: List<Int> = emptyList(),
    val isAvailable: (Context) -> Boolean = { true }
)

class SettingsGroupSpec(@StringRes val label: Int?, vararg rows: SettingSpec) {
    val rows: List<SettingSpec> = rows.toList()
}

@Composable
fun SettingsGroup(group: SettingsGroupSpec, bottomSpacing: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    group.label?.let { SettingsSectionLabel(stringResource(it)) }
    SettingsSection(LocalClintColors.current.cardBackground, bottomSpacing = bottomSpacing, content = content)
}

@Composable
fun SettingsRow(
    spec: SettingSpec,
    onClick: () -> Unit,
    summary: String = spec.summary?.let { stringResource(it) }.orEmpty(),
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    SettingsRow(
        icon = spec.icon,
        title = stringResource(spec.title),
        summary = summary,
        colors = LocalClintColors.current,
        onClick = onClick,
        enabled = enabled,
        trailing = trailing
    )
}
