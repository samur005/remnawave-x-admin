package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.catalog.EndpointCatalog

private data class MoreItem(val title: String, val icon: ImageVector, val route: String, val subtitle: String? = null)

@Composable
fun MoreScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val t = EndpointCatalog.GROUP_TITLES
    val sections = listOf(
        stringResource(R.string.more_management) to listOf(
            MoreItem(t["internal-squads"]!!, Icons.Default.Groups, "squads"),
            MoreItem(t["config-profiles"]!!, Icons.Default.Tune, "profiles"),
            MoreItem(t["hosts"]!!, Icons.Default.Language, "resource/hosts"),
            MoreItem(t["external-squads"]!!, Icons.Default.GroupWork, "resource/external-squads"),
            MoreItem(t["hwid"]!!, Icons.Default.Smartphone, "resource/hwid"),
            MoreItem(t["bandwidth-stats"]!!, Icons.Default.BarChart, "resource/bandwidth-stats"),
        ),
        stringResource(R.string.more_x) to EndpointCatalog.X_GROUPS.toList().sortedBy { listOf("qwdtt", "awg", "olcrtc", "anytls", "mieru", "naive").indexOf(it) }.map {
            MoreItem(t[it]!!, Icons.Default.Bolt, "resource/$it")
        },
        stringResource(R.string.more_subs) to listOf(
            MoreItem(t["subscription-settings"]!!, Icons.Default.SettingsSuggest, "resource/subscription-settings"),
            MoreItem(t["subscription-templates"]!!, Icons.Default.Description, "resource/subscription-templates"),
            MoreItem(t["subscription-page-configs"]!!, Icons.Default.Web, "resource/subscription-page-configs"),
            MoreItem(t["subscription-request-history"]!!, Icons.Default.History, "resource/subscription-request-history"),
            MoreItem(t["subscriptions"]!!, Icons.Default.Link, "resource/subscriptions"),
        ),
        stringResource(R.string.more_infra) to listOf(
            MoreItem(t["node-plugins"]!!, Icons.Default.Extension, "resource/node-plugins"),
            MoreItem(t["node-integrations"]!!, Icons.Default.Hub, "resource/node-integrations"),
            MoreItem(t["connections"]!!, Icons.Default.Cable, "resource/connections"),
            MoreItem(t["infra-billing"]!!, Icons.Default.Payments, "resource/infra-billing"),
            MoreItem(t["snippets"]!!, Icons.Default.Code, "resource/snippets"),
        ),
        stringResource(R.string.more_system) to listOf(
            MoreItem(t["system"]!!, Icons.Default.Monitor, "resource/system"),
            MoreItem(t["remnawave-settings"]!!, Icons.Default.AdminPanelSettings, "resource/remnawave-settings"),
            MoreItem(t["tokens"]!!, Icons.Default.Key, "resource/tokens"),
            MoreItem(t["passkeys"]!!, Icons.Default.Fingerprint, "resource/passkeys"),
            MoreItem(t["metadata"]!!, Icons.Default.Label, "apiGroup/metadata"),
            MoreItem(stringResource(R.string.more_api), Icons.Default.Api, "api", stringResource(R.string.more_api_hint, EndpointCatalog.all(ctx).size)),
            MoreItem(stringResource(R.string.panels), Icons.Default.Storage, "panels"),
            MoreItem(stringResource(R.string.more_settings), Icons.Default.Settings, "settings"),
        ),
    )
    Scaffold(topBar = { PanelSwitcherTitle(nav, stringResource(R.string.more_title)) }) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            sections.forEach { (title, items) ->
                item { Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)) }
                items.forEach { m ->
                    item {
                        ListItem(
                            headlineContent = { Text(m.title) },
                            supportingContent = m.subtitle?.let { s -> { Text(s) } },
                            leadingContent = { Icon(m.icon, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.clickable { nav.navigate(m.route) },
                        )
                    }
                }
            }
        }
    }
}
