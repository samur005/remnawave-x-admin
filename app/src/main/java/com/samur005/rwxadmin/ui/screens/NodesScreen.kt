package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.NavPayload
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*

@Composable
fun nodeStatusText(n: JsonElement?): String = when {
    n["isDisabled"].bool == true -> stringResource(R.string.node_disabled)
    n["isConnected"].bool == true -> stringResource(R.string.node_online)
    n["isConnecting"].bool == true -> stringResource(R.string.node_connecting)
    else -> stringResource(R.string.node_offline)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NodesScreen(nav: NavHostController) {
    val repo = LocalContext.current.container.repo
    val vm = rememberLoad("nodes") { repo.nodes() }
    val act = rememberAction()
    var confirmAll by remember { mutableStateOf(false) }
    val sel = remember { mutableStateListOf<String>() }
    Scaffold(topBar = {
        if (sel.isEmpty()) PanelSwitcherTitle(nav, stringResource(R.string.nodes_title))
        else TopAppBar(
            title = { Text(stringResource(R.string.nodes_selected, sel.size)) },
            navigationIcon = { IconButton(onClick = { sel.clear() }) { Icon(Icons.Default.Close, null) } },
            actions = {
                fun bulk(a: String) = act.run { repo.raw("POST", "/api/nodes/bulk-actions", body = jsonOf("uuids" to sel.toList(), "action" to a)); sel.clear(); vm.load() }
                IconButton(onClick = { bulk("ENABLE") }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.bulk_enable)) }
                IconButton(onClick = { bulk("DISABLE") }) { Icon(Icons.Default.Pause, stringResource(R.string.bulk_disable)) }
                IconButton(onClick = { bulk("RESTART") }) { Icon(Icons.Default.RestartAlt, stringResource(R.string.node_restart)) }
                IconButton(onClick = { bulk("RESET_TRAFFIC") }) { Icon(Icons.Default.DataUsage, stringResource(R.string.node_reset_traffic)) }
            },
        )
    }, floatingActionButton = {
        if (sel.isEmpty()) ExtendedFloatingActionButton(onClick = { confirmAll = true }, icon = { Icon(Icons.Default.RestartAlt, null) }, text = { Text(stringResource(R.string.nodes_restart_all)) })
    }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val nodes = d.unwrap().list()
            LazyColumn(Modifier.fillMaxSize()) {
                items(nodes, key = { it["uuid"].str ?: it.hashCode().toString() }) { n ->
                    val u = n["uuid"].str ?: ""
                    val used = n["trafficUsedBytes"].double ?: 0.0
                    val limit = n["trafficLimitBytes"].double ?: 0.0
                    GlassListItem(
                        modifier = Modifier.combinedClickable(
                            onClick = { if (sel.isNotEmpty()) { if (u in sel) sel.remove(u) else sel.add(u) } else nav.navigate("node/$u") },
                            onLongClick = { if (u in sel) sel.remove(u) else sel.add(u) },
                        ),
                        colors = if (u in sel) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
                        leadingContent = {
                            Box {
                                Text(Fmt.flag(n["countryCode"].str).ifBlank { "🌐" }, style = MaterialTheme.typography.headlineSmall)
                                Box(Modifier.align(androidx.compose.ui.Alignment.BottomEnd).offset(10.dp, 10.dp)) { GlowDot(nodeColor(n), 8.dp, pulse = n["isConnected"].bool == true) }
                            }
                        },
                        headlineContent = { Text(n["name"].str ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Column {
                                Text("${n["address"].str}${n["port"].long?.let { ":$it" } ?: ""} · Xray ${n["versions"]["xray"].str ?: "—"}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                Text("${Fmt.bytes(used)}${if (limit > 0) " / " + Fmt.bytes(limit) else ""} · 👤 ${n["usersOnline"].long ?: 0}", style = MaterialTheme.typography.bodySmall)
                                if (limit > 0) GradientBar(progress = { (used / limit).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 4.dp))
                            }
                        },
                        trailingContent = { StatusChip(nodeStatusText(n), nodeColor(n)) },
                    )
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
    if (confirmAll) ConfirmDialog(stringResource(R.string.nodes_restart_all), stringResource(R.string.nodes_restart_all_q), onDismiss = { confirmAll = false }) {
        act.run { repo.restartAllNodes(); vm.load() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NodeDetailScreen(nav: NavHostController, uuid: String) {
    val repo = LocalContext.current.container.repo
    val vm = rememberLoad("node-$uuid") {
        coroutineScope {
            val n = async { repo.node(uuid) }
            val u = async { runCatching { repo.nodeUsers(uuid, Fmt.isoDay(7), Fmt.isoDay(0)).data.unwrap() }.getOrNull() }
            val nr = n.await()
            ApiResult(buildJsonObject { put("node", nr.data.unwrap()); put("users", u.await() ?: JsonNull) }, nr.fromCache, nr.cachedAt)
        }
    }
    val act = rememberAction()
    var dialog by remember { mutableStateOf<String?>(null) }
    val name = vm.data["node"]["name"].str ?: stringResource(R.string.node_title)
    val back = nav.currentBackStackEntry
    LaunchedEffect(back) { back?.savedStateHandle?.getStateFlow("reload", false)?.collect { if (it) { vm.load(); back.savedStateHandle["reload"] = false } } }
    Scaffold(topBar = {
        AppTopBar(name, onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { nav.navigate("nodeEdit/$uuid") }) { Icon(Icons.Default.Edit, stringResource(R.string.edit)) }
            var menu by remember { mutableStateOf(false) }
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.act_json)) }, onClick = { menu = false; NavPayload.json = vm.data["node"]; NavPayload.jsonTitle = name; nav.navigate("json") })
                DropdownMenuItem(text = { Text(stringResource(R.string.node_delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; dialog = "delete" })
            }
        })
    }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val n = d["node"]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Fmt.flag(n["countryCode"].str), style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n["name"].str ?: "", style = MaterialTheme.typography.titleLarge)
                            Text("${n["address"].str}${n["port"].long?.let { ":$it" } ?: ""}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusChip(nodeStatusText(n), nodeColor(n))
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (n["isDisabled"].bool == true) FilledTonalButton(onClick = { act.run { repo.nodeAction(uuid, "enable"); vm.load() } }) { Text(stringResource(R.string.act_enable)) }
                        else FilledTonalButton(onClick = { act.run { repo.nodeAction(uuid, "disable"); vm.load() } }) { Text(stringResource(R.string.act_disable)) }
                        FilledTonalButton(onClick = { dialog = "restart" }) { Icon(Icons.Default.RestartAlt, null); Text(stringResource(R.string.node_restart)) }
                        OutlinedButton(onClick = { dialog = "reset" }) { Text(stringResource(R.string.node_reset_traffic)) }
                    }
                }
                SectionCard(stringResource(R.string.node_info)) {
                    InfoRow(stringResource(R.string.node_users_online), (n["usersOnline"].long ?: 0).toString())
                    InfoRow(stringResource(R.string.node_status_msg), n["lastStatusMessage"].str)
                    InfoRow(stringResource(R.string.node_status_change), Fmt.dateTime(n["lastStatusChange"].str))
                    InfoRow(stringResource(R.string.node_xray), n["versions"]["xray"].str)
                    InfoRow(stringResource(R.string.node_node_ver), n["versions"]["node"].str)
                    InfoRow(stringResource(R.string.node_xray_uptime), Fmt.uptime(n["xrayUptime"].double))
                    InfoRow(stringResource(R.string.node_provider), n["provider"]["name"].str)
                    InfoRow(stringResource(R.string.node_tags), n["tags"].list().joinToString { it.str ?: "" }.ifBlank { null })
                    InfoRow(stringResource(R.string.node_note), n["note"].str)
                    InfoRow("UUID", n["uuid"].str, mono = true, onCopy = true)
                }
                SectionCard(stringResource(R.string.node_traffic)) {
                    val used = n["trafficUsedBytes"].double ?: 0.0
                    val limit = n["trafficLimitBytes"].double ?: 0.0
                    InfoRow(stringResource(R.string.node_traffic_used), Fmt.bytes(used) + if (limit > 0) " / " + Fmt.bytes(limit) else "")
                    if (limit > 0) GradientBar(progress = { (used / limit).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    InfoRow(stringResource(R.string.node_reset_day), n["trafficResetDay"].long?.toString())
                    InfoRow(stringResource(R.string.node_notify), n["notifyPercent"].long?.toString())
                    InfoRow(stringResource(R.string.node_multiplier), n["consumptionMultiplier"].double?.toString())
                }
                val sys = n["system"]
                if (sys is JsonObject) SectionCard(stringResource(R.string.node_system)) {
                    InfoRow("OS", listOfNotNull(sys["info"]["platform"].str, sys["info"]["release"].str, sys["info"]["arch"].str).joinToString(" "))
                    InfoRow("CPU", "${sys["info"]["cpuModel"].str ?: ""} × ${sys["info"]["cpus"].long ?: "?"}")
                    val mt = sys["info"]["memoryTotal"].double; val mu = sys["stats"]["memoryUsed"].double
                    InfoRow("RAM", "${Fmt.bytes(mu)} / ${Fmt.bytes(mt)}")
                    if (mt != null && mu != null && mt > 0) GradientBar(progress = { (mu / mt).toFloat() }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    InfoRow("Load avg", sys["stats"]["loadAvg"].list().joinToString(" ") { "%.2f".format(it.double ?: 0.0) })
                    InfoRow(stringResource(R.string.dash_uptime), Fmt.uptime(sys["stats"]["uptime"].double))
                    InfoRow("Hostname", sys["info"]["hostname"].str)
                }
                SectionCard(stringResource(R.string.node_profile)) {
                    InfoRow("Profile", n["configProfile"]["activeConfigProfileUuid"].str, mono = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        n["configProfile"]["activeInbounds"].list().forEach { ib -> AssistChip(onClick = {}, label = { Text("${ib["tag"].str} · ${ib["type"].str}${ib["port"].long?.let { ":$it" } ?: ""}") }) }
                    }
                }
                val ips = n["ips"].list()
                if (ips.isNotEmpty()) SectionCard(stringResource(R.string.node_ips)) { ips.forEach { InfoRow(it["status"].str ?: "", it["ip"].str, mono = true, onCopy = true) } }
                val top = d["users"]["topUsers"].list()
                if (top.isNotEmpty()) SectionCard(stringResource(R.string.node_top_users)) {
                    val sp = d["users"]["sparklineData"].list().map { it.double ?: 0.0 }
                    if (sp.isNotEmpty()) BarChart(sp, d["users"]["categories"].list().map { (it.str ?: "").takeLast(5) })
                    top.forEach { t -> Row(Modifier.fillMaxWidth().padding(top = 3.dp)) { Text(t["username"].str ?: "", Modifier.weight(1f)); Text(Fmt.bytes(t["total"].double)) } }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    when (dialog) {
        "restart" -> ConfirmDialog(stringResource(R.string.node_restart), stringResource(R.string.node_restart_q), onDismiss = { dialog = null }) { act.run { repo.nodeAction(uuid, "restart"); vm.load() } }
        "reset" -> ConfirmDialog(stringResource(R.string.node_reset_traffic), stringResource(R.string.node_reset_q), onDismiss = { dialog = null }) { act.run { repo.nodeAction(uuid, "reset-traffic"); vm.load() } }
        "delete" -> ConfirmDialog(stringResource(R.string.node_delete), stringResource(R.string.node_delete_q, name), stringResource(R.string.delete), onDismiss = { dialog = null }) {
            act.run { repo.deleteNode(uuid); nav.popBackStack() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NodeEditScreen(nav: NavHostController, uuid: String) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val vm = rememberLoad("node-edit-$uuid") {
        coroutineScope {
            val n = async { repo.node(uuid) }
            val p = async { runCatching { repo.configProfiles().data.unwrap() }.getOrNull() }
            ApiResult(buildJsonObject { put("node", n.await().data.unwrap()); put("profiles", p.await() ?: JsonNull) })
        }
    }
    val act = rememberAction()
    Scaffold(topBar = { AppTopBar(stringResource(R.string.ne_title), onBack = { nav.popBackStack() }) }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val n = d["node"]
            var name by remember { mutableStateOf(n["name"].str ?: "") }
            var address by remember { mutableStateOf(n["address"].str ?: "") }
            var port by remember { mutableStateOf(n["port"].long?.toString() ?: "") }
            var country by remember { mutableStateOf(n["countryCode"].str ?: "") }
            var tracking by remember { mutableStateOf(n["isTrafficTrackingActive"].bool ?: false) }
            var limitGb by remember { mutableStateOf(Fmt.bytesToGb(n["trafficLimitBytes"].long)) }
            var resetDay by remember { mutableStateOf(n["trafficResetDay"].long?.toString() ?: "") }
            var notify by remember { mutableStateOf(n["notifyPercent"].long?.toString() ?: "") }
            var mult by remember { mutableStateOf(n["consumptionMultiplier"].double?.toString() ?: "1") }
            var tags by remember { mutableStateOf(n["tags"].list().joinToString(", ") { it.str ?: "" }) }
            var note by remember { mutableStateOf(n["note"].str ?: "") }
            var proxy by remember { mutableStateOf(n["proxyUrl"].str ?: "") }
            var profile by remember { mutableStateOf(n["configProfile"]["activeConfigProfileUuid"].str) }
            var inbounds by remember { mutableStateOf(n["configProfile"]["activeInbounds"].list().mapNotNull { it["uuid"].str }.toSet()) }
            val profiles = d["profiles"]["configProfiles"].list()
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding()) {
                @Composable fun tf(v: String, set: (String) -> Unit, label: Int, kb: KeyboardType = KeyboardType.Text) {
                    OutlinedTextField(v, set, label = { Text(stringResource(label)) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), keyboardOptions = KeyboardOptions(keyboardType = kb))
                }
                tf(name, { name = it }, R.string.ne_name)
                tf(address, { address = it }, R.string.node_address)
                tf(port, { port = it.filter(Char::isDigit) }, R.string.node_port, KeyboardType.Number)
                tf(country, { country = it.uppercase().take(2) }, R.string.ne_country)
                Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.ne_tracking), Modifier.weight(1f)); Switch(tracking, { tracking = it }) }
                tf(limitGb, { limitGb = it }, R.string.ne_limit_gb, KeyboardType.Decimal)
                tf(resetDay, { resetDay = it.filter(Char::isDigit) }, R.string.ne_reset_day, KeyboardType.Number)
                tf(notify, { notify = it.filter(Char::isDigit) }, R.string.ne_notify, KeyboardType.Number)
                tf(mult, { mult = it }, R.string.ne_mult, KeyboardType.Decimal)
                tf(tags, { tags = it.uppercase() }, R.string.ne_tags)
                tf(proxy, { proxy = it }, R.string.ne_proxy)
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.node_note)) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                DropdownField(stringResource(R.string.ne_profile), profiles, profiles.firstOrNull { it["uuid"].str == profile }, { it["name"].str ?: "" }, { profile = it["uuid"].str; inbounds = it["inbounds"].list().mapNotNull { i -> i["uuid"].str }.toSet() })
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ne_inbounds), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    profiles.firstOrNull { it["uuid"].str == profile }?.get("inbounds").list().forEach { ib ->
                        val iu = ib["uuid"].str ?: return@forEach
                        FilterChip(iu in inbounds, { inbounds = if (iu in inbounds) inbounds - iu else inbounds + iu }, { Text("${ib["tag"].str} (${ib["type"].str})") })
                    }
                }
                Spacer(Modifier.height(16.dp))
                GradientButton(modifier = Modifier.fillMaxWidth(), enabled = !act.busy, onClick = {
                    val body = buildJsonObject {
                        put("uuid", uuid); put("name", name.trim()); put("address", address.trim())
                        port.toIntOrNull()?.let { put("port", it) }
                        if (country.length == 2) put("countryCode", country)
                        put("isTrafficTrackingActive", tracking)
                        Fmt.gbToBytes(limitGb)?.let { put("trafficLimitBytes", it) } ?: put("trafficLimitBytes", 0)
                        resetDay.toIntOrNull()?.let { put("trafficResetDay", it) }
                        notify.toIntOrNull()?.let { put("notifyPercent", it) }
                        mult.replace(',', '.').toDoubleOrNull()?.let { put("consumptionMultiplier", it) }
                        put("tags", JsonArray(tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { JsonPrimitive(it) }))
                        put("note", note.ifBlank { null }?.let { JsonPrimitive(it) } ?: JsonNull)
                        put("proxyUrl", proxy.ifBlank { null }?.let { JsonPrimitive(it) } ?: JsonNull)
                        if (profile != null) put("configProfile", jsonOf("activeConfigProfileUuid" to profile, "activeInbounds" to inbounds.toList()))
                    }
                    act.run(ctx.getString(R.string.ue_saved)) {
                        repo.updateNode(body)
                        nav.previousBackStackEntry?.savedStateHandle?.set("reload", true)
                        nav.popBackStack()
                    }
                }) { Text(stringResource(R.string.save)) }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
