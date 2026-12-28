package com.jhaiian.clint.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintCompactTextField
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogActionFooter
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.copyToClipboard
import org.json.JSONArray
import org.json.JSONObject

internal class DomNode(
    val path: List<Int>,
    val tag: String,
    val id: String,
    val classes: String,
    val childCount: Int,
    val text: String
) {
    val key: String = domKey(path)
}

internal fun domKey(path: List<Int>): String = (listOf("r") + path).joinToString(".")

internal class DomDetail(
    val node: DomNode,
    val attributes: List<Pair<String, String>>,
    val text: String,
    val html: String,
    val styles: List<Pair<String, String>>,
    val width: Int,
    val height: Int
)

internal class DomRow(val node: DomNode, val depth: Int, val open: Boolean)

internal object DevToolsDom {
    fun request(op: String, path: List<Int>, name: String = "", value: String = ""): String =
        JSONObject()
            .put("op", op)
            .put("path", JSONArray(path))
            .put("name", name)
            .put("value", value)
            .toString()
            .replace(" ", "\\u2028")
            .replace(" ", "\\u2029")

    private fun json(raw: String?): JSONObject? {
        val text = DevToolsSource.decode(raw) ?: return null
        val parsed = runCatching { JSONObject(text) }.getOrNull() ?: return null
        return if (parsed.has("missing")) null else parsed
    }

    private fun node(json: JSONObject?): DomNode? {
        json ?: return null
        val path = json.optJSONArray("p") ?: return null
        return DomNode(
            path = List(path.length()) { path.optInt(it) },
            tag = json.optString("t"),
            id = json.optString("i"),
            classes = json.optString("c"),
            childCount = json.optInt("n"),
            text = json.optString("x")
        )
    }

    private fun pairs(array: JSONArray?): List<Pair<String, String>> {
        if (array == null) return emptyList()
        return List(array.length()) { index ->
            val pair = array.optJSONArray(index)
            pair?.optString(0).orEmpty() to pair?.optString(1).orEmpty()
        }
    }

    fun parseChildren(raw: String?): Pair<DomNode, List<DomNode>>? {
        val json = json(raw) ?: return null
        val parent = node(json.optJSONObject("s")) ?: return null
        val kids = json.optJSONArray("k") ?: JSONArray()
        return parent to List(kids.length()) { node(kids.optJSONObject(it)) }.filterNotNull()
    }

    fun parseDetail(raw: String?): DomDetail? {
        val json = json(raw) ?: return null
        val node = node(json.optJSONObject("s")) ?: return null
        return DomDetail(
            node = node,
            attributes = pairs(json.optJSONArray("a")),
            text = json.optString("x"),
            html = json.optString("h"),
            styles = pairs(json.optJSONArray("st")),
            width = json.optInt("w"),
            height = json.optInt("ht")
        )
    }
}

internal class ElementsState(private val query: (String, (String?) -> Unit) -> Unit) {
    var root by mutableStateOf<DomNode?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var detail by mutableStateOf<DomDetail?>(null)
        private set
    private val children = mutableStateMapOf<String, List<DomNode>>()
    private val expanded = mutableStateSetOf<String>()

    fun reload(then: (() -> Unit)? = null) {
        loading = true
        query(DevToolsDom.request("children", emptyList())) { raw ->
            loading = false
            val parsed = DevToolsDom.parseChildren(raw)
            failed = parsed == null
            if (parsed != null) {
                children.clear()
                expanded.clear()
                root = parsed.first
                children[parsed.first.key] = parsed.second
                expanded.add(parsed.first.key)
                then?.invoke()
            }
        }
    }

    fun reveal(path: List<Int>) {
        for (depth in path.indices) {
            val prefix = path.take(depth)
            expanded.add(domKey(prefix))
            loadChildren(prefix)
        }
        runDetail("highlight", path)
    }

    fun rows(): List<DomRow> {
        val top = root ?: return emptyList()
        val out = ArrayList<DomRow>()
        fun walk(node: DomNode, depth: Int) {
            val open = node.key in expanded
            out.add(DomRow(node, depth, open))
            if (open) children[node.key]?.forEach { walk(it, depth + 1) }
        }
        walk(top, 0)
        return out
    }

