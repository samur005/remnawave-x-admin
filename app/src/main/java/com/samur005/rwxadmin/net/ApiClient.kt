package com.samur005.rwxadmin.net

import android.content.Context
import com.samur005.rwxadmin.data.Panel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ApiResult(val data: JsonElement, val fromCache: Boolean = false, val cachedAt: Long = 0)

/**
 * Thin generic client for the Remnawave X REST API.
 * Auth: "Authorization: Bearer <API token>". Optional: proxy-check bypass headers, Cookie, custom headers.
 * Successful GET responses are cached on disk per panel and served when the network is unavailable.
 */
class ApiClient(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun call(
        panel: Panel,
        method: String,
        path: String,
        query: Map<String, String?> = emptyMap(),
        body: JsonElement? = null,
        useCache: Boolean = true,
    ): ApiResult = withContext(Dispatchers.IO) {
        val base = panel.normalizedUrl().toHttpUrlOrNull()
            ?: throw IllegalArgumentException("неверный адрес панели")
        val ub = base.newBuilder()
        path.trim('/').split('/').filter { it.isNotEmpty() }.forEach { ub.addPathSegment(it) }
        query.forEach { (k, v) -> if (v != null) ub.addQueryParameter(k, v) }
        val url = ub.build()

        val rb = Request.Builder().url(url)
            .header("Authorization", "Bearer " + panel.token.trim())
            .header("Accept", "application/json")
            .header("User-Agent", "RW-X-Android")
        if (panel.bypassProxyCheck) {
            rb.header("X-Forwarded-For", "127.0.0.1")
            rb.header("X-Forwarded-Proto", "https")
        }
        if (panel.cookie.isNotBlank()) rb.header("Cookie", panel.cookie.trim())
        panel.headerPairs().forEach { (k, v) -> rb.header(k, v) }

        val m = method.uppercase()
        val reqBody = when {
            body != null -> body.toString().toRequestBody(jsonType)
            m == "POST" || m == "PATCH" || m == "PUT" -> "{}".toRequestBody(jsonType)
            else -> null
        }
        rb.method(m, reqBody)

        val cacheFile = if (m == "GET") cacheFile(panel, url.toString()) else null
        try {
            http.newCall(rb.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val parsed = runCatching { LenientJson.parseToJsonElement(text) }.getOrNull()
                    val msg = parsed.get("message").let { mm ->
                        mm.str ?: mm.arr?.joinToString("; ") { it.str ?: it.toString() }
                    } ?: text.take(300).ifBlank { resp.message }
                    val details = parsed.get("errors").arr?.joinToString("; ") { e ->
                        val p = e.get("path").arr?.joinToString(".") { it.str ?: it.toString() }
                        listOfNotNull(p, e.get("message").str).joinToString(": ")
                    }
                    throw ApiException(resp.code, parsed.get("errorCode").str, listOfNotNull(msg, details).joinToString("\n"))
                }
                val el = if (text.isBlank()) JsonObject(emptyMap()) else runCatching {
                    LenientJson.parseToJsonElement(text)
                }.getOrElse { JsonPrimitive(text) }
                if (cacheFile != null && useCache) runCatching { cacheFile.writeText(text) }
                ApiResult(el)
            }
        } catch (e: IOException) {
            if (cacheFile != null && useCache && cacheFile.exists()) {
                val el = runCatching { LenientJson.parseToJsonElement(cacheFile.readText()) }.getOrNull()
                if (el != null) return@withContext ApiResult(el, true, cacheFile.lastModified())
            }
            throw e
        }
    }

    private fun cacheFile(panel: Panel, url: String): File {
        val dir = File(context.cacheDir, "api/" + panel.id).apply { mkdirs() }
        val h = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, h.take(40) + ".json")
    }

    fun clearCache(panelId: String) { File(context.cacheDir, "api/$panelId").deleteRecursively() }
}
