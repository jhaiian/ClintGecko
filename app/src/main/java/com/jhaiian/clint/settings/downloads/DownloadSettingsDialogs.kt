package com.jhaiian.clint.settings.downloads
import com.jhaiian.clint.ui.ClintDropdownTextItem
import com.jhaiian.clint.ui.ClintDropdownMenu
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Warning
import androidx.core.graphics.drawable.toBitmap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import com.jhaiian.clint.ui.ClintOutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.CheckSlot
import com.jhaiian.clint.ui.SelectableCard
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.settings.common.SettingsPickerOptionBottomSpacing
import com.jhaiian.clint.settings.common.SettingsPickerOptionContentPadding
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.downloads.SPEED_LIMIT_UNIT_KB
import com.jhaiian.clint.downloads.SPEED_LIMIT_UNIT_MB
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.glass.insideGlass
import com.jhaiian.clint.ui.theme.LocalClintColors
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import com.jhaiian.clint.downloads.DownloadManagerAppIds
import com.jhaiian.clint.downloads.customDownloadManagerLabel
import com.jhaiian.clint.downloads.isDownloadManagerAppInstalled
import com.jhaiian.clint.downloads.queryExternalDownloadManagerApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val OptionContentPadding = SettingsPickerOptionContentPadding
private val OptionBottomSpacing = SettingsPickerOptionBottomSpacing

