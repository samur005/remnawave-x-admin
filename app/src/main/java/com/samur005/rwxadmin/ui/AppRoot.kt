package com.samur005.rwxadmin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.ui.common.LocalSnack
import com.samur005.rwxadmin.ui.screens.*

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab("dashboard", R.string.tab_dashboard, Icons.Default.Dashboard),
    Tab("users", R.string.tab_users, Icons.Default.People),
    Tab("nodes", R.string.tab_nodes, Icons.Default.Dns),
    Tab("more", R.string.tab_more, Icons.Default.Apps),
)

@Composable
fun AppRoot(startRoute: String?) {
    val ctx = LocalContext.current
    val store = ctx.container.store
    val panels by store.panels.collectAsState()
    val activeId by store.activeId.collectAsState()
    val nav = rememberNavController()
    val snack = remember { SnackbarHostState() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = TABS.any { it.route == route }

    CompositionLocalProvider(LocalSnack provides snack) {
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                if (showBar) NavigationBar {
                    TABS.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = {
                                nav.navigate(t.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true; restoreState = true
                                }
                            },
                            icon = { Icon(t.icon, null) },
                            label = { Text(stringResource(t.label), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontSize = 11.sp) },
                        )
                    }
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { pad ->
            if (panels.isEmpty()) {
                Box(Modifier.padding(pad)) { PanelEditScreen(null, onBack = null, onSaved = {}) }
                return@Scaffold
            }
            // Re-create the graph state when the active panel changes so every screen reloads.
            key(activeId) {
                NavHost(nav, startDestination = "dashboard", modifier = Modifier.padding(pad)) {
                    graph(nav)
                }
                LaunchedEffect(startRoute) { if (!startRoute.isNullOrBlank()) runCatching { nav.navigate(startRoute) } }
            }
        }
    }
}

private fun androidx.navigation.NavGraphBuilder.graph(nav: NavHostController) {
    val back: () -> Unit = { nav.popBackStack() }
    composable("dashboard") { DashboardScreen(nav) }
    composable("users") { UsersScreen(nav) }
    composable("nodes") { NodesScreen(nav) }
    composable("more") { MoreScreen(nav) }
    composable("panels") { PanelsScreen(nav) }
    composable("panelEdit/{id}") { e -> PanelEditScreen(e.arguments?.getString("id")?.takeIf { it != "new" }, onBack = back, onSaved = back) }
    composable("user/{id}") { e -> UserDetailScreen(nav, e.arguments?.getString("id")!!.toLong()) }
    composable("userEdit/{id}") { e -> UserEditScreen(nav, e.arguments?.getString("id")!!.toLong()) }
    composable("node/{uuid}") { e -> NodeDetailScreen(nav, e.arguments?.getString("uuid")!!) }
    composable("nodeEdit/{uuid}") { e -> NodeEditScreen(nav, e.arguments?.getString("uuid")!!) }
    composable("squads") { SquadsScreen(nav) }
    composable("squadEdit/{uuid}") { e -> SquadEditScreen(nav, e.arguments?.getString("uuid")!!) }
    composable("profiles") { ProfilesScreen(nav) }
    composable("profile/{uuid}") { e -> ProfileDetailScreen(nav, e.arguments?.getString("uuid")!!) }
    composable("resource/{group}") { e -> ResourceScreen(nav, e.arguments?.getString("group")!!) }
    composable("api") { ApiGroupsScreen(nav) }
    composable("apiGroup/{group}") { e -> ApiGroupScreen(nav, e.arguments?.getString("group")!!) }
    composable("endpoint/{id}") { e -> EndpointScreen(nav, e.arguments?.getString("id")!!) }
    composable("settings") { SettingsScreen(nav) }
    composable("json") { JsonScreen(nav) }
}
