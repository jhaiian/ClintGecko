package com.jhaiian.clint.devtools

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import com.jhaiian.clint.downloads.FilterChipPill
import com.jhaiian.clint.ui.ClintCompactTextField
import com.jhaiian.clint.ui.ClintDialogButton
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.theme.LocalClintColors

private val StatusLineVersion = Regex("^HTTP/\\S+\\s+")

internal enum class NetworkFilter(@StringRes val labelRes: Int, private val types: Set<String>) {
    ALL(R.string.devtools_filter_all, emptySet()),
    XHR(R.string.devtools_filter_xhr, setOf("xhr", "beacon", "ping", "websocket")),
    SCRIPT(R.string.devtools_filter_js, setOf("script")),
    STYLE(R.string.devtools_filter_css, setOf("stylesheet")),
    IMAGE(R.string.devtools_filter_img, setOf("image")),
    DOCUMENT(R.string.devtools_filter_doc, setOf("document", "frame")),
    FONT(R.string.devtools_filter_font, setOf("font")),
    MEDIA(R.string.devtools_filter_media, setOf("media")),
    OTHER(R.string.devtools_filter_other, emptySet());

    fun matches(type: String): Boolean = when (this) {
        ALL -> true
        OTHER -> entries.none { it != ALL && it != OTHER && type in it.types }
        else -> type in types
    }
}

@Composable
internal fun NetworkList(
    session: DevToolsSession,
    query: String,
    onQueryChange: (String) -> Unit,
    filter: NetworkFilter,
    onFilterChange: (NetworkFilter) -> Unit,
    onSelect: (NetworkEntry) -> Unit,
    modifier: Modifier
) {
    val colors = LocalClintColors.current
    val all = session.network
    val entries = all.filter { it.matches(query, filter) }
    val listState = rememberLazyListState()

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) listState.scrollToItem(entries.size - 1)
    }

    if (all.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = modifier.fillMaxWidth().padding(vertical = 24.dp)
        ) {
            Text(
                stringResource(R.string.devtools_network_empty_title),
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.devtools_network_empty_message),
                color = colors.secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(modifier) {
        ClintCompactTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(R.string.devtools_filter_hint),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp)
        ) {
            NetworkFilter.entries.forEach { candidate ->
                FilterChipPill(stringResource(candidate.labelRes), null, null, filter == candidate) { onFilterChange(candidate) }
            }
        }
        if (entries.isEmpty()) {
            Text(
                stringResource(R.string.devtools_network_no_matches),
                color = colors.secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardBackground)
            ) {
                items(entries, key = { it.id }) { entry -> NetworkRow(entry) { onSelect(entry) } }
            }
        }
    }
}

private fun NetworkEntry.matches(query: String, filter: NetworkFilter): Boolean =
    filter.matches(type) && (query.isBlank() || url.contains(query.trim(), ignoreCase = true) || method.equals(query.trim(), ignoreCase = true))

@Composable
private fun NetworkRow(entry: NetworkEntry, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    val background = if (entry.failed || entry.status >= 400) colors.colorErrorContainer else Color.Transparent
    val textColor = if (entry.failed || entry.status >= 400) colors.colorOnErrorContainer else colors.onSurface
    val detailColor = if (entry.failed || entry.status >= 400) colors.colorOnErrorContainer else colors.secondaryText
    Column(
        Modifier
            .fillMaxWidth()
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            "${entry.method} ${displayPath(entry.url)}",
            color = textColor,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            networkSummary(entry),
            color = detailColor,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun NetworkDetail(entry: NetworkEntry, body: String?, onViewBody: () -> Unit, modifier: Modifier) {
    val colors = LocalClintColors.current
    SelectionContainer(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.cardBackground)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DetailSection(stringResource(R.string.devtools_detail_general)) {
                DetailField(stringResource(R.string.devtools_detail_url), entry.url)
                DetailField(stringResource(R.string.devtools_detail_method), entry.method)
                DetailField(stringResource(R.string.devtools_detail_status), statusLabel(entry))
                DetailField(stringResource(R.string.devtools_detail_type), entry.type)
                DetailField(stringResource(R.string.devtools_detail_size), sizeLabel(entry))
                DetailField(stringResource(R.string.devtools_detail_time), durationLabel(entry.durationMs))
                if (entry.fromCache) DetailField(stringResource(R.string.devtools_detail_cache), stringResource(R.string.devtools_from_cache))
            }
            DetailSection(stringResource(R.string.devtools_detail_body)) {
                BodyView(body, onViewBody)
            }
            DetailSection(stringResource(R.string.devtools_detail_request_headers)) {
                HeaderList(entry.requestHeaders)
            }
            DetailSection(stringResource(R.string.devtools_detail_response_headers)) {
                HeaderList(entry.responseHeaders)
            }
        }
    }
}

