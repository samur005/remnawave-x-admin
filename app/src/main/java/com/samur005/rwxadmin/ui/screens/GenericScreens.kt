package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.catalog.Endpoint
import com.samur005.rwxadmin.catalog.EndpointCatalog
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.NavPayload
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.ui.theme.FiraMono
import com.samur005.rwxadmin.util.Fmt
import kotlinx.serialization.json.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable

private val TITLE_KEYS = listOf("name", "remark", "username", "nodeName", "tag", "title", "platform", "hwid", "slug", "label", "uuid", "id")

fun itemTitle(o: JsonObject): String = TITLE_KEYS.firstNotNullOfOrNull { k -> o[k].prim?.content?.takeIf { it.isNotBlank() } } ?: "—"

fun itemSubtitle(o: JsonObject): String = o.entries.asSequence()
    .filter { (k, v) -> k !in TITLE_KEYS.take(4) && v is JsonPrimitive && v !is JsonNull && k !in setOf("viewPosition", "createdAt") }
    .take(4).joinToString(" · ") { (k, v) ->
        val c = (v as JsonPrimitive).content
        "$k: " + if (k.endsWith("Bytes", true)) Fmt.bytes(c) else if (k.endsWith("At")) Fmt.dateTime(c) else c.take(40)
    }

/** Auto-fills required query params we can guess (date ranges). Returns null if something required is unknown. */
fun autoQuery(ep: Endpoint): Map<String, String>? {
    val q = ep.query ?: return emptyMap()
    val props = q["properties"].obj ?: return emptyMap()
    val req = q["required"].arr?.mapNotNull { it.str }?.toSet() ?: emptySet()
    val out = mutableMapOf<String, String>()
    for ((k, s) in props) {
        val fmt = resolve(s.obj ?: continue).first["format"].str
        when {
            k == "start" && fmt == "date" -> out[k] = Fmt.isoDay(30)
            k == "end" && fmt == "date" -> out[k] = Fmt.isoDay(0)
            k == "tz" -> out[k] = java.util.TimeZone.getDefault().id
            k == "size" && k !in req -> out[k] = "100"
            k.endsWith("Limit") && k in req -> out[k] = "20"
            k in req -> return null
        }
    }
    return out
}

/** Value for a path parameter taken from a list item. */
fun paramFromItem(p: String, item: JsonObject): String? {
    val cands = when (p) {
        "userId" -> listOf("userId", "id")
        "nodeUuid" -> listOf("nodeUuid", "uuid")
        "uuid" -> listOf("uuid")
        "id" -> listOf("id", "uuid")
        "shortUuid" -> listOf("shortUuid")
        "username" -> listOf("username")
        else -> listOf(p, "uuid", "id")
    }
    return cands.firstNotNullOfOrNull { item[it].prim?.content }
}

