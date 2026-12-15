package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.ui.theme.Mantine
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
            MoreItem(t["internal-squads"].orEmpty(), Icons.Default.Groups, "squads"),
            MoreItem(t["config-profiles"].orEmpty(), Icons.Default.Tune, "profiles"),
            MoreItem(t["hosts"].orEmpty(), Icons.Default.Language, "resource/hosts"),
            MoreItem(t["external-squads"].orEmpty(), Icons.Default.GroupWork, "resource/external-squads"),
            MoreItem(t["hwid"].orEmpty(), Icons.Default.Smartphone, "resource/hwid"),
            MoreItem(t["bandwidth-stats"].orEmpty(), Icons.Default.BarChart, "resource/bandwidth-stats"),
        ),
        stringResource(R.string.more_x) to EndpointCatalog.X_GROUPS.toList().sortedBy { listOf("qwdtt", "awg", "olcrtc", "anytls", "mieru", "naive").indexOf(it) }.map {
            MoreItem(t[it].orEmpty(), Icons.Default.Bolt, "resource/$it")
        },
        stringResource(R.string.more_subs) to listOf(
            MoreItem(t["subscription-settings"].orEmpty(), Icons.Default.SettingsSuggest, "resource/subscription-settings"),
            MoreItem(t["subscription-templates"].orEmpty(), Icons.Default.Description, "resource/subscription-templates"),
            MoreItem(t["subscription-page-configs"].orEmpty(), Icons.Default.Web, "resource/subscription-page-configs"),
            MoreItem(t["subscription-request-history"].orEmpty(), Icons.Default.History, "resource/subscription-request-history"),
            MoreItem(t["subscriptions"].orEmpty(), Icons.Default.Link, "resource/subscriptions"),
        ),
        stringResource(R.string.more_infra) to listOf(
            MoreItem(t["node-plugins"].orEmpty(), Icons.Default.Extension, "resource/node-plugins"),
            MoreItem(t["node-integrations"].orEmpty(), Icons.Default.Hub, "resource/node-integrations"),
            MoreItem(t["connections"].orEmpty(), Icons.Default.Cable, "resource/connections"),
            MoreItem(t["infra-billing"].orEmpty(), Icons.Default.Payments, "resource/infra-billing"),
            MoreItem(t["snippets"].orEmpty(), Icons.Default.Code, "resource/snippets"),
        ),
        stringResource(R.string.more_system) to listOf(
            MoreItem(t["system"].orEmpty(), Icons.Default.Monitor, "resource/system"),
            MoreItem(t["remnawave-settings"].orEmpty(), Icons.Default.AdminPanelSettings, "resource/remnawave-settings"),
            MoreItem(t["tokens"].orEmpty(), Icons.Default.Key, "resource/tokens"),
            MoreItem(t["passkeys"].orEmpty(), Icons.Default.Fingerprint, "resource/passkeys"),
            MoreItem(t["metadata"].orEmpty(), Icons.Default.Label, "apiGroup/metadata"),
            MoreItem(stringResource(R.string.more_api), Icons.Default.Api, "api", stringResource(R.string.more_api_hint, EndpointCatalog.all(ctx).size)),
            MoreItem(stringResource(R.string.panels), Icons.Default.Storage, "panels"),
            MoreItem(stringResource(R.string.more_settings), Icons.Default.Settings, "settings"),
            MoreItem(stringResource(R.string.crash_log_title), Icons.Default.BugReport, "crashes", stringResource(R.string.more_crash_hint)),
        ),
    )
    val palette = listOf(Mantine.mint, Color(0xFF3BC9DB), Color(0xFF8B8DF8), Color(0xFFFFA94D), Color(0xFF2FE39B))
    Scaffold(topBar = { PanelSwitcherTitle(nav, stringResource(R.string.more_title)) }) { pad ->
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 24.dp),
        ) {
            sections.forEachIndexed { si, (title, items) ->
                item(span = { GridItemSpan(maxLineSpan) }) { SectionLabel(title) }
                items(items.size) { idx ->
                    val m = items[idx]
                    GlassCard(Modifier.padding(5.dp).fillMaxWidth().heightIn(min = 104.dp), shape = Depth.tileShape, onClick = {
                        runCatching { nav.navigate(m.route) }.onFailure { com.samur005.rwxadmin.util.CrashLog.nonFatal(it, "more:" + m.route) }
                    }) {
                        Column(Modifier.padding(14.dp)) {
                            IconBadge(m.icon, palette[si % palette.size], 36.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(m.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (m.subtitle != null) Text(m.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
