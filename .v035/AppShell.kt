package app.sishi.ui.shell

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.sishi.di.AppContainer
import app.sishi.ui.history.HistoryScreen
import app.sishi.ui.points.PointsScreen
import app.sishi.ui.projects.ProjectsScreen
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
                composable(TabItem.Today.route) { TodayScreen(container, shellVm) }
                composable(TabItem.Points.route) { PointsScreen(container, shellVm) }
                composable(TabItem.Projects.route) { ProjectsScreen(container, shellVm) }
                composable(TabItem.History.route) { HistoryScreen(container) }
            }
        }
    }
}