/**
 * Native screen for any backend-X area: tabs for every parameterless GET of the group,
 * item cards, per-item actions (endpoints taking the item's uuid/id) and group-level actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceScreen(nav: NavHostController, group: String) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val eps = remember(group) { EndpointCatalog.all(ctx).filter { it.group == group } }
    val lists = remember(eps) { eps.filter { it.isRead && it.pathParams.isEmpty() && autoQuery(it) != null } }
    val title = EndpointCatalog.GROUP_TITLES[group] ?: group
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<JsonObject?>(null) }
    val act = rememberAction()
    val groupActions = eps.filter { !it.isRead && it.pathParams.isEmpty() }

    Scaffold(topBar = {
        AppTopBar(title, onBack = { nav.popBackStack() }, actions = {
            var menu by remember { mutableStateOf(false) }
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.res_actions)) }
            DropdownMenu(menu, { menu = false }) {
                groupActions.forEach { ep ->
                    DropdownMenuItem(text = { Text(ep.desc.ifBlank { ep.id }, maxLines = 2) }, leadingIcon = { MethodBadge(ep.method) }, onClick = {
                        menu = false; NavPayload.endpoint(); nav.navigate("endpoint/" + ep.id)
                    })
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text(stringResource(R.string.res_all_methods)) }, leadingIcon = { Icon(Icons.Default.Api, null) }, onClick = { menu = false; nav.navigate("apiGroup/$group") })
            }
        })
    }) { pad ->
        Column(Modifier.padding(pad)) {
            if (lists.size > 1) ScrollableTabRow(tab.coerceAtMost(lists.lastIndex), edgePadding = 8.dp) {
                lists.forEachIndexed { i, ep -> Tab(tab == i, { tab = i }, text = { Text(shortTitle(ep), maxLines = 1) }) }
            }
            if (lists.isEmpty()) { ApiGroupList(nav, eps); return@Column }
            val ep = lists[tab.coerceAtMost(lists.lastIndex)]
            val vm = rememberLoad("res-${ep.id}") { repo.get(ep.path, autoQuery(ep) ?: emptyMap()) }
            StateView(vm) { d ->
                val items = d.mainList()
                if (items != null && (items.isNotEmpty() || d.unwrap() is JsonArray)) {
                    if (items.isEmpty()) EmptyView(stringResource(R.string.res_empty))
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(items) { o ->
                            GlassListItem(
                                headlineContent = { Text(itemTitle(o), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(itemSubtitle(o), maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) },
                                leadingContent = {
                                    when {
                                        o["isDisabled"].bool == true || o["enabled"].bool == false -> StatusDot(statusColor("disabled"), 12)
                                        o["isConnected"].bool == true || o["running"].bool == true || o["enabled"].bool == true -> StatusDot(statusColor("online"), 12)
                                        o["isConnected"].bool == false || o["running"].bool == false -> StatusDot(statusColor("offline"), 12)
                                        else -> Icon(Icons.Default.DataObject, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                modifier = Modifier.clickable { selected = o },
                            )
                        }
                        item { Spacer(Modifier.height(32.dp)) }
                    }
                } else {
                    // Settings-like object: show a structured tree + quick edit if an update endpoint exists
                    Column {
                        val upd = groupActions.firstOrNull { it.method == "PATCH" || it.method == "PUT" }
                        if (upd != null) Row(Modifier.padding(horizontal = 12.dp)) {
                            FilledTonalButton(onClick = {
                                val src = d.unwrap().obj
                                val pre = prefillFor(upd.body, src) ?: prefillFor(upd.body, src?.get("config").obj)
                                NavPayload.endpoint(prefill = pre) { vm.load() }
                                nav.navigate("endpoint/" + upd.id)
                            }) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(6.dp)); Text(upd.desc.ifBlank { stringResource(R.string.edit) }, maxLines = 1) }
                        }
                        JsonView(d.unwrap(), Modifier.fillMaxSize())
                    }
                }
            }
            val sel = selected
            if (sel != null) ModalBottomSheet(onDismissRequest = { selected = null }) {
                ItemSheet(nav, eps, ep, sel, onAction = { selected = null }, onChanged = { vm.load() }, act = act)
            }
        }
    }
}

private fun shortTitle(ep: Endpoint): String {
    val seg = ep.path.removePrefix("/api/").split('/').drop(1).joinToString("/")
    return if (seg.isBlank()) (EndpointCatalog.GROUP_TITLES[ep.group] ?: ep.group) else seg
}

@Composable
fun MethodBadge(m: String) {
    val c = when (m) { "GET" -> statusColor("ACTIVE"); "DELETE" -> statusColor("EXPIRED"); "PATCH", "PUT" -> statusColor("LIMITED"); else -> MaterialTheme.colorScheme.primary }
    Text(m, color = c, style = MaterialTheme.typography.labelSmall, fontFamily = FiraMono)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemSheet(nav: NavHostController, eps: List<Endpoint>, listEp: Endpoint, item: JsonObject, onAction: () -> Unit, onChanged: () -> Unit, act: ActionRunner) {
    val repo = LocalContext.current.container.repo
    val itemEps = eps.filter { it != listEp && it.pathParams.size == 1 && paramFromItem(it.pathParams[0], item) != null }
    val editEps = eps.filter { (it.method == "PATCH" || it.method == "PUT") && it.pathParams.isEmpty() && it.body?.get("required").arr?.any { r -> item.containsKey(r.str ?: "") } == true }
    var confirm by remember { mutableStateOf<Endpoint?>(null) }
    Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text(itemTitle(item), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            editEps.forEach { ep ->
                FilledTonalButton(onClick = {
                    onAction(); NavPayload.endpoint(prefill = prefillFor(ep.body, item), onDone = onChanged); nav.navigate("endpoint/" + ep.id)
                }) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(4.dp)); Text(ep.desc.ifBlank { ep.id }, maxLines = 1) }
            }
            itemEps.forEach { ep ->
                val params = mapOf(ep.pathParams[0] to paramFromItem(ep.pathParams[0], item)!!)
                OutlinedButton(onClick = {
                    when {
                        ep.isRead && ep.query == null -> act.run(null) { NavPayload.json = repo.get(ep.buildPath(params)).data.unwrap(); NavPayload.jsonTitle = ep.desc; onAction(); nav.navigate("json") }
                        ep.body == null && ep.query == null -> confirm = ep
                        else -> { onAction(); NavPayload.endpoint(params, null, onChanged); nav.navigate("endpoint/" + ep.id) }
                    }
                }) { MethodBadge(ep.method); Spacer(Modifier.width(4.dp)); Text(ep.desc.ifBlank { ep.id }, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(8.dp))
        JsonView(item, lazy = false, rootLabel = "item")
        Spacer(Modifier.height(24.dp))
    }
    confirm?.let { ep ->
        val params = mapOf(ep.pathParams[0] to paramFromItem(ep.pathParams[0], item)!!)
        ConfirmDialog(ep.desc.ifBlank { ep.id }, stringResource(R.string.ep_confirm_q, ep.method, ep.buildPath(params)), onDismiss = { confirm = null }) {
            act.run { repo.raw(ep.method, ep.buildPath(params)); onAction(); onChanged() }
        }
    }
}

@Composable
fun ApiGroupsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val groups = remember { EndpointCatalog.groups(ctx) }
    var q by remember { mutableStateOf("") }
    Scaffold(topBar = { AppTopBar(stringResource(R.string.api_title), onBack = { nav.popBackStack() }, subtitle = "${EndpointCatalog.all(ctx).size}") }) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(q, { q = it }, placeholder = { Text(stringResource(R.string.api_search)) }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(12.dp))
            if (q.isNotBlank()) {
                ApiGroupList(nav, EndpointCatalog.all(ctx).filter { it.path.contains(q, true) || it.desc.contains(q, true) || it.id.contains(q, true) })
            } else LazyColumn {
                items(groups) { g ->
                    GlassListItem(
                        headlineContent = { Text(g.title) },
                        supportingContent = { Text("${g.endpoints.size} · /api/${g.key}") },
                        leadingContent = { Icon(if (g.xOnly) Icons.Default.Bolt else Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { nav.navigate("apiGroup/" + g.key) },
                    )
                }
            }
        }
    }
}

@Composable
fun ApiGroupScreen(nav: NavHostController, group: String) {
    val ctx = LocalContext.current
    val eps = remember(group) { EndpointCatalog.groups(ctx).firstOrNull { it.key == group }?.endpoints ?: emptyList() }
    Scaffold(topBar = { AppTopBar(EndpointCatalog.GROUP_TITLES[group] ?: group, onBack = { nav.popBackStack() }) }) { pad ->
        Box(Modifier.padding(pad)) { ApiGroupList(nav, eps) }
    }
}

@Composable
fun ApiGroupList(nav: NavHostController, eps: List<Endpoint>) {
    LazyColumn {
        items(eps) { ep ->
            GlassListItem(
                headlineContent = { Text(ep.desc.ifBlank { ep.id }) },
                supportingContent = { Text(ep.path, fontFamily = FiraMono, style = MaterialTheme.typography.bodySmall) },
                leadingContent = { MethodBadge(ep.method) },
                modifier = Modifier.clickable { NavPayload.endpoint(); nav.navigate("endpoint/" + ep.id) },
            )
        }
    }
}

private fun destructive(ep: Endpoint) = ep.method == "DELETE" || Regex("delete|restart|revoke|reset|truncate|drop|clear", RegexOption.IGNORE_CASE).containsMatchIn(ep.path + ep.id)

@Composable
fun EndpointScreen(nav: NavHostController, id: String) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val ep = remember(id) { EndpointCatalog.byId(ctx, id) }
    if (ep == null) { ErrorView("Метод не найден: $id") { nav.popBackStack() }; return }
    val params = remember { mutableStateMapOf<String, String>().apply { putAll(NavPayload.params) } }
    val bodyState = remember { FormState(NavPayload.prefillBody) }
    val queryState = remember { FormState(autoQuery(ep)?.let { m -> JsonObject(m.mapValues { JsonPrimitive(it.value) }) }) }
    val onDone = remember { NavPayload.onDone }
    var result by remember { mutableStateOf<JsonElement?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun execute() {
        running = true; error = null
        scope.launchCatching({ e -> error = e; running = false }) {
            val q = queryState.toJson().mapValues { (_, v) -> if (v is JsonPrimitive) v.content else v.toString() }
            val body: JsonElement? = when {
                ep.body == null -> null
                bodyState.values.containsKey("__raw") -> bodyState.values["__raw"]
                else -> bodyState.toJson()
            }
            val r = repo.raw(ep.method, ep.buildPath(params), q, body)
            result = r.data
            running = false
            if (!ep.isRead) onDone?.invoke()
        }
    }

    Scaffold(topBar = { AppTopBar(ep.desc.ifBlank { ep.id }, onBack = { nav.popBackStack() }, subtitle = ep.method + " " + ep.path) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding()) {
            Text(stringResource(R.string.ep_scope, ep.scope), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ep.pathParams.isNotEmpty()) {
                Text(stringResource(R.string.ep_params), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                ep.pathParams.forEach { p ->
                    OutlinedTextField(params[p] ?: "", { params[p] = it.trim() }, label = { Text(p) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            ep.query?.let { qs ->
                Text(stringResource(R.string.ep_query), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                SchemaForm(qs, queryState)
            }
            ep.body?.let { bs ->
                Text(stringResource(R.string.ep_body), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                SchemaForm(bs, bodyState)
            }
            Spacer(Modifier.height(12.dp))
            GradientButton(onClick = { if (destructive(ep)) confirm = true else execute() }, enabled = !running && ep.pathParams.all { !params[it].isNullOrBlank() }, modifier = Modifier.fillMaxWidth()) {
                if (running) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.ep_run))
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
            result?.let { r ->
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ep_result), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { copyText(ctx, PrettyJson.encodeToString(JsonElement.serializer(), r)) }) { Text(stringResource(R.string.ep_copy_json)) }
                }
                OutlinedCard(Modifier.fillMaxWidth()) { JsonView(r, lazy = false) }
            }
            Spacer(Modifier.height(48.dp))
        }
    }
    if (confirm) ConfirmDialog(ep.desc.ifBlank { ep.id }, stringResource(R.string.ep_confirm_q, ep.method, ep.buildPath(params)), onDismiss = { confirm = false }) { execute() }
}

fun kotlinx.coroutines.CoroutineScope.launchCatching(onError: (String) -> Unit, block: suspend () -> Unit) = launch(com.samur005.rwxadmin.util.CrashLog.handler) {
    try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
        if (e !is com.samur005.rwxadmin.net.ApiException && e !is java.io.IOException) com.samur005.rwxadmin.util.CrashLog.record(e, fatal = false, context = "endpoint")
        onError(e.toRussian())
    }
}


@Composable
fun JsonScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val el = remember { NavPayload.json } ?: JsonNull
    val title = remember { NavPayload.jsonTitle }
    Scaffold(topBar = {
        AppTopBar(title.ifBlank { stringResource(R.string.json_title) }, onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { copyText(ctx, PrettyJson.encodeToString(JsonElement.serializer(), el)) }) { Icon(Icons.Default.ContentCopy, null) }
        })
    }) { pad -> JsonView(el, Modifier.padding(pad).fillMaxSize()) }
}
