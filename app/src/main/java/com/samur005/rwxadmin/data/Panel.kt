package com.samur005.rwxadmin.data

import kotlinx.serialization.Serializable

@Serializable
data class Panel(
    val id: String,
    val name: String,
    val baseUrl: String,
    val token: String,
    /** Adds X-Forwarded-For/X-Forwarded-Proto so the backend accepts direct (non reverse-proxy) HTTP access. */
    val bypassProxyCheck: Boolean = false,
    /** Optional Cookie header value (e.g. reverse-proxy protection cookie "name=value"). */
    val cookie: String = "",
    /** Extra headers, one per line: "Header: value". */
    val extraHeaders: String = "",
    val monitor: Boolean = true,
) {
    fun normalizedUrl(): String = baseUrl.trim().trimEnd('/')

    fun headerPairs(): List<Pair<String, String>> = extraHeaders.lines()
        .mapNotNull { line ->
            val i = line.indexOf(':')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
        }
        .filter { it.first.isNotEmpty() }
}
