package com.samur005.rwxadmin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.samur005.rwxadmin.ui.common.Depth
import com.samur005.rwxadmin.ui.common.glass
import com.samur005.rwxadmin.ui.common.pressScale
import kotlinx.coroutines.launch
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

    val scope = rememberCoroutineScope()
    DisposableEffect(snack) {
        com.samur005.rwxadmin.util.CrashLog.onNonFatal = { e ->
            scope.launch(kotlinx.coroutines.Dispatchers.Main) { snack.showSnackbar(ctx.getString(R.string.crash_nonfatal, e.javaClass.simpleName)) }
        }
        onDispose { com.samur005.rwxadmin.util.CrashLog.onNonFatal = null }
    }

    CompositionLocalProvider(LocalSnack provides snack) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                AnimatedVisibility(showBar, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    FloatingNavBar(route) { t ->
                        nav.navigate(t.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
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
                NavHost(
                    nav, startDestination = "dashboard", modifier = Modifier.padding(pad),
                    enterTransition = { fadeIn(tween(240)) + slideInHorizontally(tween(280)) { it / 10 } },
                    exitTransition = { fadeOut(tween(180)) },
                    popEnterTransition = { fadeIn(tween(240)) },
                    popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { it / 10 } },
                ) {
                    graph(nav)
                }
                LaunchedEffect(startRoute) { if (!startRoute.isNullOrBlank()) runCatching { nav.navigate(startRoute) } }
            }
        }
    }
}

/** Floating, elevated glass bottom bar with a gradient pill for the selected tab. */
@Composable
private fun FloatingNavBar(route: String?, onSelect: (Tab) -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().glass(shape, elevation = 18.dp).padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically,
        ) {
            TABS.forEach { t ->
                val sel = route == t.route
                val w by animateFloatAsState(if (sel) 1f else 0f, tween(260), label = "tab")
                val i = remember { MutableInteractionSource() }
                Column(
                    Modifier.weight(1f).pressScale(i).clip(RoundedCornerShape(22.dp))
                        .clickable(interactionSource = i, indication = androidx.compose.material3.ripple(), onClick = { onSelect(t) })
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = 56.dp, height = 32.dp).clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(Depth.accentColors.map { it.copy(alpha = 0.9f * w) })),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(t.icon, null, tint = if (sel) Color(0xFF03141A) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        stringResource(t.label), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, fontSize = 11.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
    composable("crashes") { CrashLogScreen(nav) }
}
