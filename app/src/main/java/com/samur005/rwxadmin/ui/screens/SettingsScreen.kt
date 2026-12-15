package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.BuildConfig
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.work.MonitorWorker

@Composable
fun SettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val c = ctx.container
    val s = c.settings
    val theme by s.theme.collectAsState()
    val lock by s.lockEnabled.collectAsState()
    var mon by remember { mutableStateOf(s.monitoringEnabled) }
    var interval by remember { mutableStateOf(s.monitorIntervalMin.toString()) }
    var nNodes by remember { mutableStateOf(s.notifyNodes) }
    var nExp by remember { mutableStateOf(s.notifyExpiry) }
    var expDays by remember { mutableStateOf(s.expiryDays.toString()) }
    var nTraf by remember { mutableStateOf(s.notifyTraffic) }
    var trafPct by remember { mutableStateOf(s.trafficPercent.toString()) }
    val act = rememberAction()
    DisposableEffect(Unit) {
        onDispose {
            interval.toIntOrNull()?.let { s.monitorIntervalMin = it.coerceAtLeast(15) }
            expDays.toIntOrNull()?.let { s.expiryDays = it }
            trafPct.toIntOrNull()?.let { s.trafficPercent = it.coerceIn(1, 100) }
            MonitorWorker.schedule(ctx)
        }
    }
    @Composable fun sw(label: String, hint: String?, v: Boolean, on: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label)
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(v, on)
        }
    }
    Scaffold(topBar = { AppTopBar(stringResource(R.string.settings_title), onBack = { nav.popBackStack() }) }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            SectionCard(stringResource(R.string.settings_theme)) {
                listOf("dark" to R.string.theme_dark, "light" to R.string.theme_light, "system" to R.string.theme_system, "dynamic" to R.string.theme_dynamic).forEach { (k, l) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(theme == k, { s.setTheme(k) }); Text(stringResource(l)) }
                }
            }
            SectionCard {
                sw(stringResource(R.string.settings_lock), stringResource(R.string.settings_lock_hint), lock) { s.setLock(it) }
            }
            SectionCard(stringResource(R.string.settings_mon)) {
                sw(stringResource(R.string.settings_mon), stringResource(R.string.settings_mon_hint), mon) { mon = it; s.monitoringEnabled = it }
                OutlinedTextField(interval, { interval = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.settings_interval)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                sw(stringResource(R.string.settings_n_nodes), null, nNodes) { nNodes = it; s.notifyNodes = it }
                sw(stringResource(R.string.settings_n_exp), null, nExp) { nExp = it; s.notifyExpiry = it }
                OutlinedTextField(expDays, { expDays = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.settings_exp_days)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                sw(stringResource(R.string.settings_n_traf), null, nTraf) { nTraf = it; s.notifyTraffic = it }
                OutlinedTextField(trafPct, { trafPct = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.settings_traf_pct)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = { MonitorWorker.runNow(ctx); act.toast(ctx.getString(R.string.settings_checked)) }) { Text(stringResource(R.string.settings_check_now)) }
            }
            SectionCard(stringResource(R.string.settings_about)) {
                InfoRow("RW-X", BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
                InfoRow("GitHub", "samur005/remnawave-x-admin", onCopy = true)
                TextButton(onClick = { nav.navigate("crashes") }) { Text(stringResource(R.string.crash_log_title)) }
                TextButton(onClick = { c.store.panels.value.forEach { c.api.clearCache(it.id) }; act.toast(ctx.getString(R.string.ep_ok)) }) { Text(stringResource(R.string.settings_clear_cache)) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
