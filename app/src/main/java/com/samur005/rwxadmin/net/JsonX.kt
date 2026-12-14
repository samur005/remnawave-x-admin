package com.samur005.rwxadmin.net

import kotlinx.serialization.json.*

val JsonElement?.obj: JsonObject? get() = this as? JsonObject
val JsonElement?.arr: JsonArray? get() = this as? JsonArray
val JsonElement?.prim: JsonPrimitive? get() = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }
val JsonElement?.str: String? get() = prim?.contentOrNull
val JsonElement?.long: Long? get() = prim?.let { it.longOrNull ?: it.doubleOrNull?.toLong() ?: it.contentOrNull?.toLongOrNull() }
val JsonElement?.int: Int? get() = long?.toInt()
val JsonElement?.double: Double? get() = prim?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
val JsonElement?.bool: Boolean? get() = prim?.booleanOrNull

operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)
operator fun JsonElement?.get(i: Int): JsonElement? = (this as? JsonArray)?.getOrNull(i)

fun JsonElement?.list(): List<JsonElement> = (this as? JsonArray)?.toList() ?: emptyList()

/** Unwraps {"response": ...} envelopes used by the Remnawave API. */
fun JsonElement.unwrap(): JsonElement = (this as? JsonObject)?.get("response") ?: this

/** Finds the main list in a response: array, or the first array-valued field of an object. */
fun JsonElement?.mainList(): List<JsonObject>? {
    val r = this?.unwrap() ?: return null
    if (r is JsonArray) return r.mapNotNull { it as? JsonObject }
    if (r is JsonObject) {
        val a = r.values.firstOrNull { it is JsonArray && (it.isEmpty() || it.first() is JsonObject) } as? JsonArray
        return a?.mapNotNull { it as? JsonObject }
    }
    return null
}

fun jsonOf(vararg pairs: Pair<String, Any?>): JsonObject = buildJsonObject {
    for ((k, v) in pairs) put(k, v.toJsonElement())
}

fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is String -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Map<*, *> -> JsonObject(entries.associate { it.key.toString() to it.value.toJsonElement() })
    is Iterable<*> -> JsonArray(map { it.toJsonElement() })
    is Array<*> -> JsonArray(map { it.toJsonElement() })
    else -> JsonPrimitive(toString())
}

val PrettyJson = Json { prettyPrint = true; prettyPrintIndent = "  " }
val LenientJson = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }
