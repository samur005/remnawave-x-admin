package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.data.Panel
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.common.*
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun PanelsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val store = ctx.container.store
    val panels by store.panels.collectAsState()
    val active by store.activeId.collectAsState()
    Scaffold(
        topBar = { AppTopBar(stringResource(R.string.panels), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate("panelEdit/new") }) { Icon(Icons.Default.Add, stringResource(R.string.panel_add)) } },
    ) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            items(panels, key = { it.id }) { p ->
                GlassListItem(
                    headlineContent = { Text(p.name) },
                    supportingContent = { Text(p.normalizedUrl()) },
                    leadingContent = { RadioButton(selected = p.id == (active ?: panels.first().id), onClick = { store.setActive(p.id) }) },
                    trailingContent = { IconButton(onClick = { nav.navigate("panelEdit/" + p.id) }) { Icon(Icons.Default.Edit, stringResource(R.string.edit)) } },
                    modifier = Modifier.clickable { store.setActive(p.id) },
                )
            }
        }
    }
}

@Composable
fun PanelEditScreen(id: String?, onBack: (() -> Unit)?, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val existing = remember(id) { c.store.panels.value.firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(existing?.name ?: "Remnawave X") }
    var url by remember { mutableStateOf(existing?.baseUrl ?: "https://") }
    var token by remember { mutableStateOf(existing?.token ?: "") }
    var bypass by remember { mutableStateOf(existing?.bypassProxyCheck ?: false) }
    var cookie by remember { mutableStateOf(existing?.cookie ?: "") }
    var headers by remember { mutableStateOf(existing?.extraHeaders ?: "") }
    var monitor by remember { mutableStateOf(existing?.monitor ?: true) }
    var showToken by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun build() = Panel(existing?.id ?: UUID.randomUUID().toString(), name.trim().ifBlank { "Panel" }, url.trim(), token.trim(), bypass, cookie, headers, monitor)

    Scaffold(topBar = {
        AppTopBar(stringResource(R.string.panel_edit), onBack = onBack, actions = {
            if (existing != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.panel_delete)) }
        })
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding()) {
            if (existing == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.app_logo), null, Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(stringResource(R.string.panel_welcome), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.panel_welcome_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.panel_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(url, { url = it }, label = { Text(stringResource(R.string.panel_url)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                token, { token = it }, label = { Text(stringResource(R.string.panel_token)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showToken = !showToken }) { Icon(if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility, null) } },
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.panel_bypass))
                    Text(stringResource(R.string.panel_bypass_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(bypass, { bypass = it })
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(cookie, { cookie = it }, label = { Text(stringResource(R.string.panel_cookie)) }, supportingText = { Text(stringResource(R.string.panel_cookie_hint)) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(headers, { headers = it }, label = { Text(stringResource(R.string.panel_headers)) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.panel_monitor), Modifier.weight(1f)); Switch(monitor, { monitor = it })
            }
            Spacer(Modifier.height(16.dp))
            Row {
                OutlinedButton(modifier = Modifier.weight(1f), enabled = !testing, onClick = {
                    testing = true; result = null
                    scope.launch(com.samur005.rwxadmin.util.CrashLog.handler) {
                        result = try {
                            val m = c.api.call(build(), "GET", "/api/system/metadata", useCache = false).data.unwrap()
                            ctx.getString(R.string.panel_ok, m["version"].str ?: "?")
                        } catch (e: Throwable) { e.toRussian() }
                        testing = false
                    }
                }) { Text(stringResource(R.string.panel_test), maxLines = 1, softWrap = false) }
                Spacer(Modifier.width(12.dp))
                GradientButton(modifier = Modifier.weight(1f), onClick = {
                    if (url.length < 8 || token.isBlank()) { result = ctx.getString(R.string.field_required); return@GradientButton }
                    val p = build(); c.store.upsert(p); c.store.setActive(p.id); onSaved()
                }) { Text(stringResource(R.string.panel_save), maxLines = 1, softWrap = false) }
            }
            if (testing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            result?.let { Text(it, Modifier.padding(top = 12.dp)) }
        }
    }
    if (confirmDelete && existing != null) ConfirmDialog(stringResource(R.string.panel_delete), existing.name, stringResource(R.string.delete), onDismiss = { confirmDelete = false }) {
        c.store.remove(existing.id); c.api.clearCache(existing.id); onSaved()
    }
}
