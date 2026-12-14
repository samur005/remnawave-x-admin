package com.samur005.rwxadmin.ui.common

import com.samur005.rwxadmin.ui.theme.FiraMono

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samur005.rwxadmin.net.PrettyJson
import kotlinx.serialization.json.*

private data class JRow(val path: String, val depth: Int, val key: String, val el: JsonElement, val container: Boolean, val size: Int)

private fun flatten(el: JsonElement, path: String, depth: Int, key: String, expanded: Set<String>, out: MutableList<JRow>) {
    when (el) {
        is JsonObject -> {
            out += JRow(path, depth, key, el, true, el.size)
            if (path in expanded) el.forEach { (k, v) -> flatten(v, "$path/$k", depth + 1, k, expanded, out) }
        }
        is JsonArray -> {
            out += JRow(path, depth, key, el, true, el.size)
            if (path in expanded) el.forEachIndexed { i, v -> flatten(v, "$path/$i", depth + 1, "[$i]", expanded, out) }
        }
        else -> out += JRow(path, depth, key, el, false, 0)
    }
}

/** Collapsible JSON tree. Long press copies a value / subtree. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JsonView(root: JsonElement, modifier: Modifier = Modifier, rootLabel: String = "ответ", lazy: Boolean = true) {
    val ctx = LocalContext.current
    var expanded by remember(root) { mutableStateOf(setOf("$")) }
    val rows = remember(root, expanded) { mutableListOf<JRow>().also { flatten(root, "$", 0, rootLabel, expanded, it) } }
    val rowUi: @Composable (JRow) -> Unit = { r ->
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(
                    onClick = { if (r.container) expanded = if (r.path in expanded) expanded - r.path else expanded + r.path },
                    onLongClick = { copyText(ctx, if (r.el is JsonPrimitive) r.el.contentOrNull ?: "null" else PrettyJson.encodeToString(JsonElement.serializer(), r.el)) },
                )
                .padding(start = (8 + r.depth * 14).dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (r.container) Icon(if (r.path in expanded) Icons.Default.ExpandMore else Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
            else Spacer(Modifier.width(18.dp))
            Text(r.key, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontFamily = FiraMono)
            Text(": ", style = MaterialTheme.typography.bodySmall)
            val v = when (val e = r.el) {
                is JsonObject -> "{${r.size}}"
                is JsonArray -> "[${r.size}]"
                is JsonNull -> "null"
                is JsonPrimitive -> if (e.isString) "\"${e.content}\"" else e.content
            }
            Text(v, style = MaterialTheme.typography.bodySmall, fontFamily = FiraMono, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
    if (lazy) LazyColumn(modifier) { items(rows, key = { it.path }) { rowUi(it) } }
    else Column(modifier) { rows.forEach { rowUi(it) } }
}
