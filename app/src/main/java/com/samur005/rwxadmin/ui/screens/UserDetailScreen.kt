package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.layout.*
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
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.NavPayload
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserDetailScreen(nav: NavHostController, id: Long) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val vm = rememberLoad("user-$id") {
        coroutineScope {
            val u = async { repo.user(id) }
            val h = async { runCatching { repo.userHwid(id).data.unwrap() }.getOrNull() }
            val us = async { runCatching { repo.userUsage(id, Fmt.isoDay(30), Fmt.isoDay(0)).data.unwrap() }.getOrNull() }
            val an = async { runCatching { repo.userAccessibleNodes(id).data.unwrap() }.getOrNull() }
            val hi = async { runCatching { repo.userSubHistory(id).data.unwrap() }.getOrNull() }
            val ur = u.await()
            ApiResult(buildJsonObject {
                put("user", ur.data.unwrap()); put("hwid", h.await() ?: JsonNull); put("usage", us.await() ?: JsonNull)
                put("nodes", an.await() ?: JsonNull); put("history", hi.await() ?: JsonNull)
            }, ur.fromCache, ur.cachedAt)
        }
    }
    val act = rememberAction()
    var dialog by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf(false) }
    val u = vm.data["user"]
    val name = u["username"].str ?: stringResource(R.string.user_title)
    // refresh after returning from edit
    val back = nav.currentBackStackEntry
    LaunchedEffect(back) { back?.savedStateHandle?.getStateFlow("reload", false)?.collect { if (it) { vm.load(); back.savedStateHandle["reload"] = false } } }

    Scaffold(topBar = {
        AppTopBar(name, onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { nav.navigate("userEdit/$id") }) { Icon(Icons.Default.Edit, stringResource(R.string.edit)) }
            var menu by remember { mutableStateOf(false) }
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.act_json)) }, onClick = { menu = false; NavPayload.json = u; NavPayload.jsonTitle = name; nav.navigate("json") }, leadingIcon = { Icon(Icons.Default.DataObject, null) })
                DropdownMenuItem(text = { Text(stringResource(R.string.act_delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; dialog = "delete" }, leadingIcon = { Icon(Icons.Default.Delete, null) })
            }
        })
    }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val user = d["user"]
            val status = user["status"].str
            val subUrl = user["subscriptionUrl"].str
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(user["username"].str ?: "", style = MaterialTheme.typography.headlineSmall)
                            Text("#${user["id"].long} · ${user["shortUuid"].str}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusChip(Fmt.STATUS_RU[status] ?: (status ?: ""), statusColor(status))
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (status == "DISABLED") FilledTonalButton(onClick = { act.run { repo.userAction(id, "enable"); vm.load() } }) { Icon(Icons.Default.PlayArrow, null); Text(stringResource(R.string.act_enable)) }
                        else FilledTonalButton(onClick = { act.run { repo.userAction(id, "disable"); vm.load() } }) { Icon(Icons.Default.Pause, null); Text(stringResource(R.string.act_disable)) }
                        FilledTonalButton(onClick = { dialog = "extend" }) { Icon(Icons.Default.Event, null); Text(stringResource(R.string.act_extend)) }
                        OutlinedButton(onClick = { dialog = "reset" }) { Text(stringResource(R.string.act_reset)) }
                        OutlinedButton(onClick = { dialog = "revoke" }) { Text(stringResource(R.string.act_revoke)) }
                    }
                }
                if (subUrl != null) SectionCard(stringResource(R.string.user_sub)) {
                    Text(subUrl, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row {
                        TextButton(onClick = { copyText(ctx, subUrl) }) { Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.copy)) }
                        TextButton(onClick = { qr = true }) { Icon(Icons.Default.QrCode, null); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.user_sub_qr)) }
                        TextButton(onClick = { shareText(ctx, subUrl) }) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.share)) }
                    }
                }
                SectionCard(stringResource(R.string.user_traffic)) {
                    val used = user["userTraffic"]["usedTrafficBytes"].double ?: 0.0
                    val limit = user["trafficLimitBytes"].double ?: 0.0
                    InfoRow(stringResource(R.string.user_used), Fmt.bytes(used) + " / " + (if (limit > 0) Fmt.bytes(limit) else "∞"))
                    if (limit > 0) LinearProgressIndicator(progress = { (used / limit).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    InfoRow(stringResource(R.string.user_lifetime), Fmt.bytes(user["userTraffic"]["lifetimeUsedTrafficBytes"].double))
                    InfoRow(stringResource(R.string.user_strategy), Fmt.STRATEGY_RU[user["trafficLimitStrategy"].str] ?: user["trafficLimitStrategy"].str)
                    InfoRow(stringResource(R.string.user_expire), Fmt.dateTime(user["expireAt"].str))
                    InfoRow(stringResource(R.string.user_days_left), Fmt.daysLeft(user["expireAt"].str)?.toString())
                    InfoRow(stringResource(R.string.user_online), Fmt.relative(user["userTraffic"]["onlineAt"].str))
                    InfoRow(stringResource(R.string.user_first), Fmt.dateTime(user["userTraffic"]["firstConnectedAt"].str))
                    InfoRow(stringResource(R.string.user_created), Fmt.dateTime(user["createdAt"].str))
                }
                val usage = d["usage"]
                val series = usage["sparklineData"].list().map { it.double ?: 0.0 }
                if (series.isNotEmpty()) SectionCard(stringResource(R.string.user_usage_30)) {
                    BarChart(series, usage["categories"].list().map { (it.str ?: "").takeLast(5) })
                    usage["topNodes"].list().forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(Fmt.flag(n["countryCode"].str) + " " + (n["name"].str ?: ""), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text(Fmt.bytes(n["total"].double), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                SectionCard(stringResource(R.string.user_squads)) {
                    val sq = user["activeInternalSquads"].list()
                    if (sq.isEmpty()) Text("—")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { sq.forEach { AssistChip(onClick = {}, label = { Text(it["name"].str ?: "") }) } }
                    InfoRow(stringResource(R.string.user_ext_squad), user["externalSquadUuid"].str)
                }
                val devices = d["hwid"]["devices"].list()
                SectionCard(stringResource(R.string.user_hwid) + " (${devices.size}/${user["hwidDeviceLimit"].long ?: "∞"})", action = {
                    if (devices.isNotEmpty()) TextButton(onClick = { dialog = "hwid-all" }) { Text(stringResource(R.string.user_hwid_delete_all)) }
                }) {
                    if (devices.isEmpty()) Text("—")
                    devices.forEach { dv ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(listOfNotNull(dv["platform"].str, dv["osVersion"].str, dv["deviceModel"].str).joinToString(" · ").ifBlank { dv["hwid"].str ?: "" })
                                Text("${dv["hwid"].str} · ${dv["requestIp"].str ?: ""} · ${Fmt.dateTime(dv["updatedAt"].str)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { act.run { repo.deleteHwid(id, dv["hwid"].str ?: ""); vm.load() } }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                        }
                    }
                }
                val nodes = d["nodes"]["activeNodes"].list().ifEmpty { d["nodes"].mainList() ?: emptyList() }
                if (nodes.isNotEmpty()) SectionCard(stringResource(R.string.user_nodes)) {
                    nodes.forEach { n -> Text(Fmt.flag(n["countryCode"].str) + " " + (n["nodeName"].str ?: n["name"].str ?: ""), style = MaterialTheme.typography.bodyMedium) }
                }
                SectionCard(stringResource(R.string.user_contacts)) {
                    InfoRow(stringResource(R.string.ue_desc), user["description"].str)
                    InfoRow(stringResource(R.string.ue_tag), user["tag"].str)
                    InfoRow(stringResource(R.string.ue_tg), user["telegramId"].long?.toString(), onCopy = true)
                    InfoRow(stringResource(R.string.ue_email), user["email"].str, onCopy = true)
                }
                SectionCard(stringResource(R.string.user_ident)) {
                    InfoRow("UUID", user["uuid"].str ?: user["vlessUuid"].str, mono = true, onCopy = true)
                    InfoRow("shortUuid", user["shortUuid"].str, mono = true, onCopy = true)
                    InfoRow("vlessUuid", user["vlessUuid"].str, mono = true, onCopy = true)
                    InfoRow("trojanPassword", user["trojanPassword"].str, mono = true, onCopy = true)
                    InfoRow("ssPassword", user["ssPassword"].str, mono = true, onCopy = true)
                }
                val hist = d["history"].mainList() ?: emptyList()
                if (hist.isNotEmpty()) SectionCard(stringResource(R.string.user_history)) {
                    hist.take(15).forEach { h ->
                        Text("${Fmt.dateTime(h["requestAt"].str ?: h["createdAt"].str)} · ${h["requestIp"].str ?: ""}", style = MaterialTheme.typography.labelMedium)
                        Text(h["userAgent"].str ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    when (dialog) {
        "extend" -> NumberDialog(stringResource(R.string.extend_title), stringResource(R.string.extend_days), onDismiss = { dialog = null }) { days ->
            act.run { repo.userAction(id, "extend", jsonOf("days" to days)); vm.load() }
        }
        "reset" -> ConfirmDialog(stringResource(R.string.act_reset), stringResource(R.string.act_reset_q), onDismiss = { dialog = null }) { act.run { repo.userAction(id, "reset-traffic"); vm.load() } }
        "revoke" -> ConfirmDialog(stringResource(R.string.act_revoke), stringResource(R.string.act_revoke_q), onDismiss = { dialog = null }) { act.run { repo.userAction(id, "revoke", JsonObject(emptyMap())); vm.load() } }
        "hwid-all" -> ConfirmDialog(stringResource(R.string.user_hwid_delete_all), "", onDismiss = { dialog = null }) { act.run { repo.deleteAllHwid(id); vm.load() } }
        "delete" -> ConfirmDialog(stringResource(R.string.act_delete), stringResource(R.string.act_delete_q, name), stringResource(R.string.delete), onDismiss = { dialog = null }) {
            act.run { repo.deleteUser(id); nav.previousBackStackEntry?.savedStateHandle?.set("reload", true); nav.popBackStack() }
        }
    }
    val subUrl = u["subscriptionUrl"].str
    if (qr && subUrl != null) QrDialog(name, subUrl) { qr = false }
}
