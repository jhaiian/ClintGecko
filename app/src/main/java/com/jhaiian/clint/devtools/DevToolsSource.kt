package com.jhaiian.clint.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintCompactTextField
import com.jhaiian.clint.ui.theme.LocalClintColors
import org.json.JSONTokener

object DevToolsSource {
    const val SCRIPT =
        "(function(){var d=document;var t=d.doctype?new XMLSerializer().serializeToString(d.doctype)+'\\n':'';return t+d.documentElement.outerHTML;})()"

    private const val MAX_LINE_CHARS = 400

    fun decode(raw: String?): String? {
        if (raw.isNullOrEmpty() || raw == "null") return null
        return runCatching { JSONTokener(raw).nextValue() }.getOrNull() as? String
    }

    fun toLines(text: String): List<String> {
        val lines = ArrayList<String>()
        text.lineSequence().forEach { line ->
            if (line.length <= MAX_LINE_CHARS) lines.add(line) else line.chunked(MAX_LINE_CHARS).forEach(lines::add)
        }
        return lines
    }
}

class SourceState {
    var text by mutableStateOf<String?>(null)
        private set
    var lines by mutableStateOf<List<String>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun begin() {
        loading = true
        failed = false
    }

    fun finish(raw: String?) {
        loading = false
        if (raw == null) {
            failed = true
            return
        }
        text = raw
        lines = DevToolsSource.toLines(raw)
    }
}

@Composable
internal fun SourcePane(state: SourceState, query: String, onQueryChange: (String) -> Unit, modifier: Modifier) {
    val colors = LocalClintColors.current
    val matches = remember(state.lines, query) {
        if (query.isEmpty()) emptyList() else state.lines.indices.filter { state.lines[it].contains(query, ignoreCase = true) }
    }
    var current by remember(matches) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(matches, current) {
        matches.getOrNull(current)?.let { listState.scrollToItem(it) }
    }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            ClintCompactTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = stringResource(R.string.devtools_source_search),
                modifier = Modifier.weight(1f)
            )
            if (query.isNotEmpty()) {
                Text(
                    if (matches.isEmpty()) stringResource(R.string.devtools_source_no_matches)
                    else stringResource(R.string.devtools_source_match_count, current + 1, matches.size),
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            IconButton(enabled = matches.isNotEmpty(), onClick = { current = (current - 1 + matches.size) % matches.size }) {
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.devtools_source_previous),
                    tint = if (matches.isNotEmpty()) colors.iconTint else colors.secondaryText
                )
            }
            IconButton(enabled = matches.isNotEmpty(), onClick = { current = (current + 1) % matches.size }) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.devtools_source_next),
                    tint = if (matches.isNotEmpty()) colors.iconTint else colors.secondaryText
                )
            }
        }
        when {
            state.failed && state.text == null -> SourceMessage(stringResource(R.string.devtools_source_failed))
            state.text == null -> SourceMessage(stringResource(R.string.devtools_source_loading))
            else -> {
                SelectionContainer(Modifier.weight(1f, fill = false)) {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.cardBackground)
                    ) {
                        itemsIndexed(state.lines) { index, line ->
                            val isCurrent = matches.getOrNull(current) == index
                            val isMatch = query.isNotEmpty() && index in matches
                            val rowBackground = when {
                                isCurrent -> lerp(colors.cardBackground, colors.primary, 0.28f)
                                isMatch -> lerp(colors.cardBackground, colors.primary, 0.10f)
                                else -> Color.Transparent
                            }
                            Text(
                                if (isMatch) highlight(line, query, colors.primary.copy(alpha = 0.4f)) else AnnotatedString(line),
                                color = colors.onSurface,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.fillMaxWidth().background(rowBackground).padding(horizontal = 10.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceMessage(text: String) {
    Text(
        text,
        color = LocalClintColors.current.secondaryText,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
    )
}

private fun highlight(line: String, query: String, color: Color): AnnotatedString = buildAnnotatedString {
    append(line)
    var from = 0
    while (true) {
        val at = line.indexOf(query, from, ignoreCase = true)
        if (at < 0) break
        addStyle(SpanStyle(background = color), at, at + query.length)
        from = at + query.length
    }
}
