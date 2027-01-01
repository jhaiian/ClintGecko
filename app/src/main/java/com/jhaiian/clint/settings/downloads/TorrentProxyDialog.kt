package com.jhaiian.clint.settings.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.torrent.TorrentProxy
import com.jhaiian.clint.settings.backuprestore.PasswordVisibilityToggle
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintOutlinedPasswordField
import com.jhaiian.clint.ui.ClintOutlinedTextField
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
internal fun TorrentProxyDialog(initial: TorrentProxy?, onConfirm: (TorrentProxy) -> Unit, onDismiss: () -> Unit) {
    var hostText by rememberSaveable { mutableStateOf(initial?.host.orEmpty()) }
    var portText by rememberSaveable { mutableStateOf((initial?.port ?: DownloadSettingsKeys.TORRENT_PROXY_PORT.default).toString()) }
    var username by rememberSaveable { mutableStateOf(initial?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf(initial?.password.orEmpty()) }
    var isPasswordVisible by rememberSaveable { mutableStateOf(false) }
    val host = TorrentProxy.hostOf(hostText)
    val port = portText.trim().toIntOrNull()?.takeIf { it in TorrentProxy.PORTS }

    ClintDialog(
        title = stringResource(R.string.torrent_proxy_server_title),
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = { if (host != null && port != null) onConfirm(TorrentProxy(host, port, username.trim(), password)) },
                positiveEnabled = host != null && port != null
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProxyField(
                value = hostText,
                onValueChange = { hostText = it },
                label = stringResource(R.string.torrent_proxy_host),
                keyboardType = KeyboardType.Uri,
                error = stringResource(R.string.torrent_proxy_host_invalid).takeIf { hostText.isNotBlank() && host == null }
            )
            ProxyField(
                value = portText,
                onValueChange = { portText = it },
                label = stringResource(R.string.torrent_proxy_port),
                keyboardType = KeyboardType.Number,
                error = portError(TorrentProxy.PORTS).takeIf { port == null }
            )
            ProxyField(
                value = username,
                onValueChange = { username = it },
                label = stringResource(R.string.http_auth_username),
                keyboardType = KeyboardType.Text
            )
            ClintOutlinedPasswordField(
                value = password,
                onValueChange = { password = it },
                passwordVisible = isPasswordVisible,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.http_auth_password)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { PasswordVisibilityToggle(isPasswordVisible) { isPasswordVisible = !isPasswordVisible } }
            )
            Text(
                stringResource(R.string.torrent_proxy_message),
                color = LocalClintColors.current.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
internal fun portError(ports: IntRange): String = stringResource(R.string.torrent_port_invalid, ports.first, ports.last)

@Composable
private fun ProxyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType,
    error: String? = null
) = ClintOutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = Modifier.fillMaxWidth(),
    label = { Text(label) },
    isError = error != null,
    singleLine = true,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = keyboardType),
    supportingText = error?.let { { Text(it) } }
)