@Composable
private fun BodyView(body: String?, onView: () -> Unit) {
    val colors = LocalClintColors.current
    if (body == null) {
        Text(stringResource(R.string.devtools_body_none), color = colors.secondaryText, fontSize = 12.sp)
        return
    }
    val context = LocalContext.current
    Text(
        Formatter.formatShortFileSize(context, body.toByteArray().size.toLong()),
        color = colors.secondaryText,
        fontSize = 12.sp
    )
    ClintDialogButton(stringResource(R.string.devtools_body_view), onClick = onView)
}

internal fun prettyBody(text: String): String {
    val trimmed = text.trimStart()
    return runCatching {
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(2).replace("\\/", "/")
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(2).replace("\\/", "/")
            else -> text
        }
    }.getOrDefault(text)
}

internal fun networkCurl(entry: NetworkEntry): String = buildString {
    append("curl ").append(shellQuote(entry.url))
    if (entry.method != "GET") append(" -X ").append(shellQuote(entry.method))
    entry.requestHeaders
        .filterNot { it.first.equals("host", ignoreCase = true) || it.first.equals("content-length", ignoreCase = true) }
        .forEach { append(" \\\n  -H ").append(shellQuote("${it.first}: ${it.second}")) }
}

private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    val colors = LocalClintColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    val colors = LocalClintColors.current
    Column {
        Text(label, color = colors.secondaryText, fontSize = 11.sp)
        Text(value, color = colors.onSurface, fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun HeaderList(headers: List<Pair<String, String>>) {
    val colors = LocalClintColors.current
    if (headers.isEmpty()) {
        Text(stringResource(R.string.devtools_no_headers), color = colors.secondaryText, fontSize = 12.sp)
        return
    }
    headers.forEach { (name, value) ->
        Text(
            "$name: $value",
            color = colors.onSurface,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
internal fun networkRequestText(entry: NetworkEntry): String {
    val requestHeaders = stringResource(R.string.devtools_detail_request_headers)
    val responseHeaders = stringResource(R.string.devtools_detail_response_headers)
    val status = statusLabel(entry)
    return buildString {
        appendLine("${entry.method} ${entry.url}")
        appendLine(status)
        appendLine()
        appendLine(requestHeaders)
        entry.requestHeaders.forEach { appendLine("${it.first}: ${it.second}") }
        appendLine()
        appendLine(responseHeaders)
        entry.responseHeaders.forEach { appendLine("${it.first}: ${it.second}") }
    }.trimEnd()
}

@Composable
private fun networkSummary(entry: NetworkEntry): String {
    val parts = ArrayList<String>(4)
    parts.add(statusLabel(entry))
    parts.add(entry.type)
    sizeLabelOrNull(entry)?.let(parts::add)
    parts.add(durationLabel(entry.durationMs))
    return parts.joinToString(" · ")
}

@Composable
private fun statusLabel(entry: NetworkEntry): String = when {
    entry.failed -> stringResource(R.string.devtools_status_failed, entry.error)
    entry.statusText.isNotEmpty() -> entry.statusText.replace(StatusLineVersion, "")
    entry.status > 0 -> entry.status.toString()
    else -> stringResource(R.string.devtools_size_unknown)
}

@Composable
private fun sizeLabelOrNull(entry: NetworkEntry): String? =
    if (entry.sizeBytes >= 0) Formatter.formatShortFileSize(LocalContext.current, entry.sizeBytes) else null

@Composable
private fun sizeLabel(entry: NetworkEntry): String = sizeLabelOrNull(entry) ?: stringResource(R.string.devtools_size_unknown)

@Composable
private fun durationLabel(ms: Long): String =
    if (ms < 1000) stringResource(R.string.devtools_duration_ms, ms) else stringResource(R.string.devtools_duration_s, ms / 1000.0)

private fun displayPath(url: String): String {
    val schemeEnd = url.indexOf("://")
    return if (schemeEnd >= 0) url.substring(schemeEnd + 3) else url
}
