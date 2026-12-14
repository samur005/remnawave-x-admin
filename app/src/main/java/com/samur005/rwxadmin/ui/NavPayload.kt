package com.samur005.rwxadmin.ui

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** In-memory hand-off of complex arguments between screens (prefill bodies, path params, JSON to view). */
object NavPayload {
    var prefillBody: JsonObject? = null
    var params: Map<String, String> = emptyMap()
    var json: JsonElement? = null
    var jsonTitle: String = ""
    var onDone: (() -> Unit)? = null

    fun endpoint(params: Map<String, String> = emptyMap(), prefill: JsonObject? = null, onDone: (() -> Unit)? = null) {
        this.params = params; this.prefillBody = prefill; this.onDone = onDone
    }
}
