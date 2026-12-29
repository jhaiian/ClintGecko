package com.jhaiian.clint.devtools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.FilterChipPill
import com.jhaiian.clint.ui.ClintBottomSheet
import com.jhaiian.clint.ui.ClintCheckbox
import com.jhaiian.clint.ui.ClintCompactTextField
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintSheetWindowInsets
import com.jhaiian.clint.ui.glass.GlassPanel
import com.jhaiian.clint.ui.glass.GlassSurface
import com.jhaiian.clint.ui.glass.ProvideWindowGlass
import com.jhaiian.clint.ui.rememberClintSheetState
import com.jhaiian.clint.ui.rememberSheetFlingConnection
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.copyToClipboard

internal class DevToolsRequest(
    val session: DevToolsSession,
    val preserveLog: Boolean,
    val onPreserveLogChange: (Boolean) -> Unit,
    val onRun: (String) -> Unit,
    val onLoadSource: ((String?) -> Unit) -> Unit,
    val onStorage: (String, (String?) -> Unit) -> Unit,
    val onDom: (String, (String?) -> Unit) -> Unit,
    val initialPick: List<Int>?,
    val onPick: () -> Unit
)

internal class DevToolsPick(val onCancel: () -> Unit)

private val DevToolsMaxWidth = 720.dp

