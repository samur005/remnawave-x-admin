package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.data.Repo
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.util.Fmt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

class UsersVm : ViewModel() {
    lateinit var repo: Repo
    val ready: Boolean get() = ::repo.isInitialized
    val items = mutableStateListOf<JsonObject>()
    var total by mutableIntStateOf(0)
    var search by mutableStateOf("")
    var status by mutableStateOf<String?>(null)
    var sort by mutableStateOf("id")
    var loading by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var fromCache by mutableStateOf(0L)
    val selected = mutableStateListOf<Long>()
    private var job: Job? = null
    private val pageSize = 50

    fun reload(debounce: Boolean = false, pull: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch(com.samur005.rwxadmin.util.CrashLog.handler) {
            if (debounce) delay(400)
            if (pull) refreshing = true
            loading = true; error = null
            try {
                val r = repo.users(0, pageSize, search, status, sort, desc = sort != "username")
                val u = r.data.unwrap()
                items.clear(); items.addAll(u["users"].list().mapNotNull { it.obj })
                total = u["total"].int ?: items.size
                fromCache = if (r.fromCache) r.cachedAt else 0L
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { error = e.toRussian() }
            loading = false; refreshing = false
        }
    }

    fun more() {
        if (loading || items.size >= total) return
        job = viewModelScope.launch(com.samur005.rwxadmin.util.CrashLog.handler) {
            loading = true
            try {
                val u = repo.users(items.size, pageSize, search, status, sort, desc = sort != "username").data.unwrap()
                items.addAll(u["users"].list().mapNotNull { it.obj })
                total = u["total"].int ?: total
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { error = e.toRussian() }
            loading = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun UsersScreen(nav: NavHostController) {
    val c = LocalContext.current.container
    val vm: UsersVm = viewModel()
    LaunchedEffect(Unit) { if (!vm.ready) { vm.repo = c.repo; vm.reload() } }
    val act = rememberAction()
    val backEntry = nav.currentBackStackEntry
    LaunchedEffect(backEntry) { backEntry?.savedStateHandle?.getStateFlow("reload", false)?.collect { if (it) { vm.reload(); backEntry.savedStateHandle["reload"] = false } } }
    val listState = rememberLazyListState()
    val atEnd by remember { derivedStateOf { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= vm.items.size - 5 } ?: false } }
    LaunchedEffect(atEnd) { if (atEnd) vm.more() }
    var dialog by remember { mutableStateOf<String?>(null) }
    val sel = vm.selected

    Scaffold(
        topBar = {
            if (sel.isEmpty()) PanelSwitcherTitle(nav, stringResource(R.string.users_title))
            else TopAppBar(
                title = { Text(stringResource(R.string.users_selected, sel.size)) },
                navigationIcon = { IconButton(onClick = { sel.clear() }) { Icon(Icons.Default.Close, null) } },
                actions = {
                    IconButton(onClick = { sel.clear(); sel.addAll(vm.items.mapNotNull { it["id"].long }) }) { Icon(Icons.Default.SelectAll, stringResource(R.string.select_all)) }
                    var menu by remember { mutableStateOf(false) }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null) }
                    DropdownMenu(menu, { menu = false }) {
                        val ids = sel.toList()
                        fun bulk(path: String, body: JsonObject) { menu = false; act.run { c.repo.bulk(path, body); sel.clear(); vm.reload() } }
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_enable)) }, leadingIcon = { Icon(Icons.Default.PlayArrow, null) }, onClick = { bulk("update", jsonOf("userIds" to ids, "fields" to jsonOf("status" to "ACTIVE"))) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_disable)) }, leadingIcon = { Icon(Icons.Default.Pause, null) }, onClick = { bulk("update", jsonOf("userIds" to ids, "fields" to jsonOf("status" to "DISABLED"))) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_reset)) }, leadingIcon = { Icon(Icons.Default.RestartAlt, null) }, onClick = { bulk("reset-traffic", jsonOf("userIds" to ids)) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_revoke)) }, leadingIcon = { Icon(Icons.Default.Autorenew, null) }, onClick = { bulk("revoke-subscription", jsonOf("userIds" to ids)) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_extend)) }, leadingIcon = { Icon(Icons.Default.Event, null) }, onClick = { menu = false; dialog = "extend" })
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_squads)) }, leadingIcon = { Icon(Icons.Default.Groups, null) }, onClick = { menu = false; dialog = "squads" })
                        DropdownMenuItem(text = { Text(stringResource(R.string.bulk_delete), color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; dialog = "delete" })
                    }
                },
            )
        },
        floatingActionButton = { if (sel.isEmpty()) FloatingActionButton(onClick = { nav.navigate("userEdit/0") }) { Icon(Icons.Default.PersonAdd, stringResource(R.string.users_create)) } },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(
                vm.search, { vm.search = it; vm.reload(debounce = true) },
                placeholder = { Text(stringResource(R.string.users_search)) }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { SortMenu(vm.sort) { vm.sort = it; vm.reload() } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(vm.status == null, { vm.status = null; vm.reload() }, { Text(stringResource(R.string.users_all)) })
                listOf("ACTIVE", "DISABLED", "LIMITED", "EXPIRED").forEach { s ->
                    FilterChip(vm.status == s, { vm.status = if (vm.status == s) null else s; vm.reload() }, { Text(Fmt.STATUS_RU[s]!!) })
                }
            }
            if (vm.fromCache > 0) OfflineBanner(vm.fromCache)
            vm.error?.let { if (vm.items.isEmpty()) { ErrorView(it) { vm.reload() }; return@Column } }
            Text(stringResource(R.string.users_total, vm.total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            PullToRefreshBox(vm.refreshing, { vm.reload(pull = true) }, Modifier.fillMaxSize()) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(vm.items, key = { it["id"].long ?: it.hashCode().toLong() }) { u ->
                        val id = u["id"].long ?: 0
                        UserRow(u, id in sel, Modifier.combinedClickable(
                            onClick = { if (sel.isNotEmpty()) { if (id in sel) sel.remove(id) else sel.add(id) } else nav.navigate("user/$id") },
                            onLongClick = { if (id in sel) sel.remove(id) else sel.add(id) },
                        ))
                    }
                    if (vm.loading) item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
    val ids = sel.toList()
    when (dialog) {
        "extend" -> NumberDialog(stringResource(R.string.extend_title), stringResource(R.string.extend_days), onDismiss = { dialog = null }) { d ->
            act.run { c.repo.bulk("extend-expiration-date", jsonOf("userIds" to ids, "extendDays" to d)); sel.clear(); vm.reload() }
        }
        "delete" -> ConfirmDialog(stringResource(R.string.bulk_delete), stringResource(R.string.bulk_delete_q, ids.size), stringResource(R.string.delete), onDismiss = { dialog = null }) {
            act.run { c.repo.bulk("delete", jsonOf("userIds" to ids)); sel.clear(); vm.reload() }
        }
        "squads" -> SquadPickerDialog(emptySet(), onDismiss = { dialog = null }) { uuids ->
            act.run { c.repo.bulk("update-squads", jsonOf("userIds" to ids, "activeInternalSquads" to uuids.toList())); sel.clear(); vm.reload() }
        }
    }
}

@Composable
private fun SortMenu(current: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Default.Sort, null) }
    DropdownMenu(open, { open = false }) {
        listOf("id" to R.string.sort_created, "usedTrafficBytes" to R.string.sort_traffic, "expireAt" to R.string.sort_expire,
            "userTraffic.onlineAt" to R.string.sort_online, "username" to R.string.sort_name).forEach { (k, l) ->
            DropdownMenuItem(text = { Text(stringResource(l)) }, onClick = { open = false; onPick(k) }, leadingIcon = { if (k == current) Icon(Icons.Default.Check, null) })
        }
    }
}

