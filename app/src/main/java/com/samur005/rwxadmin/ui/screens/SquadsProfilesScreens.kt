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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.catalog.EndpointCatalog
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.NavPayload
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*

@Composable
fun SquadsScreen(nav: NavHostController) {
    val repo = LocalContext.current.container.repo
    val vm = rememberLoad("squads") { repo.internalSquads() }
    val back = nav.currentBackStackEntry
    LaunchedEffect(back) { back?.savedStateHandle?.getStateFlow("reload", false)?.collect { if (it) { vm.load(); back.savedStateHandle["reload"] = false } } }
    Scaffold(
        topBar = { AppTopBar(stringResource(R.string.squads_title), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate("squadEdit/new") }) { Icon(Icons.Default.Add, stringResource(R.string.squad_new)) } },
    ) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val list = d.unwrap()["internalSquads"].list()
            LazyColumn {
                items(list) { s ->
                    GlassListItem(
                        headlineContent = { Text(s["name"].str ?: "") },
                        supportingContent = {
                            Column {
                                Text(stringResource(R.string.squad_members, s["info"]["membersCount"].int ?: 0, s["info"]["inboundsCount"].int ?: 0))
                                val x = listOf("includeQwdtt" to "QWDTT", "includeAwg" to "AWG", "includeOlcrtc" to "OlcRTC", "includeAnytls" to "AnyTLS", "includeMieru" to "Mieru", "includeNaive" to "Naive")
                                    .filter { s[it.first].bool == true }.joinToString(" · ") { it.second }
                                if (x.isNotEmpty()) Text("X: $x", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        },
                        leadingContent = { Icon(Icons.Default.Groups, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { nav.navigate("squadEdit/" + s["uuid"].str) },
                    )
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SquadEditScreen(nav: NavHostController, uuid: String) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val isNew = uuid == "new"
    val vm = rememberLoad("squad-$uuid") {
        coroutineScope {
            val sq = async { if (isNew) null else repo.get("/api/internal-squads/$uuid").data.unwrap() }
            val ib = async { repo.configProfiles().data.unwrap() }
            val nodes = async { if (isNew) null else runCatching { repo.get("/api/internal-squads/$uuid/accessible-nodes").data.unwrap() }.getOrNull() }
            ApiResult(buildJsonObject { put("squad", sq.await() ?: JsonNull); put("profiles", ib.await()); put("nodes", nodes.await() ?: JsonNull) })
        }
    }
    val act = rememberAction()
    var dialog by remember { mutableStateOf<String?>(null) }
    Scaffold(topBar = {
        AppTopBar(stringResource(if (isNew) R.string.squad_new else R.string.squad_edit), onBack = { nav.popBackStack() }, actions = {
            if (!isNew) IconButton(onClick = { dialog = "delete" }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
        })
    }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val s = d["squad"]
            var name by remember { mutableStateOf(s["name"].str ?: "") }
            var inb by remember { mutableStateOf(s["inbounds"].list().mapNotNull { it["uuid"].str }.toSet()) }
            val xKeys = listOf("includeQwdtt" to "QWDTT", "includeAwg" to "AmneziaWG", "includeOlcrtc" to "OlcRTC", "includeAnytls" to "AnyTLS", "includeMieru" to "Mieru", "includeNaive" to "NaiveProxy")
            val x = remember { mutableStateMapOf<String, Boolean>().apply { xKeys.forEach { put(it.first, s[it.first].bool ?: false) } } }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.squad_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.squad_inbounds), style = MaterialTheme.typography.titleMedium)
                d["profiles"]["configProfiles"].list().forEach { p ->
                    Text(p["name"].str ?: "", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        p["inbounds"].list().forEach { ib ->
                            val iu = ib["uuid"].str ?: return@forEach
                            FilterChip(iu in inb, { inb = if (iu in inb) inb - iu else inb + iu }, { Text("${ib["tag"].str} · ${ib["type"].str}") })
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.squad_x), style = MaterialTheme.typography.titleMedium)
                xKeys.forEach { (k, l) -> Row(verticalAlignment = Alignment.CenterVertically) { Text(l, Modifier.weight(1f)); Switch(x[k] == true, { x[k] = it }) } }
                Spacer(Modifier.height(16.dp))
                GradientButton(modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank() && !act.busy, onClick = {
                    val body = buildJsonObject {
                        if (!isNew) put("uuid", uuid)
                        put("name", name.trim()); put("inbounds", JsonArray(inb.map { JsonPrimitive(it) }))
                        xKeys.forEach { (k, _) -> put(k, x[k] == true) }
                    }
                    act.run(ctx.getString(R.string.ue_saved)) {
                        repo.raw(if (isNew) "POST" else "PATCH", "/api/internal-squads", body = body)
                        nav.previousBackStackEntry?.savedStateHandle?.set("reload", true); nav.popBackStack()
                    }
                }) { Text(stringResource(R.string.save)) }
                if (!isNew) {
                    Spacer(Modifier.height(8.dp))
                    Row {
                        OutlinedButton(onClick = { act.run { repo.raw("POST", "/api/internal-squads/$uuid/bulk-actions/add-users"); vm.load() } }, Modifier.weight(1f)) { Text(stringResource(R.string.squad_add_all)) }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { dialog = "remove" }, Modifier.weight(1f)) { Text(stringResource(R.string.squad_remove_all)) }
                    }
                    val nodes = d["nodes"]["accessibleNodes"].list().ifEmpty { d["nodes"].mainList() ?: emptyList() }
                    if (nodes.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.squad_nodes), style = MaterialTheme.typography.titleMedium)
                        nodes.forEach { n -> Text(Fmt.flag(n["countryCode"].str) + " " + (n["nodeName"].str ?: n["name"].str ?: "")) }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
    val nm = vm.data["squad"]["name"].str ?: ""
    when (dialog) {
        "delete" -> ConfirmDialog(stringResource(R.string.delete), stringResource(R.string.squad_delete_q, nm), stringResource(R.string.delete), onDismiss = { dialog = null }) {
            act.run { repo.raw("DELETE", "/api/internal-squads/$uuid"); nav.previousBackStackEntry?.savedStateHandle?.set("reload", true); nav.popBackStack() }
        }
        "remove" -> ConfirmDialog(stringResource(R.string.squad_remove_all), nm, onDismiss = { dialog = null }) {
            act.run { repo.raw("DELETE", "/api/internal-squads/$uuid/bulk-actions/remove-users"); vm.load() }
        }
    }
}

@Composable
fun ProfilesScreen(nav: NavHostController) {
    val repo = LocalContext.current.container.repo
    val vm = rememberLoad("profiles") {
        coroutineScope {
            val p = async { repo.configProfiles() }
            val i = async { runCatching { repo.allInbounds().data.unwrap() }.getOrNull() }
            val pr = p.await()
            ApiResult(buildJsonObject { put("p", pr.data.unwrap()); put("i", i.await() ?: JsonNull) }, pr.fromCache, pr.cachedAt)
        }
    }
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(topBar = {
        AppTopBar(stringResource(R.string.profiles_title), onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { NavPayload.endpoint(); nav.navigate("endpoint/CreateConfigProfile") }) { Icon(Icons.Default.Add, null) }
        })
    }) { pad ->
        Column(Modifier.padding(pad)) {
            TabRow(tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.profiles_title)) })
                Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.profile_all_inbounds)) })
            }
            StateView(vm) { d ->
                LazyColumn {
                    if (tab == 0) items(d["p"]["configProfiles"].list()) { p ->
                        GlassListItem(
                            headlineContent = { Text(p["name"].str ?: "") },
                            supportingContent = { Text("инбаундов: ${p["inbounds"].list().size} · нод: ${p["nodes"].list().size}") },
                            leadingContent = { Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.clickable { nav.navigate("profile/" + p["uuid"].str) },
                        )
                    } else items(d["i"]["inbounds"].list()) { ib ->
                        GlassListItem(
                            headlineContent = { Text(ib["tag"].str ?: "") },
                            supportingContent = { Text(listOfNotNull(ib["type"].str, ib["network"].str, ib["security"].str, ib["port"].long?.let { ":$it" }).joinToString(" · ") + " · " + stringResource(R.string.profile_squads, ib["activeSquads"].list().size)) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDetailScreen(nav: NavHostController, uuid: String) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val vm = rememberLoad("profile-$uuid") { repo.get("/api/config-profiles/$uuid/computed-config") }
    val act = rememberAction()
    var del by remember { mutableStateOf(false) }
    val p = vm.data.let { it?.unwrap() }
    Scaffold(topBar = {
        AppTopBar(p["name"].str ?: stringResource(R.string.profiles_title), onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = {
                val raw = runCatching { repo.panel() }.getOrNull()
                if (raw != null) {
                    // edit via schema form with the stored (not computed) config
                    act.run(null) {
                        val stored = repo.get("/api/config-profiles/$uuid").data.unwrap().obj
                        val ep = EndpointCatalog.byId(ctx, "UpdateConfigProfile")
                        NavPayload.endpoint(prefill = prefillFor(ep?.body, stored)) { vm.load() }
                        nav.navigate("endpoint/UpdateConfigProfile")
                    }
                }
            }) { Icon(Icons.Default.Edit, stringResource(R.string.profile_edit_cfg)) }
            IconButton(onClick = { del = true }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
        })
    }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val pr = d.unwrap()
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                SectionCard(stringResource(R.string.profile_inbounds)) {
                    pr["inbounds"].list().forEach { ib -> InfoRow(ib["tag"].str ?: "", listOfNotNull(ib["type"].str, ib["network"].str, ib["security"].str, ib["port"].long?.toString()).joinToString(" · ")) }
                }
                SectionCard(stringResource(R.string.profile_nodes)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { pr["nodes"].list().forEach { n -> AssistChip(onClick = { nav.navigate("node/" + n["uuid"].str) }, label = { Text(Fmt.flag(n["countryCode"].str) + " " + (n["name"].str ?: "")) }) } }
                }
                SectionCard(stringResource(R.string.profile_config)) {
                    JsonView(pr["config"] ?: JsonNull, lazy = false, rootLabel = "config")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (del) ConfirmDialog(stringResource(R.string.delete), p["name"].str ?: "", stringResource(R.string.delete), onDismiss = { del = false }) {
        act.run { repo.raw("DELETE", "/api/config-profiles/$uuid"); nav.popBackStack() }
    }
}