private enum class DevToolsTab { CONSOLE, NETWORK, ELEMENTS, SOURCE, STORAGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DevToolsSheet(request: DevToolsRequest, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val sheetState = rememberClintSheetState()
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)
    var preserveLog by remember { mutableStateOf(request.preserveLog) }
    var input by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(if (request.initialPick != null) DevToolsTab.ELEMENTS else DevToolsTab.CONSOLE) }
    var bodyOpen by remember { mutableStateOf(false) }
    var bodyQuery by remember { mutableStateOf("") }
    var pendingPick by remember { mutableStateOf(request.initialPick) }
    var selected by remember { mutableStateOf<NetworkEntry?>(null) }
    val context = LocalContext.current
    val session = request.session
    val consoleCopiedMessage = stringResource(R.string.devtools_copied)
    val consoleLabel = stringResource(R.string.devtools_console_title)
    val requestCopiedMessage = stringResource(R.string.devtools_request_copied)
    val requestLabel = stringResource(R.string.devtools_detail_title)
    val source = remember { SourceState() }
    var sourceQuery by remember { mutableStateOf("") }
    val sourceCopiedMessage = stringResource(R.string.devtools_source_copied)
    val sourceLabel = stringResource(R.string.devtools_source_title)
    val loadSource = {
        source.begin()
        request.onLoadSource { source.finish(DevToolsSource.decode(it)) }
    }
    val storage = remember { StorageState() }
    val elements = remember { ElementsState(request.onDom) }
    val elementDetail = elements.detail
    val runStorage = { payload: String ->
        storage.begin()
        request.onStorage(payload) { storage.finish(it) }
    }
    var networkQuery by remember { mutableStateOf("") }
    var networkFilter by remember { mutableStateOf(NetworkFilter.ALL) }
    val bodyLabel = stringResource(R.string.devtools_detail_body)
    val bodyCopiedMessage = stringResource(R.string.devtools_body_copied)
    val curlCopiedMessage = stringResource(R.string.devtools_curl_copied)
    val curlLabel = stringResource(R.string.devtools_copy_curl)
    val detail = selected
    val detailText = detail?.let { networkRequestText(it) }
    val togglePreserveLog = {
        preserveLog = !preserveLog
        request.onPreserveLogChange(preserveLog)
    }

    BackHandler(enabled = detail != null) {
        selected = null
        bodyOpen = false
    }
    BackHandler(enabled = bodyOpen) { bodyOpen = false }
    BackHandler(enabled = elementDetail != null) { elements.closeDetail() }

    LaunchedEffect(tab) {
        if (tab == DevToolsTab.SOURCE && source.text == null && !source.loading) loadSource()
        if (tab == DevToolsTab.ELEMENTS && !elements.loading) {
            val pick = pendingPick
            pendingPick = null
            elements.reload { pick?.let { elements.reveal(it) } }
        }
        if (tab == DevToolsTab.STORAGE && storage.data.isEmpty() && !storage.loading) {
            runStorage(DevToolsStorage.request("list", StorageArea.COOKIES))
        }
    }

    ClintBottomSheet(
        onDismiss = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { ClintSheetWindowInsets }
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = DevToolsMaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .nestedScroll(rememberSheetFlingConnection(sheetState, consumeFling = false))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                val detailBody = detail?.let { session.bodyFor(it) }
                if (detail != null && detailBody != null && bodyOpen) {
                    val pretty = remember(detailBody) { prettyBody(detailBody) }
                    val bodyState = remember(pretty) { SourceState().apply { begin(); finish(pretty) } }
                    DevToolsBodyHeader(
                        onBack = { bodyOpen = false },
                        onCopy = { context.copyToClipboard(bodyLabel, pretty, bodyCopiedMessage) }
                    )
                    SourcePane(
                        state = bodyState,
                        query = bodyQuery,
                        onQueryChange = { bodyQuery = it },
                        modifier = Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp)
                    )
                } else if (detail != null && detailText != null) {
                    DevToolsDetailHeader(
                        onBack = { selected = null },
                        onCopy = { context.copyToClipboard(requestLabel, detailText, requestCopiedMessage) },
                        onCopyCurl = { context.copyToClipboard(curlLabel, networkCurl(detail), curlCopiedMessage) }
                    )
                    NetworkDetail(detail, detailBody, { bodyOpen = true }, Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp))
                } else if (elementDetail != null) {
                    ElementDetailScreen(elements, elementDetail, Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp))
                } else {
                    DevToolsHeader(
                        title = stringResource(
                            when (tab) {
                                DevToolsTab.CONSOLE -> R.string.devtools_console_title
                                DevToolsTab.NETWORK -> R.string.devtools_network_title
                                DevToolsTab.SOURCE -> R.string.devtools_source_title
                                DevToolsTab.STORAGE -> R.string.devtools_storage_title
                                DevToolsTab.ELEMENTS -> R.string.devtools_elements_title
                            }
                        ),
                        copyLabel = when (tab) {
                            DevToolsTab.CONSOLE -> stringResource(R.string.devtools_copy_all)
                            DevToolsTab.NETWORK, DevToolsTab.STORAGE, DevToolsTab.ELEMENTS -> null
                            DevToolsTab.SOURCE -> stringResource(R.string.devtools_source_copy)
                        },
                        pickLabel = if (tab == DevToolsTab.ELEMENTS) stringResource(R.string.devtools_pick_element) else null,
                        onPick = request.onPick,
                        actionIcon = if (tab == DevToolsTab.SOURCE || tab == DevToolsTab.STORAGE || tab == DevToolsTab.ELEMENTS) Icons.Filled.Refresh else Icons.Filled.DeleteSweep,
                        actionLabel = stringResource(
                            when (tab) {
                                DevToolsTab.CONSOLE -> R.string.devtools_clear
                                DevToolsTab.NETWORK -> R.string.devtools_clear_requests
                                DevToolsTab.SOURCE -> R.string.devtools_source_refresh
                                DevToolsTab.STORAGE -> R.string.devtools_storage_refresh
                                DevToolsTab.ELEMENTS -> R.string.devtools_elements_refresh
                            }
                        ),
                        onCopy = {
                            if (tab == DevToolsTab.SOURCE) {
                                source.text?.let { context.copyToClipboard(sourceLabel, it, sourceCopiedMessage) }
                            } else {
                                context.copyToClipboard(consoleLabel, session.console.joinToString("\n") { it.message }, consoleCopiedMessage)
                            }
                        },
                        onAction = {
                            when (tab) {
                                DevToolsTab.CONSOLE -> session.clearConsole()
                                DevToolsTab.NETWORK -> session.clearNetwork()
                                DevToolsTab.SOURCE -> loadSource()
                                DevToolsTab.STORAGE -> runStorage(DevToolsStorage.request("list", StorageArea.COOKIES))
                                DevToolsTab.ELEMENTS -> elements.reload()
                            }
                        }
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
                    ) {
                        FilterChipPill(stringResource(R.string.devtools_console_title), session.console.size, null, tab == DevToolsTab.CONSOLE) {
                            tab = DevToolsTab.CONSOLE
                        }
                        FilterChipPill(stringResource(R.string.devtools_network_title), session.network.size, null, tab == DevToolsTab.NETWORK) {
                            tab = DevToolsTab.NETWORK
                        }
                        FilterChipPill(stringResource(R.string.devtools_elements_title), null, null, tab == DevToolsTab.ELEMENTS) {
                            tab = DevToolsTab.ELEMENTS
                        }
                        FilterChipPill(stringResource(R.string.devtools_source_title), null, null, tab == DevToolsTab.SOURCE) {
                            tab = DevToolsTab.SOURCE
                        }
                        FilterChipPill(stringResource(R.string.devtools_storage_title), null, null, tab == DevToolsTab.STORAGE) {
                            tab = DevToolsTab.STORAGE
                        }
                    }
                    if (tab == DevToolsTab.CONSOLE || tab == DevToolsTab.NETWORK) Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = togglePreserveLog)
                    ) {
                        ClintCheckbox(checked = preserveLog, onCheckedChange = { togglePreserveLog() })
                        Text(
                            stringResource(R.string.devtools_preserve_log),
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    if (tab == DevToolsTab.ELEMENTS) {
                        ElementsPane(
                            state = elements,
                            onSelect = { elements.select(it) },
                            modifier = Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp)
                        )
                    } else if (tab == DevToolsTab.STORAGE) {
                        StoragePane(
                            state = storage,
                            onChange = { op, area, key, value -> runStorage(DevToolsStorage.request(op, area, key, value)) },
                            modifier = Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp)
                        )
                    } else if (tab == DevToolsTab.SOURCE) {
                        SourcePane(
                            state = source,
                            query = sourceQuery,
                            onQueryChange = { sourceQuery = it },
                            modifier = Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp)
                        )
                    } else if (tab == DevToolsTab.CONSOLE) {
                        ConsoleList(session, Modifier.weight(1f, fill = false).heightIn(min = 160.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)
                        ) {
                            ClintCompactTextField(
                                value = input,
                                onValueChange = { input = it },
                                placeholder = stringResource(R.string.devtools_input_placeholder),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = input.isNotBlank(),
                                onClick = {
                                    request.onRun(input)
                                    input = ""
                                }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.devtools_run),
                                    tint = if (input.isNotBlank()) colors.primary else colors.secondaryText
                                )
                            }
                        }
                    } else {
                        NetworkList(
                            session = session,
                            query = networkQuery,
                            onQueryChange = { networkQuery = it },
                            filter = networkFilter,
                            onFilterChange = { networkFilter = it },
                            onSelect = { selected = it },
                            modifier = Modifier.weight(1f, fill = false).heightIn(min = 160.dp).padding(bottom = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DevToolsHeader(
    title: String,
    copyLabel: String?,
    pickLabel: String?,
    onPick: () -> Unit,
    actionIcon: ImageVector,
    actionLabel: String,
    onCopy: () -> Unit,
    onAction: () -> Unit
) {
    val colors = LocalClintColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (pickLabel != null) {
            IconButton(onClick = onPick) {
                Icon(Icons.Filled.TouchApp, contentDescription = pickLabel, tint = colors.iconTint)
            }
        }
        if (copyLabel != null) {
            IconButton(onClick = onCopy) {
                Icon(Icons.Filled.ContentCopy, contentDescription = copyLabel, tint = colors.iconTint)
            }
        }
        IconButton(onClick = onAction) {
            Icon(actionIcon, contentDescription = actionLabel, tint = colors.iconTint)
        }
    }
}

@Composable
private fun DevToolsBodyHeader(onBack: () -> Unit, onCopy: () -> Unit) {
    val colors = LocalClintColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.iconTint)
        }
        Text(
            stringResource(R.string.devtools_detail_body),
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCopy) {
            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.action_copy), tint = colors.iconTint)
        }
    }
}

