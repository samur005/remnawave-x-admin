package com.samur005.rwxadmin.ui.common

import com.samur005.rwxadmin.ui.theme.FiraMono

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.samur005.rwxadmin.net.*
import kotlinx.serialization.json.*

/**
 * Renders a native form from a JSON Schema (generated from backend-X zod schemas).
 * Values live in [state]; absent key = field omitted from the request.
 */
class FormState(initial: JsonObject?) {
    val values = mutableStateMapOf<String, JsonElement>().apply { initial?.forEach { (k, v) -> put(k, v) } }
    val errors = mutableStateMapOf<String, String>()
    fun toJson(): JsonObject = JsonObject(values.toMap())
}

private fun JsonObject.typeOf(): String? = this["type"].str ?: (this["type"].arr?.firstOrNull { it.str != "null" }?.str)

/** Returns the effective schema and whether null is allowed. */
fun resolve(s: JsonObject): Pair<JsonObject, Boolean> {
    val any = (s["anyOf"] ?: s["oneOf"]).arr
    if (any != null) {
        val opts = any.mapNotNull { it.obj }
        val nullable = opts.any { it.typeOf() == "null" }
        val non = opts.filter { it.typeOf() != "null" }
        if (non.size == 1) return non[0] to nullable
        // several string formats (ipv4|ipv6) -> plain string
        if (non.isNotEmpty() && non.all { it.typeOf() == "string" }) return JsonObject(mapOf("type" to JsonPrimitive("string"))) to nullable
        return JsonObject(emptyMap()) to nullable
    }
    val tArr = s["type"].arr
    if (tArr != null) return s to tArr.any { it.str == "null" }
    return s to false
}

/** Shallow check that an existing value fits the schema (used for prefilling edit forms from GET responses). */
fun conforms(schema: JsonObject, v: JsonElement): Boolean {
    val (s, nullable) = resolve(schema)
    if (v is JsonNull) return nullable
    val enum = s["enum"].arr
    if (enum != null) return enum.any { it.str == v.str }
    return when (s.typeOf()) {
        "string" -> v is JsonPrimitive && v.isString
        "number", "integer" -> v is JsonPrimitive && !v.isString && v.doubleOrNull != null
        "boolean" -> v is JsonPrimitive && v.booleanOrNull != null
        "array" -> v is JsonArray && (s["items"].obj?.let { it2 -> v.all { conforms(it2, it) } } ?: true)
        "object" -> {
            val props = s["properties"].obj
            if (v !is JsonObject) false
            else if (props == null) true
            else v.all { (k, x) -> props[k].obj?.let { conforms(it, x) } ?: (s["additionalProperties"] !is JsonPrimitive) }
        }
        else -> true
    }
}

/** Keeps only top-level keys of [src] that fit the body schema. */
fun prefillFor(schema: JsonObject?, src: JsonObject?): JsonObject? {
    if (schema == null || src == null) return null
    val props = schema["properties"].obj ?: return null
    return JsonObject(src.filter { (k, v) -> props[k].obj?.let { conforms(it, v) } == true })
}

