package app.sishi.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.sishi.di.AppContainer
import app.sishi.data.SettingsStore
import app.sishi.ui.history.HistoryScreen
import app.sishi.ui.points.PointsScreen
import app.sishi.ui.projects.ProjectsScreen
import app.sishi.ui.settings.SettingsPage
import app.sishi.ui.settings.SettingsPageScreen
import app.sishi.ui.theme.Bg
import app.sishi.ui.theme.Paper
import app.sishi.ui.today.TodayScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

val LocalActionSnackbarHostState = androidx.compose.runtime.staticCompositionLocalOf<SnackbarHostState?> { null }

enum class TabItem(val route: String, val label: String, val icon: ImageVector) {
    Today("today", "今日", Icons.Outlined.WbSunny),
    Points("points", "积分", Icons.Outlined.Savings),
    Projects("projects", "项目", Icons.Outlined.FolderOpen),
    History("history", "历史", Icons.Outlined.History)
}

/** 单 Activity，四 Tab 壳。Snackbar 挂在 Scaffold（底部 Tab 栏上方），2 秒自动隐藏。 */
@Composable
fun AppShell(container: AppContainer, shellVm: AppShellViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TabItem.Today.route
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by container.session.settings.collectAsState()
    var developerEnabled by remember { mutableStateOf(SettingsStore.developerEnabled(context)) }
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val openMenu: () -> Unit = { scope.launch { drawer.open() } }

    LaunchedEffect(shellVm, settings.nightBelongsToPrevious) {
        if (shellVm.nightBelongsToPrevious.value != settings.nightBelongsToPrevious) {
            shellVm.onNightOwnershipChanged(settings.nightBelongsToPrevious)
        }
    }

    // 全局操作结果提示：保存/删除成功 + 撤销；2 秒后自动隐藏
    LaunchedEffect(shellVm) {
        shellVm.snackbars.collect { event ->
            val autoDismiss = scope.launch {
                delay(2_000)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel.takeIf { event.onAction != null },
                duration = SnackbarDuration.Indefinite
            )
            autoDismiss.cancel()
            if (result == SnackbarResult.ActionPerformed) {
                event.onAction?.invoke()
            }
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalActionSnackbarHostState provides snackbarHostState) {
        Box(Modifier.fillMaxSize()) {
            // Keep the tab tree measured at the same size so list windows and scroll positions survive.
            ModalNavigationDrawer(
                modifier = Modifier.layout { measurable, constraints ->
                    val main = measurable.measure(constraints)
                    layout(main.width, main.height) { if (page == null) main.placeRelative(0, 0) }
                },
                drawerState = drawer,
                gesturesEnabled = page == null && (drawer.isOpen || drawer.targetValue == DrawerValue.Open),
                drawerContent = {
                    ModalDrawerSheet {
                        Spacer(Modifier.height(12.dp))
                        if (page == null) {
                            SettingsPage.entries.filter { it != SettingsPage.Developer || developerEnabled }.forEach { destination ->
                                NavigationDrawerItem(
                                    label = { Text(destination.title) },
                                    selected = false,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    onClick = {
                                        page = destination
                                        scope.launch { drawer.snapTo(DrawerValue.Closed) }
                                    }
                                )
                            }
                        }
                    }
                }
            ) {
                Scaffold(
                    containerColor = Bg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(containerColor = Paper) {
                            TabItem.entries.forEach { item ->
                                NavigationBarItem(
                                    selected = currentRoute == item.route,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = TabItem.Today.route,
                        modifier = Modifier.padding(padding)
                    ) {
                        TabItem.entries.forEach { tab ->
                            composable(tab.route) {
                                when (tab) {
                                    TabItem.Today -> TodayScreen(container, shellVm, openMenu)
                                    TabItem.Points -> PointsScreen(container, shellVm, openMenu)
                                    TabItem.Projects -> ProjectsScreen(container, shellVm, openMenu)
                                    TabItem.History -> HistoryScreen(container, openMenu)
                                }
                                // Register alongside the destination so an overlay closes before NavHost pops the tab.
                                BackHandler(enabled = page != null || drawer.isOpen) {
                                    if (page != null) page = null else scope.launch { drawer.close() }
                                }
                            }
                        }
                    }
                }
            }
            page?.let { destination ->
                SettingsPageScreen(destination, settings, developerEnabled, onDeveloperEnabled = {
                    SettingsStore.setDeveloperEnabled(context, it)
                    developerEnabled = it
                }, onBack = { page = null })
            }
        }
    }
}