@Composable
private fun DevToolsDetailHeader(onBack: () -> Unit, onCopy: () -> Unit, onCopyCurl: () -> Unit) {
    val colors = LocalClintColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.iconTint)
        }
        Text(
            stringResource(R.string.devtools_detail_title),
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCopyCurl) {
            Icon(Icons.Filled.Terminal, contentDescription = stringResource(R.string.devtools_copy_curl), tint = colors.iconTint)
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.devtools_copy_request), tint = colors.iconTint)
        }
    }
}

@Composable
private fun ConsoleList(session: DevToolsSession, modifier: Modifier) {
    val colors = LocalClintColors.current
    val entries = session.console
    val listState = rememberLazyListState()

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) listState.scrollToItem(entries.size - 1)
    }

    if (entries.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = modifier.fillMaxWidth().padding(vertical = 24.dp)
        ) {
            Text(
                stringResource(R.string.devtools_empty_title),
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.devtools_empty_message),
                color = colors.secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    SelectionContainer(modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.cardBackground)
        ) {
            items(entries, key = { it.id }) { entry -> ConsoleRow(entry) }
        }
    }
}

@Composable
private fun ConsoleRow(entry: ConsoleEntry) {
    val colors = LocalClintColors.current
    val background = when (entry.level) {
        ConsoleLevel.ERROR -> colors.colorErrorContainer
        ConsoleLevel.WARN -> lerp(colors.cardBackground, colors.primary, 0.14f)
        else -> Color.Transparent
    }
    val textColor = when (entry.level) {
        ConsoleLevel.ERROR -> colors.colorOnErrorContainer
        ConsoleLevel.DEBUG, ConsoleLevel.INPUT -> colors.secondaryText
        else -> colors.onSurface
    }
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        val icon = entry.level.icon()
        Box(Modifier.size(18.dp).padding(top = 2.dp)) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = stringResource(entry.level.labelRes()),
                    tint = if (entry.level == ConsoleLevel.ERROR) colors.colorError else textColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(
                entry.message,
                color = textColor,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontFamily = FontFamily.Monospace
            )
            if (entry.source.isNotEmpty()) {
                Text(
                    if (entry.line > 0) "${entry.source}:${entry.line}" else entry.source,
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun ConsoleLevel.icon(): ImageVector? = when (this) {
    ConsoleLevel.ERROR -> Icons.Filled.Error
    ConsoleLevel.WARN -> Icons.Filled.Warning
    ConsoleLevel.INFO -> Icons.Filled.Info
    ConsoleLevel.DEBUG -> Icons.Filled.BugReport
    ConsoleLevel.INPUT -> Icons.AutoMirrored.Filled.KeyboardArrowRight
    ConsoleLevel.RESULT -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
    ConsoleLevel.LOG -> null
}

private fun ConsoleLevel.labelRes(): Int = when (this) {
    ConsoleLevel.ERROR -> R.string.devtools_level_error
    ConsoleLevel.WARN -> R.string.devtools_level_warning
    ConsoleLevel.INFO -> R.string.devtools_level_info
    ConsoleLevel.DEBUG -> R.string.devtools_level_debug
    ConsoleLevel.INPUT -> R.string.devtools_level_input
    ConsoleLevel.RESULT -> R.string.devtools_level_result
    ConsoleLevel.LOG -> R.string.devtools_level_log
}

@Composable
internal fun DevToolsPickBanner(pick: DevToolsPick) {
    val colors = LocalClintColors.current
    BackHandler(onBack = pick.onCancel)
    ProvideWindowGlass {
        Popup(alignment = Alignment.TopCenter, properties = PopupProperties(focusable = false)) {
            GlassPanel(
                surface = GlassSurface.DIALOGS,
                shape = RoundedCornerShape(16.dp),
                color = colors.popupBackground,
                castShadow = false,
                modifier = Modifier
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = DevToolsMaxWidth)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 16.dp, end = 4.dp)
                ) {
                    Text(
                        stringResource(R.string.devtools_pick_hint),
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp)
                    )
                    ClintDialogButton(stringResource(R.string.action_cancel), onClick = pick.onCancel)
                }
            }
        }
    }
}