@Composable
fun SchemaForm(schema: JsonObject, state: FormState, modifier: Modifier = Modifier) {
    val props = schema["properties"].obj ?: JsonObject(emptyMap())
    val required = schema["required"].arr?.mapNotNull { it.str }?.toSet() ?: emptySet()
    Column(modifier) {
        if (props.isEmpty()) {
            // Non-object schema: edit raw JSON
            RawJsonField("body", state.values["__raw"], { if (it == null) state.values.remove("__raw") else state.values["__raw"] = it }, null)
        }
        props.forEach { (name, ps) ->
            val s = ps.obj ?: return@forEach
            SchemaField(name, s, state.values[name], name in required) { v ->
                if (v == null) state.values.remove(name) else state.values[name] = v
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchemaField(name: String, schema: JsonObject, value: JsonElement?, required: Boolean, depth: Int = 0, onChange: (JsonElement?) -> Unit) {
    val (s, nullable) = resolve(schema)
    val label = name + if (required) " *" else ""
    val desc = (schema["description"] ?: s["description"]).str
    val enum = s["enum"].arr?.mapNotNull { it.str }
    val type = s.typeOf()
    Column(Modifier.fillMaxWidth()) {
        when {
            enum != null -> {
                val opts = (if (!required || nullable) listOf("—") else emptyList()) + enum
                DropdownField(label, opts, value?.str ?: if (value is JsonNull) "—" else null, { it }, { sel ->
                    onChange(if (sel == "—") (if (nullable && value != null) JsonNull else null) else JsonPrimitive(sel))
                })
            }
            type == "boolean" -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, modifier = Modifier.weight(1f))
                if (value != null && !required) TextButton(onClick = { onChange(null) }) { Text("сброс") }
                Switch(checked = value.bool ?: (s["default"].bool ?: false), onCheckedChange = { onChange(JsonPrimitive(it)) })
            }
            type == "string" -> {
                var t by remember { mutableStateOf(value?.str ?: "") }
                OutlinedTextField(
                    t, { nv -> t = nv; onChange(if (nv.isEmpty()) (if (nullable && value != null) JsonNull else null) else JsonPrimitive(nv)) },
                    label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
                    placeholder = s["format"].str?.let { f -> { Text(formatHint(f)) } },
                    singleLine = (s["maxLength"].int ?: 0) < 200 && name !in setOf("config", "template", "description", "note"),
                )
            }
            type == "number" || type == "integer" -> {
                var t by remember { mutableStateOf(value?.prim?.content ?: "") }
                OutlinedTextField(
                    t, { nv ->
                        t = nv
                        val n = nv.trim()
                        onChange(when {
                            n.isEmpty() -> if (nullable && value != null) JsonNull else null
                            type == "integer" -> n.toLongOrNull()?.let { JsonPrimitive(it) } ?: value
                            else -> n.replace(',', '.').toDoubleOrNull()?.let { d -> if (d % 1.0 == 0.0 && !n.contains('.')) JsonPrimitive(d.toLong()) else JsonPrimitive(d) } ?: value
                        })
                    },
                    label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            type == "array" && s["items"].obj?.let { resolve(it).first["enum"] } != null -> {
                val items = resolve(s["items"].obj!!).first["enum"].arr!!.mapNotNull { it.str }
                val sel = value.list().mapNotNull { it.str }.toSet()
                Text(label, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach { o ->
                        FilterChip(selected = o in sel, onClick = {
                            val ns = if (o in sel) sel - o else sel + o
                            onChange(JsonArray(ns.map { JsonPrimitive(it) }))
                        }, label = { Text(o) })
                    }
                }
            }
            type == "array" && s["items"].obj?.let { resolve(it).first.typeOf() } in setOf("string", "number", "integer") -> {
                val itemType = resolve(s["items"].obj!!).first.typeOf()
                var t by remember { mutableStateOf(value.list().joinToString(", ") { it.prim?.content ?: "" }) }
                OutlinedTextField(
                    t, { nv ->
                        t = nv
                        val parts = nv.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
                        onChange(if (parts.isEmpty() && !required) null else JsonArray(parts.map { p ->
                            if (itemType == "string") JsonPrimitive(p) else (p.toLongOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(p.toDoubleOrNull() ?: 0.0))
                        }))
                    },
                    label = { Text(label) }, supportingText = { Text("через запятую") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            type == "object" && s["properties"].obj?.isNotEmpty() == true && depth < 2 -> {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            if (value != null && !required) TextButton(onClick = { onChange(if (nullable) JsonNull else null) }) { Text(if (nullable) "null" else "сброс") }
                        }
                        val cur = value.obj ?: JsonObject(emptyMap())
                        val req = s["required"].arr?.mapNotNull { it.str }?.toSet() ?: emptySet()
                        s["properties"].obj!!.forEach { (k, ps) ->
                            val cs = ps.obj ?: return@forEach
                            SchemaField(k, cs, cur[k], k in req, depth + 1) { v ->
                                val m = cur.toMutableMap()
                                if (v == null) m.remove(k) else m[k] = v
                                onChange(if (m.isEmpty()) null else JsonObject(m))
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }
            else -> RawJsonField(label, value, onChange, nullable)
        }
        if (desc != null && desc.length < 300) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RawJsonField(label: String, value: JsonElement?, onChange: (JsonElement?) -> Unit, nullable: Boolean?) {
    var t by remember { mutableStateOf(value?.let { PrettyJson.encodeToString(JsonElement.serializer(), it) } ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    OutlinedTextField(
        t, { nv ->
            t = nv
            if (nv.isBlank()) { err = null; onChange(null) } else {
                val p = runCatching { LenientJson.parseToJsonElement(nv) }
                err = p.exceptionOrNull()?.let { "Некорректный JSON" }
                p.getOrNull()?.let { onChange(it) }
            }
        },
        label = { Text("$label (JSON)") }, isError = err != null, supportingText = err?.let { e -> { Text(e) } },
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 360.dp),
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FiraMono),
    )
}

private fun formatHint(f: String) = when (f) {
    "date-time" -> "2026-12-31T00:00:00.000Z"
    "date" -> "2026-12-31"
    "uuid" -> "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
    "email" -> "user@example.com"
    else -> f
}
