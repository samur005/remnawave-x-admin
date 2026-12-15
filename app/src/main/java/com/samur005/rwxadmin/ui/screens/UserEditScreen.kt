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
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserEditScreen(nav: NavHostController, id: Long) {
    val ctx = LocalContext.current
    val repo = ctx.container.repo
    val isNew = id == 0L
    val vm = rememberLoad("user-edit-$id") {
        coroutineScope {
            val u = async { if (isNew) null else repo.user(id) }
            val sq = async { runCatching { repo.internalSquads().data.unwrap() }.getOrNull() }
            val ex = async { runCatching { repo.externalSquads().data.unwrap() }.getOrNull() }
            ApiResult(buildJsonObject {
                put("user", u.await()?.data?.unwrap() ?: JsonNull); put("squads", sq.await() ?: JsonNull); put("ext", ex.await() ?: JsonNull)
            })
        }
    }
    val act = rememberAction()
    Scaffold(topBar = { AppTopBar(stringResource(if (isNew) R.string.ue_new else R.string.ue_edit), onBack = { nav.popBackStack() }) }) { pad ->
        StateView(vm, Modifier.padding(pad)) { d ->
            val u = d["user"].obj
            var username by remember { mutableStateOf(u["username"].str ?: "") }
            var status by remember { mutableStateOf(u["status"].str?.takeIf { it == "DISABLED" } ?: "ACTIVE") }
            var limitGb by remember { mutableStateOf(Fmt.bytesToGb(u["trafficLimitBytes"].long)) }
            var strategy by remember { mutableStateOf(u["trafficLimitStrategy"].str ?: "NO_RESET") }
            var expire by remember { mutableStateOf(Fmt.parse(u["expireAt"].str) ?: Instant.now().plus(30, ChronoUnit.DAYS)) }
            var hwid by remember { mutableStateOf(u["hwidDeviceLimit"].long?.toString() ?: "") }
            var desc by remember { mutableStateOf(u["description"].str ?: "") }
            var tag by remember { mutableStateOf(u["tag"].str ?: "") }
            var tg by remember { mutableStateOf(u["telegramId"].long?.toString() ?: "") }
            var email by remember { mutableStateOf(u["email"].str ?: "") }
            var squads by remember { mutableStateOf(u["activeInternalSquads"].list().mapNotNull { it["uuid"].str }.toSet()) }
            var ext by remember { mutableStateOf(u["externalSquadUuid"].str) }
            var datePicker by remember { mutableStateOf(false) }

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding()) {
                OutlinedTextField(username, { username = it }, label = { Text(stringResource(R.string.ue_username)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = true)
                Spacer(Modifier.height(8.dp))
                DropdownField(stringResource(R.string.ue_status), listOf("ACTIVE", "DISABLED"), status, { Fmt.STATUS_RU[it] ?: it }, { status = it })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(limitGb, { limitGb = it }, label = { Text(stringResource(R.string.ue_limit_gb)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Spacer(Modifier.height(8.dp))
                DropdownField(stringResource(R.string.ue_strategy), Fmt.STRATEGY_RU.keys.toList(), strategy, { Fmt.STRATEGY_RU[it] ?: it }, { strategy = it })
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ue_expire) + ": " + Fmt.dateTime(expire.toString()), style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = { datePicker = true }, label = { Text(stringResource(R.string.ue_pick_date)) })
                    AssistChip(onClick = { expire = maxOf(expire, Instant.now()).plus(30, ChronoUnit.DAYS) }, label = { Text(stringResource(R.string.ue_plus30)) })
                    AssistChip(onClick = { expire = maxOf(expire, Instant.now()).plus(90, ChronoUnit.DAYS) }, label = { Text(stringResource(R.string.ue_plus90)) })
                    AssistChip(onClick = { expire = maxOf(expire, Instant.now()).plus(365, ChronoUnit.DAYS) }, label = { Text(stringResource(R.string.ue_plus365)) })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(hwid, { hwid = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.ue_hwid)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ue_squads), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    d["squads"]["internalSquads"].list().forEach { s ->
                        val su = s["uuid"].str ?: return@forEach
                        FilterChip(su in squads, { squads = if (su in squads) squads - su else squads + su }, { Text(s["name"].str ?: su) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                val exts = listOf<JsonElement?>(null) + d["ext"]["externalSquads"].list()
                DropdownField(stringResource(R.string.ue_ext), exts, exts.firstOrNull { it["uuid"].str == ext }, { it["name"].str ?: ctx.getString(R.string.ue_none) }, { ext = it["uuid"].str })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(desc, { desc = it }, label = { Text(stringResource(R.string.ue_desc)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(tag, { tag = it.uppercase() }, label = { Text(stringResource(R.string.ue_tag)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(tg, { tg = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.ue_tg)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(email, { email = it }, label = { Text(stringResource(R.string.ue_email)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                Spacer(Modifier.height(16.dp))
                GradientButton(enabled = !act.busy && username.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                    val body = buildJsonObject {
                        if (isNew) put("username", username.trim()) else { put("id", id); if (username.trim() != u["username"].str) put("username", username.trim()) }
                        put("status", status)
                        put("trafficLimitBytes", Fmt.gbToBytes(limitGb) ?: 0L)
                        put("trafficLimitStrategy", strategy)
                        put("expireAt", expire.truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC).toString())
                        hwid.toIntOrNull()?.let { put("hwidDeviceLimit", it) } ?: run { if (!isNew) put("hwidDeviceLimit", JsonNull) }
                        if (desc.isNotBlank() || !isNew) put("description", desc)
                        if (tag.isNotBlank()) put("tag", tag.trim()) else if (!isNew) put("tag", JsonNull)
                        tg.toLongOrNull()?.let { put("telegramId", it) } ?: run { if (!isNew) put("telegramId", JsonNull) }
                        if (email.isNotBlank()) put("email", email.trim()) else if (!isNew) put("email", JsonNull)
                        put("activeInternalSquads", JsonArray(squads.map { JsonPrimitive(it) }))
                        if (ext != null) put("externalSquadUuid", ext) else if (!isNew) put("externalSquadUuid", JsonNull)
                    }
                    act.run(ctx.getString(if (isNew) R.string.ue_created else R.string.ue_saved)) {
                        val r = if (isNew) repo.createUser(body) else repo.updateUser(body)
                        nav.previousBackStackEntry?.savedStateHandle?.set("reload", true)
                        nav.popBackStack()
                        if (isNew) r.data.unwrap()["id"].long?.let { nav.navigate("user/$it") }
                    }
                }) { Text(stringResource(R.string.save)) }
                Spacer(Modifier.height(32.dp))
            }
            if (datePicker) {
                val st = rememberDatePickerState(initialSelectedDateMillis = expire.toEpochMilli())
                DatePickerDialog(
                    onDismissRequest = { datePicker = false },
                    confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { expire = Instant.ofEpochMilli(it).plus(23, ChronoUnit.HOURS).plus(59, ChronoUnit.MINUTES) }; datePicker = false }) { Text(stringResource(R.string.ok)) } },
                    dismissButton = { TextButton(onClick = { datePicker = false }) { Text(stringResource(R.string.cancel)) } },
                ) { DatePicker(st) }
            }
        }
    }
}