@Composable
fun DownloadDialogUiDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDialog(title = stringResource(R.string.download_dialog_ui_title), onDismiss = onDismiss) {
        data class Option(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            Option(DownloadSettingsKeys.DIALOG_UI_STANDARD, R.string.download_dialog_ui_standard, R.string.download_dialog_ui_standard_desc),
            Option(DownloadSettingsKeys.DIALOG_UI_COMPACT, R.string.download_dialog_ui_compact, R.string.download_dialog_ui_compact_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun DuplicateHandlingDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDialog(title = stringResource(R.string.download_duplicate_handling_title), onDismiss = onDismiss) {
        data class Option(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            Option(DownloadSettingsKeys.DUPLICATE_ASK, R.string.download_duplicate_handling_ask, R.string.download_duplicate_handling_ask_desc),
            Option(DownloadSettingsKeys.DUPLICATE_ADD, R.string.download_duplicate_handling_add, R.string.download_duplicate_handling_add_desc),
            Option(DownloadSettingsKeys.DUPLICATE_OVERWRITE, R.string.download_duplicate_handling_overwrite, R.string.download_duplicate_handling_overwrite_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

internal fun duplicateHandlingLabelRes(value: String): Int = when (value) {
    DownloadSettingsKeys.DUPLICATE_ADD -> R.string.download_duplicate_handling_add
    DownloadSettingsKeys.DUPLICATE_OVERWRITE -> R.string.download_duplicate_handling_overwrite
    else -> R.string.download_duplicate_handling_ask
}

@Composable
fun MeasurementSystemDialog(
    current: Boolean,
    onSelect: (decimal: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    ClintDialog(title = stringResource(R.string.measurement_system_dialog_title), onDismiss = onDismiss) {
        data class Option(val decimal: Boolean, val titleRes: Int, val descRes: Int)
        listOf(
            Option(false, R.string.measurement_system_binary, R.string.measurement_system_binary_desc),
            Option(true, R.string.measurement_system_decimal, R.string.measurement_system_decimal_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.decimal, onClick = { onSelect(option.decimal) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.decimal, colors.primary)
            }
        }
    }
}

@Composable
fun DownloadManagerDialog(
    current: String,
    customPackage: String?,
    onSelect: (appId: String) -> Unit,
    onSelectCustom: (packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    var pickingApp by remember { mutableStateOf(false) }
    if (pickingApp) {
        CustomDownloadManagerPickerDialog(
            current = customPackage.takeIf { current == DownloadManagerAppIds.CUSTOM },
            onSelect = onSelectCustom,
            onDismiss = { pickingApp = false }
        )
        return
    }
    data class Option(val appId: String, val titleRes: Int)
    val options = listOf(
        Option(DownloadManagerAppIds.CLINT, R.string.download_manager_option_clint),
        Option(DownloadManagerAppIds.ONEDM, R.string.download_manager_option_1dm),
        Option(DownloadManagerAppIds.ONEDM_PLUS, R.string.download_manager_option_1dm_plus),
        Option(DownloadManagerAppIds.ONEDM_LITE, R.string.download_manager_option_1dm_lite),
        Option(DownloadManagerAppIds.ADM, R.string.download_manager_option_adm)
    )
    ClintDialog(title = stringResource(R.string.download_manager_dialog_title), onDismiss = onDismiss) {
        SettingsSection(colors.dialogSectionBackground, bottomSpacing = 12.dp) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Filled.Warning, contentDescription = null, tint = colors.colorError,
                    modifier = Modifier.padding(top = 1.dp).size(20.dp)
                )
                Column(Modifier.padding(start = 10.dp)) {
                    Text(
                        stringResource(R.string.download_manager_warning_title), color = colors.onSurface,
                        fontSize = 14.sp, fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.download_manager_custom_note), color = colors.secondaryText,
                        fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        options.forEach { option ->
            val installed = remember(option.appId) { isDownloadManagerAppInstalled(context, option.appId) }
            val selected = current == option.appId
            Card(
                onClick = { if (installed) onSelect(option.appId) },
                enabled = installed,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = OptionBottomSpacing)
                    .alpha(if (!installed) 0.35f else if (selected) 1.0f else 0.6f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = insideGlass(colors.surfaceVariant), disabledContainerColor = insideGlass(colors.surfaceVariant)),
                border = if (selected) BorderStroke(3.dp, colors.primary) else null
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(OptionContentPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                        Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        if (!installed) {
                            Text(stringResource(R.string.download_manager_not_installed), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    CheckSlot(selected, colors.primary)
                }
            }
        }
        val customSelected = current == DownloadManagerAppIds.CUSTOM
        val customLabel = remember(customPackage) { customPackage?.let { customDownloadManagerLabel(context, it) } }
        val customSubtitle = when {
            customPackage == null -> stringResource(R.string.download_manager_custom_choose)
            customLabel == null -> stringResource(R.string.download_manager_not_installed)
            else -> customLabel
        }
        Card(
            onClick = { pickingApp = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = OptionBottomSpacing)
                .alpha(if (customSelected) 1.0f else 0.6f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = insideGlass(colors.surfaceVariant)),
            border = if (customSelected) BorderStroke(3.dp, colors.primary) else null
        ) {
            Row(
                Modifier.fillMaxWidth().padding(OptionContentPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(R.string.download_manager_option_custom), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(customSubtitle, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(customSelected, colors.primary)
            }
        }
    }
}

private class CustomDownloadManagerEntry(val packageName: String, val label: String, val icon: ImageBitmap?)

@Composable
private fun CustomDownloadManagerPickerDialog(
    current: String?,
    onSelect: (packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val iconSizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val apps by produceState<List<CustomDownloadManagerEntry>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            queryExternalDownloadManagerApps(context).map { app ->
                CustomDownloadManagerEntry(
                    packageName = app.packageName,
                    label = app.label,
                    icon = app.icon?.let { drawable ->
                        runCatching { drawable.toBitmap(iconSizePx, iconSizePx).asImageBitmap() }.getOrNull()
                    }
                )
            }
        }
    }
    ClintDialog(title = stringResource(R.string.download_manager_custom_picker_title), onDismiss = onDismiss) {
        val list = apps
        when {
            list == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
            }
            list.isEmpty() -> Text(
                stringResource(R.string.download_manager_custom_empty), color = colors.secondaryText, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 4.dp)
            )
            else -> list.forEach { app ->
                val selected = app.packageName == current
                SelectableCard(
                    selected = selected, onClick = { onSelect(app.packageName) },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon, contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Icon(
                            Icons.Filled.Apps, contentDescription = null, tint = colors.iconTint,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        Text(
                            app.label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            app.packageName, color = colors.secondaryText, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    CheckSlot(selected, colors.primary)
                }
            }
        }
    }
}

@Composable
private fun NumberEntryDialog(
    title: String,
    message: String,
    hint: String,
    initialValue: Int,
    minValue: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    var text by remember { mutableStateOf(initialValue.toString()) }

    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(stringResource(R.string.action_ok)) { onConfirm(text.toIntOrNull()?.coerceAtLeast(minValue) ?: initialValue) }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(message, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(16.dp)) {
                    ClintOutlinedTextField(
                        value = text,
                        onValueChange = { new -> if (new.all { it.isDigit() }) text = new },
                        label = { Text(hint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun RetryCountDialog(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    NumberEntryDialog(
        title = stringResource(R.string.download_retry_count_dialog_title),
        message = stringResource(R.string.download_retry_count_dialog_message),
        hint = stringResource(R.string.download_retry_count_dialog_hint),
        initialValue = current,
        minValue = 0,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun RetryIntervalDialog(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    NumberEntryDialog(
        title = stringResource(R.string.download_retry_interval_dialog_title),
        message = stringResource(R.string.download_retry_interval_dialog_message),
        hint = stringResource(R.string.download_retry_interval_dialog_hint),
        initialValue = current,
        minValue = 1,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun SpeedLimitDialog(
    currentAmount: Int,
    currentUnit: String,
    onConfirm: (amount: Int, unit: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.download_speed_limit_dialog_title)
) {
    val colors = LocalClintColors.current
    var amountText by remember { mutableStateOf(if (currentAmount > 0) currentAmount.toString() else "") }
    var unit by remember { mutableStateOf(currentUnit) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            ClintDialogFooter {
                ClintDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                ClintDialogButton(stringResource(R.string.action_ok)) { onConfirm(amountText.toIntOrNull()?.coerceAtLeast(0) ?: 0, unit) }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                stringResource(R.string.download_speed_limit_dialog_message),
                color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)
            )
            SettingsSection(colors.dialogSectionBackground) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ClintOutlinedTextField(
                        value = amountText,
                        onValueChange = { new -> if (new.all { it.isDigit() }) amountText = new },
                        label = { Text(stringResource(R.string.download_speed_limit_dialog_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.padding(start = 8.dp)) {
                        val unitLabel = stringResource(if (unit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { unitMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(unitLabel, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Icon(
                                Icons.Filled.ArrowDownward, contentDescription = null,
                                tint = colors.iconTint, modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        ClintDropdownMenu(
                            expanded = unitMenuExpanded,
                            onDismissRequest = { unitMenuExpanded = false }
                        ) {
                            ClintDropdownTextItem(stringResource(R.string.speed_limit_unit_kb)) { unit = SPEED_LIMIT_UNIT_KB; unitMenuExpanded = false }
                            ClintDropdownTextItem(stringResource(R.string.speed_limit_unit_mb)) { unit = SPEED_LIMIT_UNIT_MB; unitMenuExpanded = false }
                        }
                    }
                }
            }
        }
    }
}