@Composable
fun UserRow(u: JsonObject, selected: Boolean, modifier: Modifier) {
    val status = u["status"].str
    val used = u["userTraffic"]["usedTrafficBytes"].double ?: u["usedTrafficBytes"].double ?: 0.0
    val limit = u["trafficLimitBytes"].double ?: 0.0
    GlassListItem(
        modifier = modifier,
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        leadingContent = { if (selected) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) else StatusDot(statusColor(status), 12) },
        headlineContent = { Text(u["username"].str ?: "?", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                Text(
                    "${Fmt.bytes(used)} / ${if (limit > 0) Fmt.bytes(limit) else "∞"} · до ${Fmt.date(u["expireAt"].str)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (limit > 0) GradientBar(progress = { (used / limit).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                StatusChip(Fmt.STATUS_RU[status] ?: (status ?: ""), statusColor(status))
                Text(Fmt.relative(u["userTraffic"]["onlineAt"].str), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

/** Multi-select of internal squads (loaded from /api/internal-squads). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SquadPickerDialog(initial: Set<String>, onDismiss: () -> Unit, onConfirm: (Set<String>) -> Unit) {
    val repo = LocalContext.current.container.repo
    val vm = rememberLoad("squads-picker") { repo.internalSquads() }
    var sel by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(stringResource(R.string.squads_pick)) },
        text = {
            Box(Modifier.heightIn(max = 420.dp)) {
                StateView(vm) { d ->
                    val squads = d.unwrap()["internalSquads"].list()
                    LazyColumn {
                        items(squads) { s ->
                            val u = s["uuid"].str ?: return@items
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(u in sel, { sel = if (it) sel + u else sel - u })
                                Column {
                                    Text(s["name"].str ?: u)
                                    Text("инбаундов: ${s["info"]["inboundsCount"].long ?: 0} · участников: ${s["info"]["membersCount"].long ?: 0}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm(sel) }) { Text(stringResource(R.string.apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