    fun toggle(node: DomNode) {
        if (node.childCount == 0) return
        if (node.key in expanded) {
            expanded.remove(node.key)
            return
        }
        expanded.add(node.key)
        if (children[node.key] == null) loadChildren(node.path)
    }

    private fun loadChildren(path: List<Int>) {
        query(DevToolsDom.request("children", path)) { raw ->
            DevToolsDom.parseChildren(raw)?.let { (parent, kids) ->
                children[parent.key] = kids
                replace(parent)
            }
        }
    }

    private fun replace(node: DomNode) {
        if (node.path.isEmpty()) {
            root = node
            return
        }
        val parentKey = domKey(node.path.dropLast(1))
        children[parentKey]?.let { list -> children[parentKey] = list.map { if (it.key == node.key) node else it } }
    }

    fun select(node: DomNode) {
        runDetail("highlight", node.path)
    }

    fun closeDetail() {
        detail = null
        query(DevToolsDom.request("unhighlight", emptyList())) {}
    }

    fun setAttribute(name: String, value: String) {
        detail?.let { runDetail("setAttr", it.node.path, name, value) }
    }

    fun removeAttribute(name: String) {
        detail?.let { runDetail("removeAttr", it.node.path, name) }
    }

    fun setText(value: String) {
        detail?.let { runDetail("setText", it.node.path, value = value) }
    }

    fun removeElement() {
        val current = detail ?: return
        val parentPath = current.node.path.dropLast(1)
        detail = null
        query(DevToolsDom.request("remove", current.node.path)) {
            val parentKey = domKey(parentPath)
            children.keys.filter { it.startsWith("$parentKey.") }.forEach { children.remove(it) }
            expanded.removeAll { it.startsWith("$parentKey.") }
            loadChildren(parentPath)
        }
    }

    private fun runDetail(op: String, path: List<Int>, name: String = "", value: String = "") {
        query(DevToolsDom.request(op, path, name, value)) { raw ->
            val parsed = DevToolsDom.parseDetail(raw)
            if (parsed != null) {
                detail = parsed
                replace(parsed.node)
            } else {
                detail = null
                reload()
            }
        }
    }
}

@Composable
internal fun ElementsPane(state: ElementsState, onSelect: (DomNode) -> Unit, modifier: Modifier) {
    val colors = LocalClintColors.current
    val root = state.root
    if (root == null) {
        Text(
            stringResource(if (state.failed) R.string.devtools_elements_failed else R.string.devtools_elements_loading),
            color = colors.secondaryText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = modifier.fillMaxWidth().padding(vertical = 32.dp)
        )
        return
    }
    val rows = state.rows()
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardBackground)
    ) {
        items(rows, key = { it.node.key }) { row ->
            DomRowView(row, onToggle = { state.toggle(row.node) }, onSelect = { onSelect(row.node) })
        }
    }
}

@Composable
private fun DomRowView(row: DomRow, onToggle: () -> Unit, onSelect: () -> Unit) {
    val colors = LocalClintColors.current
    val node = row.node
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(start = (4 + row.depth * 12).dp, end = 8.dp)
    ) {
        Box(
            Modifier.size(32.dp).clickable(enabled = node.childCount > 0, onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            if (node.childCount > 0) {
                Icon(
                    if (row.open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(if (row.open) R.string.devtools_elements_collapse else R.string.devtools_elements_expand),
                    tint = colors.iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            nodeLabel(node, colors.primary, colors.secondaryText),
            color = colors.onSurface,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 7.dp)
        )
    }
}

private fun nodeLabel(node: DomNode, tagColor: androidx.compose.ui.graphics.Color, attrColor: androidx.compose.ui.graphics.Color): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(color = tagColor)) { append("<${node.tag}") }
        if (node.id.isNotEmpty()) withStyle(SpanStyle(color = attrColor)) { append(" id=\"${node.id}\"") }
        if (node.classes.isNotBlank()) withStyle(SpanStyle(color = attrColor)) { append(" class=\"${node.classes.trim()}\"") }
        withStyle(SpanStyle(color = tagColor)) { append(">") }
        if (node.text.isNotEmpty()) append(" ${node.text}")
    }

