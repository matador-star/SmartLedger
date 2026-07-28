package com.smartledger.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartledger.app.ui.add.AddExpenseScreen
import com.smartledger.app.ui.detail.ExpenseDetailScreen
import com.smartledger.app.ui.diagnostics.CaptureDiagnosticsScreen
import com.smartledger.app.ui.home.HomeScreen
import com.smartledger.app.ui.importreceipt.ImportReceiptScreen
import com.smartledger.app.ui.permissions.PermissionsScreen
import com.smartledger.app.ui.settings.LlmSettingsScreen
import com.smartledger.app.ui.settings.SettingsScreen
import com.smartledger.app.ui.stats.StatsScreen

/**
 * 方法描述:主导航路由常量
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增路由
 */
object Routes {
    const val HOME = "home"
    const val STATS = "stats"
    const val ADD = "add"
    const val SETTINGS = "settings"
    const val PERMISSIONS = "permissions"
    const val DIAGNOSTICS = "diagnostics"
    const val IMPORT = "import"
    const val LLM_SETTINGS = "llm_settings"
    const val DETAIL = "detail/{expenseId}"

    /**
     * 方法描述:构建详情页路由
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.String
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun detail(expenseId: String): String = "detail/$expenseId"
}

/**
 * 方法描述:应用底部导航与页面宿主
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增导航
 */
@Composable
fun SmartLedgerNavHost() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBottomBar = current == Routes.HOME || current == Routes.STATS || current == Routes.SETTINGS
    fun navigateMain(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = current == Routes.HOME,
                        onClick = {
                            navigateMain(Routes.HOME)
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = "首页") },
                        label = { Text("首页") }
                    )
                    NavigationBarItem(
                        selected = current == Routes.STATS,
                        onClick = {
                            navigateMain(Routes.STATS)
                        },
                        icon = { Icon(Icons.Default.BarChart, contentDescription = "统计") },
                        label = { Text("统计") }
                    )
                    NavigationBarItem(
                        selected = current == Routes.SETTINGS,
                        onClick = {
                            navigateMain(Routes.SETTINGS)
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "设置") },
                        label = { Text("设置") }
                    )
                }
            }
        },
        floatingActionButton = {
            if (current == Routes.HOME) {
                FloatingActionButton(onClick = { navController.navigate(Routes.ADD) }) {
                    Icon(Icons.Default.Add, contentDescription = "记一笔")
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .padding(padding)
                .pointerInput(current) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                        onDragEnd = {
                            if (kotlin.math.abs(totalDrag) < 96f) return@detectHorizontalDragGestures
                            when {
                                totalDrag < 0 && current == Routes.HOME -> navigateMain(Routes.STATS)
                                totalDrag < 0 && current == Routes.STATS -> navigateMain(Routes.SETTINGS)
                                totalDrag > 0 && current == Routes.SETTINGS -> navigateMain(Routes.STATS)
                                totalDrag > 0 && current == Routes.STATS -> navigateMain(Routes.HOME)
                            }
                        }
                    )
                }
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onExpenseClick = { id -> navController.navigate(Routes.detail(id)) },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    onOpenImport = { navController.navigate(Routes.IMPORT) }
                )
            }
            composable(Routes.STATS) { StatsScreen() }
            composable(Routes.ADD) {
                AddExpenseScreen(onDone = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                    onOpenImport = { navController.navigate(Routes.IMPORT) },
                    onOpenLlmSettings = { navController.navigate(Routes.LLM_SETTINGS) }
                )
            }
            composable(Routes.PERMISSIONS) {
                PermissionsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.DIAGNOSTICS) {
                CaptureDiagnosticsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.IMPORT) {
                ImportReceiptScreen(
                    onDone = { navController.popBackStack() },
                    onOpenLlmSettings = { navController.navigate(Routes.LLM_SETTINGS) }
                )
            }
            composable(Routes.LLM_SETTINGS) {
                LlmSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("expenseId") { type = NavType.StringType })
            ) { entry ->
                val expenseId = entry.arguments?.getString("expenseId").orEmpty()
                ExpenseDetailScreen(
                    expenseId = expenseId,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    }
}
