package com.jhaiian.clint.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.FilterChipPill
import com.jhaiian.clint.ui.ClintCompactTextField
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.theme.LocalClintColors
import org.json.JSONArray
import org.json.JSONObject

internal enum class StorageArea(val key: String) { COOKIES("cookies"), LOCAL("local"), SESSION("session") }

internal class StorageEntry(val key: String, val value: String)

internal object DevToolsStorage {
    fun request(op: String, area: StorageArea, key: String = "", value: String = ""): String =
        JSONObject()
            .put("op", op)
            .put("area", area.key)
            .put("key", key)
            .put("value", value)
            .toString()
            .replace(" ", "\\u2028")
            .replace(" ", "\\u2029")

    fun parse(raw: String?): Map<StorageArea, List<StorageEntry>>? {
        val json = runCatching { JSONObject(DevToolsSource.decode(raw) ?: return null) }.getOrNull() ?: return null
        return StorageArea.entries.associateWith { area -> entriesOf(json.optJSONArray(area.key)) }
    }

    private fun entriesOf(array: JSONArray?): List<StorageEntry> {
        if (array == null) return emptyList()
        return List(array.length()) { index ->
            val pair = array.optJSONArray(index)
            StorageEntry(pair?.optString(0).orEmpty(), pair?.optString(1).orEmpty())
        }
    }
}

internal class StorageState {
    var data by mutableStateOf<Map<StorageArea, List<StorageEntry>>>(emptyMap())
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun begin() {
        loading = true
    }

    fun finish(raw: String?) {
        loading = false
        val parsed = DevToolsStorage.parse(raw)
        failed = parsed == null
        if (parsed != null) data = parsed
    }

    fun entries(area: StorageArea): List<StorageEntry> = data[area].orEmpty()
}

@Composable
internal fun StoragePane(
    state: StorageState,
    onChange: (op: String, area: StorageArea, key: String, value: String) -> Unit,
    modifier: Modifier
) {
    val colors = LocalClintColors.current
    var area by remember { mutableStateOf(StorageArea.COOKIES) }
    var editing by remember { mutableStateOf<StorageEntry?>(null) }
    var adding by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val entries = state.entries(area)
    val areaLabel = areaLabel(area)

    Column(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
        ) {
            StorageArea.entries.forEach { candidate ->
                FilterChipPill(areaLabel(candidate), state.entries(candidate).size, null, area == candidate) { area = candidate }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (area == StorageArea.COOKIES) stringResource(R.string.devtools_storage_cookie_note) else "",
                color = colors.secondaryText,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.devtools_storage_add), tint = colors.iconTint)
            }
            IconButton(enabled = entries.isNotEmpty(), onClick = { confirmClear = true }) {
                Icon(
                    Icons.Filled.DeleteSweep,
                    contentDescription = stringResource(R.string.devtools_storage_clear),
                    tint = if (entries.isNotEmpty()) colors.iconTint else colors.secondaryText
                )
            }
        }
        when {
            state.failed && state.data.isEmpty() -> StorageMessage(stringResource(R.string.devtools_storage_failed))
            state.data.isEmpty() -> StorageMessage(stringResource(R.string.devtools_storage_loading))
            entries.isEmpty() -> StorageMessage(stringResource(R.string.devtools_storage_empty))
            else -> SelectionContainer(Modifier.weight(1f, fill = false)) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardBackground)
                ) {
                    itemsIndexed(entries, key = { index, entry -> "$index:${entry.key}" }) { _, entry ->
                        StorageRow(
                            entry = entry,
                            onEdit = { editing = entry },
                            onDelete = { onChange("remove", area, entry.key, "") }
                        )
                    }
                }
            }
        }
    }

    editing?.let { entry ->
        KeyValueDialog(
            title = stringResource(R.string.devtools_storage_edit),
            initialKey = entry.key,
            initialValue = entry.value,
            keyEditable = false,
            onDismiss = { editing = null },
            onSave = { key, value ->
                onChange("set", area, key, value)
                editing = null
            }
        )
    }

    if (adding) {
        KeyValueDialog(
            title = stringResource(R.string.devtools_storage_add),
            initialKey = "",
            initialValue = "",
            keyEditable = true,
            onDismiss = { adding = false },
            onSave = { key, value ->
                onChange("set", area, key, value)
                adding = false
            }
        )
    }

    if (confirmClear) {
        ClintDialog(
            title = stringResource(R.string.devtools_storage_clear),
            onDismiss = { confirmClear = false },
            footer = {
                ClintDialogActionFooter(
                    onCancel = { confirmClear = false },
                    positiveLabel = stringResource(R.string.action_delete),
                    onPositive = {
                        onChange("clear", area, "", "")
                        confirmClear = false
                    }
                )
            }
        ) {
            Text(
                stringResource(R.string.devtools_storage_clear_confirm, areaLabel),
                color = colors.onSurface,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun areaLabel(area: StorageArea): String = stringResource(
    when (area) {
        StorageArea.COOKIES -> R.string.devtools_storage_cookies
        StorageArea.LOCAL -> R.string.devtools_storage_local
        StorageArea.SESSION -> R.string.devtools_storage_session
    }
)

@Composable
private fun StorageRow(entry: StorageEntry, onEdit: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(start = 12.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.key,
                color = colors.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                entry.value,
                color = colors.onSurface,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = colors.iconTint)
        }
    }
}

@Composable
internal fun KeyValueDialog(
    title: String,
    initialKey: String,
    initialValue: String,
    keyEditable: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val colors = LocalClintColors.current
    var key by remember { mutableStateOf(initialKey) }
    var value by remember { mutableStateOf(initialValue) }
    ClintDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            ClintDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.action_save),
                positiveEnabled = key.isNotBlank(),
                onPositive = { onSave(key.trim(), value) }
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (keyEditable) {
                ClintCompactTextField(
                    value = key,
                    onValueChange = { key = it },
                    placeholder = stringResource(R.string.devtools_storage_key),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(key, color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
            }
            ClintCompactTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = stringResource(R.string.devtools_storage_value),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StorageMessage(text: String) {
    Text(
        text,
        color = LocalClintColors.current.secondaryText,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
    )
}
