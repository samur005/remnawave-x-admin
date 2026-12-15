package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelSwitcherTitle(nav: NavHostController, title: String) {
    val ctx = LocalContext.current
    val store = ctx.container.store
    val panels by store.panels.collectAsState()
    val activeId by store.activeId.collectAsState()
    val active = panels.firstOrNull { it.id == activeId } ?: panels.firstOrNull()
    var open by remember { mutableStateOf(false) }
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { open = true }) {
                Image(painterResource(R.drawable.app_logo), null, Modifier.size(36.dp).glass(RoundedCornerShape(11.dp), elevation = 8.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(active?.name ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Icon(Icons.Default.ArrowDropDown, stringResource(R.string.panel_switch))
            }
            DropdownMenu(open, { open = false }) {
                panels.forEach { p ->
                    DropdownMenuItem(
                        text = { Text(p.name) }, onClick = { open = false; store.setActive(p.id) },
                        leadingIcon = { if (p.id == active?.id) Icon(Icons.Default.Check, null) },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text(stringResource(R.string.panel_manage)) }, onClick = { open = false; nav.navigate("panels") }, leadingIcon = { Icon(Icons.Default.Settings, null) })
            }
        },        colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    )
}

@Composable
fun DashboardScreen(nav: NavHostController) {
    val repo = LocalContext.current.container.repo
    val vm = rememberLoad("dash") {
        coroutineScope {
            val s = async { repo.stats() }
            val b = async { runCatching { repo.bandwidth() }.getOrNull() }
            val n = async { runCatching { repo.nodes() }.getOrNull() }
            val c = async { runCatching { repo.nodesStats() }.getOrNull() }
            val m = async { runCatching { repo.metadata() }.getOrNull() }
            val st = s.await()
            ApiResult(buildJsonObject {
                put("stats", st.data.unwrap()); put("bw", b.await()?.data?.unwrap() ?: JsonNull)
                put("nodes", n.await()?.data?.unwrap() ?: JsonNull); put("chart", c.await()?.data?.unwrap() ?: JsonNull)
                put("meta", m.await()?.data?.unwrap() ?: JsonNull)
            }, st.fromCache, st.cachedAt)
        }
    }
    Scaffold(topBar = { PanelSwitcherTitle(nav, stringResource(R.string.dash_title)) }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d -> DashboardContent(nav, d) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardContent(nav: NavHostController, d: JsonElement) {
    val s = d["stats"]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
        run {
            val nodesL = d["nodes"].list()
            val onl = nodesL.count { it["isConnected"].bool == true }
            val host0 = s["panelHost"]
            val rT = host0["ram"]["total"].double ?: s["memory"]["total"].double
            val rU = host0["ram"]["used"].double ?: s["memory"]["used"].double
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    GradientRing(if (nodesL.isEmpty()) 0f else onl.toFloat() / nodesL.size, Modifier.size(104.dp), stroke = 11.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(onl.toString() + "/" + nodesL.size, style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.dash_hero_nodes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text((s["users"]["totalUsers"].long ?: 0).toString(), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                        Text(stringResource(R.string.dash_users), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlowDot(statusColor("ACTIVE"), 8.dp, pulse = true)
                            Text(" " + (s["onlineStats"]["onlineNow"].long ?: 0) + " " + stringResource(R.string.dash_online_now).lowercase(), style = MaterialTheme.typography.labelLarge)
                        }
                        if (rT != null && rU != null && rT > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.dash_hero_ram) + " · " + ((rU / rT) * 100).toInt() + "%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            GradientBar(progress = { (rU / rT).toFloat() }, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        val tileMod = Modifier.padding(5.dp)
        Row(Modifier.padding(horizontal = 10.dp)) {
            StatTile(stringResource(R.string.dash_users), (s["users"]["totalUsers"].long ?: 0).toString(), tileMod.weight(1f), Icons.Default.People)
            StatTile(stringResource(R.string.dash_online_now), (s["onlineStats"]["onlineNow"].long ?: 0).toString(), tileMod.weight(1f), Icons.Default.Wifi, statusColor("ACTIVE"))
        }
        Row(Modifier.padding(horizontal = 10.dp)) {
            val nodes = d["nodes"].list()
            val online = nodes.count { it["isConnected"].bool == true }
            StatTile(stringResource(R.string.dash_nodes_online), "$online / ${nodes.size}", tileMod.weight(1f), Icons.Default.Dns, if (online == nodes.size) statusColor("ACTIVE") else statusColor("LIMITED"))
            StatTile(stringResource(R.string.dash_traffic_total), Fmt.bytes(s["nodes"]["totalBytesLifetime"].str), tileMod.weight(1f), Icons.Default.SwapVert)
        }
        Row(Modifier.padding(horizontal = 10.dp)) {
            StatTile(stringResource(R.string.dash_online_day), (s["onlineStats"]["lastDay"].long ?: 0).toString(), tileMod.weight(1f))
            StatTile(stringResource(R.string.dash_online_week), (s["onlineStats"]["lastWeek"].long ?: 0).toString(), tileMod.weight(1f))
            StatTile(stringResource(R.string.dash_never), (s["onlineStats"]["neverOnline"].long ?: 0).toString(), tileMod.weight(1f))
        }
        val counts = s["users"]["statusCounts"].obj
        if (!counts.isNullOrEmpty()) SectionCard(stringResource(R.string.dash_statuses)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                counts.forEach { (k, v) -> StatusChip("${Fmt.STATUS_RU[k] ?: k}: ${v.long ?: 0}", statusColor(k)) }
            }
        }
        // 7-day chart
        val chart = d["chart"]["lastSevenDays"].list()
        if (chart.isNotEmpty()) SectionCard(stringResource(R.string.dash_chart_7d)) {
            val byDate = chart.groupBy { it["date"].str ?: "" }.toSortedMap()
            BarChart(byDate.values.map { l -> l.sumOf { it["totalBytes"].double ?: 0.0 } }, byDate.keys.map { it.takeLast(5) })
        }
        val bw = d["bw"].obj
        if (bw != null) SectionCard(stringResource(R.string.dash_bandwidth)) {
            listOf("bandwidthLastTwoDays" to R.string.period_2d, "bandwidthLastSevenDays" to R.string.period_7d, "bandwidthLast30Days" to R.string.period_30d,
                "bandwidthCalendarMonth" to R.string.period_month, "bandwidthCurrentYear" to R.string.period_year).forEach { (k, l) ->
                val p = bw[k] ?: return@forEach
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(l), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Fmt.bytes(p["current"].str), style = MaterialTheme.typography.bodyMedium)
                    val diff = p["difference"].str
                    if (diff != null) Text("  " + diff, style = MaterialTheme.typography.labelSmall, color = if (diff.startsWith("-")) statusColor("EXPIRED") else statusColor("ACTIVE"))
                }
            }
        }
        // nodes summary
        val nodes = d["nodes"].list()
        if (nodes.isNotEmpty()) SectionCard(stringResource(R.string.dash_nodes), action = { TextButton(onClick = { nav.navigate("nodes") }) { Text("→") } }) {
            nodes.forEach { n ->
                Row(Modifier.fillMaxWidth().clickable { nav.navigate("node/" + n["uuid"].str) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlowDot(nodeColor(n), 9.dp, pulse = n["isConnected"].bool == true)
                    Spacer(Modifier.width(8.dp))
                    Text(Fmt.flag(n["countryCode"].str) + " " + (n["name"].str ?: ""), Modifier.weight(1f))
                    Text("👤 " + (n["usersOnline"].long ?: 0), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(8.dp))
                    Text(Fmt.bytes(n["trafficUsedBytes"].double), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val host = s["panelHost"]
        SectionCard(stringResource(R.string.dash_panel_host)) {
            InfoRow(stringResource(R.string.dash_version), d["meta"]["version"].str)
            InfoRow("OS", host["os"].str)
            InfoRow(stringResource(R.string.dash_cpu), listOfNotNull(host["cpuModel"].str, s["cpu"]["cores"].long?.let { "$it ядер" }).joinToString(" · "))
            val ramT = host["ram"]["total"].double ?: s["memory"]["total"].double
            val ramU = host["ram"]["used"].double ?: s["memory"]["used"].double
            InfoRow(stringResource(R.string.dash_ram), "${Fmt.bytes(ramU)} / ${Fmt.bytes(ramT)}")
            if (ramT != null && ramU != null && ramT > 0) GradientBar(progress = { (ramU / ramT).toFloat() }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
            host["disk"].obj?.let { dk -> InfoRow(stringResource(R.string.dash_disk), "${Fmt.bytes(dk["used"].double)} / ${Fmt.bytes(dk["total"].double)}") }
            InfoRow(stringResource(R.string.dash_uptime), Fmt.uptime(s["uptime"].double))
        }
        Spacer(Modifier.height(16.dp))
    }
}

fun nodeColor(n: JsonElement?) = when {
    n["isDisabled"].bool == true -> statusColor("disabled")
    n["isConnected"].bool == true -> statusColor("online")
    n["isConnecting"].bool == true -> statusColor("connecting")
    else -> statusColor("offline")
}
