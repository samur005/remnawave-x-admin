package com.samur005.rwxadmin.catalog

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** One REST endpoint of backend-X, generated from libs/contract (zod schemas -> JSON Schema). */
@Serializable
data class Endpoint(
    val id: String,
    val group: String,
    val method: String,
    val path: String,
    val desc: String = "",
    val scope: String = "",
    val body: JsonObject? = null,
    val query: JsonObject? = null,
) {
    val pathParams: List<String> get() = PATH_PARAM.findAll(path).map { it.groupValues[1] }.toList()
    val isRead: Boolean get() = method == "GET"
    fun buildPath(params: Map<String, String>): String =
        PATH_PARAM.replace(path) { m -> java.net.URLEncoder.encode(params[m.groupValues[1]] ?: "", "UTF-8").replace("+", "%20") }
}

/** Android ICU regex requires the closing brace to be escaped (unlike the JVM): "\\{(\\w+)}" throws PatternSyntaxException. */
private val PATH_PARAM = Regex("\\{(\\w+)\\}")

data class EndpointGroup(val key: String, val title: String, val xOnly: Boolean, val endpoints: List<Endpoint>)

object EndpointCatalog {
    @Volatile private var cache: List<Endpoint>? = null

    fun all(context: Context): List<Endpoint> = cache ?: synchronized(this) {
        cache ?: run {
            val text = context.assets.open("endpoints.json").bufferedReader().use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString(ListSerializer(Endpoint.serializer()), text).also { cache = it }
        }
    }

    fun byId(context: Context, id: String): Endpoint? = all(context).firstOrNull { it.id == id }

    fun groups(context: Context): List<EndpointGroup> = all(context).groupBy { it.group }
        .map { (k, v) -> EndpointGroup(k, GROUP_TITLES[k] ?: k, k in X_GROUPS, v.sortedWith(compareBy({ methodOrder(it.method) }, { it.path }))) }
        .sortedWith(compareBy({ ORDER.indexOf(it.key).let { i -> if (i < 0) 999 else i } }, { it.title }))

    private fun methodOrder(m: String) = when (m) { "GET" -> 0; "POST" -> 1; "PUT" -> 2; "PATCH" -> 3; else -> 4 }

    val X_GROUPS = setOf("qwdtt", "awg", "olcrtc", "anytls", "mieru", "naive")

    val GROUP_TITLES = mapOf(
        "users" to "Пользователи",
        "nodes" to "Ноды",
        "hosts" to "Хосты",
        "config-profiles" to "Конфиг-профили и инбаунды",
        "internal-squads" to "Внутренние сквады",
        "external-squads" to "Внешние сквады",
        "system" to "Система и статистика",
        "bandwidth-stats" to "Статистика трафика",
        "hwid" to "HWID-устройства",
        "subscriptions" to "Подписки (админ)",
        "sub" to "Подписка (публичная)",
        "subscription-settings" to "Настройки подписок",
        "subscription-templates" to "Шаблоны подписок",
        "subscription-page-configs" to "Конфиги страницы подписки",
        "subscription-request-history" to "История запросов подписок",
        "tokens" to "API-токены",
        "auth" to "Авторизация",
        "passkeys" to "Passkeys",
        "infra-billing" to "Инфра-биллинг",
        "snippets" to "Сниппеты",
        "node-plugins" to "Плагины нод",
        "node-integrations" to "Интеграции нод",
        "node-ssh" to "SSH к нодам",
        "connections" to "Подключения",
        "metadata" to "Метаданные",
        "keygen" to "Ключ ноды (keygen)",
        "remnawave-settings" to "Настройки панели",
        "qwdtt" to "QWDTT (X)",
        "awg" to "AmneziaWG (X)",
        "olcrtc" to "OlcRTC (X)",
        "anytls" to "AnyTLS (X)",
        "mieru" to "Mieru (X)",
        "naive" to "NaiveProxy (X)",
    )

    private val ORDER = listOf(
        "users", "nodes", "hosts", "config-profiles", "internal-squads", "external-squads", "system", "bandwidth-stats",
        "hwid", "subscriptions", "sub", "subscription-settings", "subscription-templates", "subscription-page-configs",
        "subscription-request-history", "qwdtt", "awg", "olcrtc", "anytls", "mieru", "naive", "node-plugins",
        "node-integrations", "connections", "infra-billing", "snippets", "metadata", "tokens", "passkeys",
        "remnawave-settings", "keygen", "node-ssh", "auth",
    )
}
