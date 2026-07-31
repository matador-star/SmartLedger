package com.smartledger.app.ui.navigation

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import com.smartledger.app.ui.settings.AppearanceSettingsScreen
import com.smartledger.app.ui.settings.BiometricSettingsScreen
import com.smartledger.app.ui.settings.CollectionSettingsScreen
import com.smartledger.app.ui.settings.LedgerCatalogSettingsScreen
import com.smartledger.app.ui.settings.LlmSettingsScreen
import com.smartledger.app.ui.settings.LlmRequestLogsScreen
import com.smartledger.app.ui.settings.LlmRequestLogDetailScreen
import com.smartledger.app.ui.settings.PhotoGalleryScreen
import com.smartledger.app.ui.settings.SettingsScreen
import com.smartledger.app.ui.settings.SmartToolsSettingsScreen
import com.smartledger.app.ui.stats.StatsScreen
import com.smartledger.app.ui.stats.LedgerCleanupScreen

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
    const val CLEANUP = "cleanup"
    const val ADD = "add"
    const val SETTINGS = "settings"
    const val PERMISSIONS = "permissions"
    const val DIAGNOSTICS = "diagnostics"
    const val IMPORT = "import"
    const val LLM_SETTINGS = "llm_settings"
    const val LLM_LOGS = "llm_logs"
    const val LLM_LOG_DETAIL = "llm_log/{logId}"
    const val APPEARANCE = "appearance"
    const val PHOTO_GALLERY = "photo_gallery"
    const val SMART_TOOLS = "smart_tools"
    const val COLLECTION = "collection"
    const val LEDGER_CATALOG = "ledger_catalog"
    const val BIOMETRIC = "biometric"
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
    fun llmLog(logId: String): String = "llm_log/$logId"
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
    var mainNavigationDirection by remember { mutableStateOf(1) }
    fun navigateMain(route: String) {
        mainNavigationDirection = (mainRouteOrder(route) - mainRouteOrder(current)).coerceIn(-1, 1)
            .takeIf { it != 0 } ?: 1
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
                val navigationColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    NavigationBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f),
                                shape = RoundedCornerShape(28.dp)
                            ),
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        NavigationBarItem(
                            selected = current == Routes.HOME,
                            onClick = { navigateMain(Routes.HOME) },
                            icon = { Icon(Icons.Default.Home, contentDescription = "首页") },
                            label = { Text("首页") },
                            colors = navigationColors
                        )
                        NavigationBarItem(
                            selected = current == Routes.STATS,
                            onClick = { navigateMain(Routes.STATS) },
                            icon = { Icon(Icons.Default.BarChart, contentDescription = "统计") },
                            label = { Text("统计") },
                            colors = navigationColors
                        )
                        NavigationBarItem(
                            selected = current == Routes.SETTINGS,
                            onClick = { navigateMain(Routes.SETTINGS) },
                            icon = { Icon(Icons.Default.Settings, contentDescription = "设置") },
                            label = { Text("设置") },
                            colors = navigationColors
                        )
                    }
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
            enterTransition = {
                fadeIn(animationSpec = tween(150)) + slideInHorizontally(
                    animationSpec = tween(280)
                ) { width -> if (mainNavigationDirection > 0) width / 4 else -width / 4 }
            },
            exitTransition = {
                fadeOut(animationSpec = tween(120)) + slideOutHorizontally(
                    animationSpec = tween(240)
                ) { width -> if (mainNavigationDirection > 0) -width / 5 else width / 5 }
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(150)) + slideInHorizontally(
                    animationSpec = tween(260)
                ) { width -> -width / 5 }
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(120)) + slideOutHorizontally(
                    animationSpec = tween(220)
                ) { width -> width / 5 }
            },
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
                    onOpenPermissions = { navController.navigate(Routes.COLLECTION) },
                    onOpenImport = { navController.navigate(Routes.IMPORT) }
                )
            }
            composable(Routes.STATS) {
                StatsScreen(
                    onExpenseClick = { id -> navController.navigate(Routes.detail(id)) },
                    onOpenCleanup = { navController.navigate(Routes.CLEANUP) }
                )
            }
            composable(Routes.CLEANUP) {
                LedgerCleanupScreen(
                    onBack = { navController.popBackStack() },
                    onOpenExpense = { id -> navController.navigate(Routes.detail(id)) }
                )
            }
            composable(Routes.ADD) {
                AddExpenseScreen(onDone = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                    onOpenSmartTools = { navController.navigate(Routes.SMART_TOOLS) },
                    onOpenCollection = { navController.navigate(Routes.COLLECTION) },
                    onOpenLedgerCatalog = { navController.navigate(Routes.LEDGER_CATALOG) },
                    onOpenSecurity = { navController.navigate(Routes.BIOMETRIC) }
                )
            }
            composable(Routes.APPEARANCE) {
                AppearanceSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenGallery = { navController.navigate(Routes.PHOTO_GALLERY) }
                )
            }
            composable(Routes.PHOTO_GALLERY) {
                PhotoGalleryScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.SMART_TOOLS) {
                SmartToolsSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLlmSettings = { navController.navigate(Routes.LLM_SETTINGS) },
                    onOpenImport = { navController.navigate(Routes.IMPORT) }
                )
            }
            composable(Routes.COLLECTION) {
                CollectionSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.LEDGER_CATALOG) {
                LedgerCatalogSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.BIOMETRIC) {
                BiometricSettingsScreen(onBack = { navController.popBackStack() })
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
                LlmSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLogs = { navController.navigate(Routes.LLM_LOGS) }
                )
            }
            composable(Routes.LLM_LOGS) {
                LlmRequestLogsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { navController.navigate(Routes.llmLog(it)) }
                )
            }
            composable(
                route = Routes.LLM_LOG_DETAIL,
                arguments = listOf(navArgument("logId") { type = NavType.StringType })
            ) { entry ->
                LlmRequestLogDetailScreen(
                    logId = entry.arguments?.getString("logId").orEmpty(),
                    onBack = { navController.popBackStack() }
                )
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
                        val returnedToSource = navController.popBackStack()
                        if (!returnedToSource) {
                            navController.navigate(Routes.HOME) {
                                popUpTo(navController.graph.findStartDestination().id)
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
    }
}

private fun mainRouteOrder(route: String?): Int = when (route) {
    Routes.HOME -> 0
    Routes.STATS -> 1
    Routes.SETTINGS -> 2
    else -> 0
}