@Composable
internal fun ColumnScope.ElementDetailScreen(state: ElementsState, detail: DomDetail, modifier: Modifier) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val copyLabel = stringResource(R.string.devtools_elements_copy_html)
    val copiedMessage = stringResource(R.string.devtools_elements_html_copied)
    var editingAttribute by remember { mutableStateOf<Pair<String, String>?>(null) }
    var addingAttribute by remember { mutableStateOf(false) }
    var editingText by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val canDelete = detail.node.path.isNotEmpty()

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = { state.closeDetail() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.iconTint)
        }
        Text(
            "<${detail.node.tag}>",
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { context.copyToClipboard(copyLabel, detail.html, copiedMessage) }) {
            Icon(Icons.Filled.ContentCopy, contentDescription = copyLabel, tint = colors.iconTint)
        }
        if (canDelete) {
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.devtools_elements_delete), tint = colors.iconTint)
            }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardBackground)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(stringResource(R.string.devtools_elements_attributes))
            if (detail.attributes.isEmpty()) {
                Text(stringResource(R.string.devtools_elements_no_attributes), color = colors.secondaryText, fontSize = 12.sp)
            }
            detail.attributes.forEach { attribute ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { editingAttribute = attribute }
                ) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)) { append(attribute.first) }
                            append("=\"${attribute.second}\"")
                        },
                        color = colors.onSurface,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp)
                    )
                    IconButton(onClick = { state.removeAttribute(attribute.first) }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = colors.iconTint)
                    }
                }
            }
            ClintDialogButton(stringResource(R.string.devtools_elements_add_attribute)) { addingAttribute = true }
        }

        if (detail.node.childCount == 0 || detail.text.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.devtools_elements_text), Modifier.weight(1f))
                    IconButton(onClick = { editingText = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.devtools_elements_edit_text), tint = colors.iconTint)
                    }
                }
                Text(
                    detail.text.ifEmpty { " " },
                    color = colors.onSurface,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(stringResource(R.string.devtools_elements_size))
            Text(
                stringResource(R.string.devtools_elements_size_value, detail.width, detail.height),
                color = colors.onSurface,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionTitle(stringResource(R.string.devtools_elements_styles))
            detail.styles.forEach { (name, value) ->
                Row {
                    Text(name, color = colors.secondaryText, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(120.dp))
                    Text(value, color = colors.onSurface, fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    editingAttribute?.let { attribute ->
        KeyValueDialog(
            title = stringResource(R.string.devtools_elements_edit_attribute),
            initialKey = attribute.first,
            initialValue = attribute.second,
            keyEditable = false,
            onDismiss = { editingAttribute = null },
            onSave = { name, value ->
                state.setAttribute(name, value)
                editingAttribute = null
            }
        )
    }

    if (addingAttribute) {
        KeyValueDialog(
            title = stringResource(R.string.devtools_elements_add_attribute),
            initialKey = "",
            initialValue = "",
            keyEditable = true,
            onDismiss = { addingAttribute = false },
            onSave = { name, value ->
                state.setAttribute(name, value)
                addingAttribute = false
            }
        )
    }

    if (editingText) {
        var text by remember { mutableStateOf(detail.text) }
        ClintDialog(
            title = stringResource(R.string.devtools_elements_edit_text),
            onDismiss = { editingText = false },
            footer = {
                ClintDialogActionFooter(
                    onCancel = { editingText = false },
                    positiveLabel = stringResource(R.string.action_save),
                    onPositive = {
                        state.setText(text)
                        editingText = false
                    }
                )
            }
        ) {
            ClintCompactTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
        }
    }

    if (confirmDelete) {
        ClintDialog(
            title = stringResource(R.string.devtools_elements_delete),
            onDismiss = { confirmDelete = false },
            footer = {
                ClintDialogActionFooter(
                    onCancel = { confirmDelete = false },
                    positiveLabel = stringResource(R.string.action_delete),
                    onPositive = {
                        state.removeElement()
                        confirmDelete = false
                    }
                )
            }
        ) {
            Text(
                stringResource(R.string.devtools_elements_delete_confirm),
                color = colors.onSurface,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = LocalClintColors.current.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = modifier)
}
