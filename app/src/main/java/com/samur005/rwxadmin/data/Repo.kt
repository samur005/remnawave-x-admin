package com.samur005.rwxadmin.data

import com.samur005.rwxadmin.net.*
import kotlinx.serialization.json.*

/** Typed helpers for the endpoints that have dedicated native screens. Paths come from backend-X libs/contract. */
class Repo(private val api: ApiClient, private val store: PanelStore) {
    fun panel(): Panel = store.active ?: throw IllegalStateException("Панель не выбрана")

    suspend fun raw(method: String, path: String, query: Map<String, String?> = emptyMap(), body: JsonElement? = null, panel: Panel = panel()) =
        api.call(panel, method, path, query, body)

    suspend fun get(path: String, query: Map<String, String?> = emptyMap(), panel: Panel = panel()) = raw("GET", path, query, null, panel)

    // ---- system ----
    suspend fun stats(panel: Panel = panel()) = get("/api/system/stats", mapOf("tz" to java.util.TimeZone.getDefault().id), panel)
    suspend fun bandwidth() = get("/api/system/stats/bandwidth", mapOf("tz" to java.util.TimeZone.getDefault().id))
    suspend fun nodesStats() = get("/api/system/stats/nodes", mapOf("tz" to java.util.TimeZone.getDefault().id))
    suspend fun nodesMetrics() = get("/api/system/nodes/metrics")
    suspend fun metadata(panel: Panel = panel()) = get("/api/system/metadata", panel = panel)
    suspend fun health() = get("/api/system/health")
    suspend fun recap() = get("/api/system/stats/recap")

    // ---- users ----
    suspend fun users(start: Int, size: Int, search: String?, status: String?, sortId: String = "id", desc: Boolean = true, panel: Panel = panel()): ApiResult {
        val filters = buildJsonArray {
            if (!search.isNullOrBlank()) add(jsonOf("id" to "username", "value" to search.trim()))
            if (!status.isNullOrBlank()) add(jsonOf("id" to "status", "value" to status))
        }
        val q = mutableMapOf<String, String?>("start" to start.toString(), "size" to size.toString(),
            "sorting" to buildJsonArray { add(jsonOf("id" to sortId, "desc" to desc)) }.toString())
        if (filters.isNotEmpty()) q["filters"] = filters.toString()
        return get("/api/users", q, panel)
    }
    suspend fun user(id: Long) = get("/api/users/$id")
    suspend fun createUser(body: JsonObject) = raw("POST", "/api/users", body = body)
    suspend fun updateUser(body: JsonObject) = raw("PATCH", "/api/users", body = body)
    suspend fun deleteUser(id: Long) = raw("DELETE", "/api/users/$id")
    suspend fun userAction(id: Long, action: String, body: JsonObject? = null) = raw("POST", "/api/users/$id/actions/$action", body = body)
    suspend fun userAccessibleNodes(id: Long) = get("/api/users/$id/accessible-nodes")
    suspend fun userUsage(id: Long, start: String, end: String) = get("/api/bandwidth-stats/users/$id", mapOf("start" to start, "end" to end))
    suspend fun userHwid(id: Long) = get("/api/hwid/devices/$id")
    suspend fun deleteHwid(userId: Long, hwid: String) = raw("POST", "/api/hwid/devices/delete", body = jsonOf("userId" to userId, "hwid" to hwid))
    suspend fun deleteAllHwid(userId: Long) = raw("POST", "/api/hwid/devices/delete-all", body = jsonOf("userId" to userId))
    suspend fun userSubHistory(id: Long) = get("/api/users/$id/subscription-request-history")
    suspend fun subInfo(shortUuid: String) = get("/api/sub/$shortUuid/info")
    suspend fun bulk(path: String, body: JsonObject) = raw("POST", "/api/users/bulk/$path", body = body)
    suspend fun userTags() = get("/api/users/tags")

    // ---- nodes ----
    suspend fun nodes(panel: Panel = panel()) = get("/api/nodes", panel = panel)
    suspend fun node(uuid: String) = get("/api/nodes/$uuid")
    suspend fun updateNode(body: JsonObject) = raw("PATCH", "/api/nodes", body = body)
    suspend fun nodeAction(uuid: String, action: String) = raw("POST", "/api/nodes/$uuid/actions/$action")
    suspend fun deleteNode(uuid: String) = raw("DELETE", "/api/nodes/$uuid")
    suspend fun restartAllNodes() = raw("POST", "/api/nodes/actions/restart-all", body = jsonOf("forceRestart" to false))
    suspend fun nodeUsers(uuid: String, start: String, end: String) = get("/api/bandwidth-stats/nodes/$uuid/users", mapOf("start" to start, "end" to end, "topUsersLimit" to "20"))
    suspend fun nodesUsage(start: String, end: String) = get("/api/bandwidth-stats/nodes", mapOf("start" to start, "end" to end))

    // ---- squads / profiles ----
    suspend fun internalSquads() = get("/api/internal-squads")
    suspend fun externalSquads() = get("/api/external-squads")
    suspend fun configProfiles() = get("/api/config-profiles")
    suspend fun allInbounds() = get("/api/config-profiles/inbounds")
    suspend fun hosts() = get("/api/hosts")
}
