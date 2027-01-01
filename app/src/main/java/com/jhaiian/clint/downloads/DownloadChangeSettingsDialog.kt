package com.jhaiian.clint.downloads

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentOrderToggles
import com.jhaiian.clint.settings.common.SettingsSection
import com.jhaiian.clint.settings.common.dialogSectionBackground
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintDropdownMenu
import com.jhaiian.clint.ui.ClintDropdownTextItem
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.theme.LocalClintColors

@Stable
private class SpeedLimitInput(amount: Int, unit: String) {
    var amountText by mutableStateOf(if (amount > 0) amount.toString() else "")
    var unit by mutableStateOf(unit)

    fun bytesPerSec(context: Context): Long = resolveSpeedLimitBytesPerSec(context, amountText.toIntOrNull() ?: 0, unit)
}

@Composable
private fun rememberSpeedLimitInput(itemId: Int, bytesPerSec: Long): SpeedLimitInput {
    val context = LocalContext.current
    return remember(itemId) {
        val (amount, unit) = speedLimitBytesToAmountAndUnit(context, bytesPerSec)
        SpeedLimitInput(amount, unit)
    }
}

@Composable
fun DownloadChangeSettingsDialog(item: DownloadItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalClintColors.current

    var retryEnabled by remember(item.id) { mutableStateOf(item.retryEnabled) }
    var unmeteredOnly by remember(item.id) { mutableStateOf(item.unmeteredOnly) }
    var torrentOrder by remember(item.id) { mutableStateOf(item.torrent?.order) }
    val downloadLimit = rememberSpeedLimitInput(item.id, item.speedLimitBytesPerSec)
    val uploadLimit = rememberSpeedLimitInput(item.id, item.torrent?.uploadLimitBytesPerSec ?: 0L)

    ClintDialog(
        title = stringResource(R.string.download_change_settings_dialog_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = {
                    ClintDownloadManager.updateDownloadSettings(
                        context, item.id,
                        retryEnabled = retryEnabled,
                        unmeteredOnly = unmeteredOnly,
                        speedLimitBytesPerSec = downloadLimit.bytesPerSec(context),
                        torrentOrder = torrentOrder,
                        uploadLimitBytesPerSec = uploadLimit.bytesPerSec(context)
                    )
                    Toast.makeText(context, context.getString(R.string.download_change_settings_saved), Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                stringResource(R.string.download_change_settings_dialog_info),
                color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp)
            )

            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(16.dp)) {
                    DownloadDialogToggle(
                        title = stringResource(R.string.download_retry_enabled_title),
                        summary = stringResource(R.string.download_retry_enabled_summary),
                        checked = retryEnabled,
                        onToggle = { retryEnabled = !retryEnabled }
                    )
                    DownloadDialogToggle(
                        title = stringResource(R.string.download_unmetered_only_title),
                        summary = stringResource(R.string.download_dialog_unmetered_summary),
                        checked = unmeteredOnly,
                        onToggle = { unmeteredOnly = !unmeteredOnly }
                    )

                    torrentOrder?.let { order -> TorrentOrderToggles(order, onChange = { torrentOrder = it }) }

                    if (item.isTorrent) {
                        SpeedLimitField(R.string.torrent_download_limit_title, R.string.torrent_download_limit_summary, downloadLimit)
                        SpeedLimitField(R.string.torrent_upload_limit_title, R.string.torrent_upload_limit_summary, uploadLimit)
                    } else {
                        SpeedLimitField(R.string.download_dialog_speed_limit_title, R.string.download_dialog_speed_limit_desc, downloadLimit)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedLimitField(@StringRes title: Int, @StringRes summary: Int, input: SpeedLimitInput) {
    val colors = LocalClintColors.current
    var isMenuOpen by remember { mutableStateOf(false) }
    val kbLabel = stringResource(R.string.speed_limit_unit_kb)
    val mbLabel = stringResource(R.string.speed_limit_unit_mb)
    Text(
        stringResource(title), color = colors.onSurface,
        fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp)
    )
    Text(
        stringResource(summary), color = colors.secondaryText,
        fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        ClintOutlinedTextField(
            value = input.amountText,
            onValueChange = { text -> input.amountText = text.filter { it.isDigit() } },
            label = { Text(stringResource(R.string.download_dialog_speed_limit_hint)) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Box(Modifier.padding(start = 8.dp)) {
            Row(
                Modifier
                    .clickable { isMenuOpen = true }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (input.unit == SPEED_LIMIT_UNIT_MB) mbLabel else kbLabel, color = colors.onSurface, fontSize = 14.sp)
                Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = colors.iconTint, modifier = Modifier.padding(start = 2.dp))
            }
            ClintDropdownMenu(
                expanded = isMenuOpen,
                onDismissRequest = { isMenuOpen = false },
                modifier = Modifier.width(120.dp)
            ) {
                ClintDropdownTextItem(kbLabel) { input.unit = SPEED_LIMIT_UNIT_KB; isMenuOpen = false }
                ClintDropdownTextItem(mbLabel) { input.unit = SPEED_LIMIT_UNIT_MB; isMenuOpen = false }
            }
        }
    }
}
