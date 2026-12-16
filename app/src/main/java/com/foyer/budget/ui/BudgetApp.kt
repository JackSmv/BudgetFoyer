package com.foyer.budget.ui

import androidx.annotation.StringRes
import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foyer.budget.ui.due.DueBell
import com.foyer.budget.ui.due.DueSheet
import com.foyer.budget.ui.due.DueViewModel
import com.foyer.budget.ui.due.LocalDueBell
import androidx.compose.ui.platform.LocalContext
import com.foyer.budget.BudgetApplication
import com.foyer.budget.notify.DueReminders
import java.time.YearMonth
import com.foyer.budget.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarViewMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.foyer.budget.ui.analytics.AnalyticsScreen
import com.foyer.budget.ui.components.LocalOpenProjects
import com.foyer.budget.ui.components.LocalOpenSettings
import com.foyer.budget.ui.projects.ProjectDetailScreen
import com.foyer.budget.ui.projects.ProjectsScreen
import com.foyer.budget.ui.components.Refreshable
import com.foyer.budget.ui.budgets.BudgetsScreen
import com.foyer.budget.ui.dashboard.DashboardScreen
import com.foyer.budget.ui.history.HistoryScreen
import com.foyer.budget.ui.settings.SettingsScreen
import com.foyer.budget.ui.transactions.EditTransactionScreen
import com.foyer.budget.ui.transactions.TransactionsScreen

private enum class TopLevel(val route: String, @StringRes val labelRes: Int, val icon: ImageVector) {
    Dashboard("dashboard", R.string.nav_home, Icons.Outlined.Home),
    Transactions("transactions", R.string.nav_transactions, Icons.AutoMirrored.Outlined.ReceiptLong),
    Budgets("budgets", R.string.nav_budgets, Icons.Outlined.Savings),
    History("history", R.string.nav_overview, Icons.Outlined.CalendarViewMonth),
    Analytics("analytics", R.string.nav_analytics, Icons.Outlined.Insights),
}

private object Routes {
    const val EDIT = "edit?id={id}&sub={sub}&amount={amount}"
    const val SETTINGS = "settings"
    const val PROJECTS = "projects"
    const val PROJECT = "project/{id}"
    fun project(id: Long) = "project/$id"
    fun edit(id: Long? = null) = if (id == null) "edit" else "edit?id=$id"
    /** New transaction prefilled from a sub-category's budget. */
    fun editFromBudget(subId: Long, amountCents: Long?) = "edit?sub=$subId&amount=${amountCents ?: -1}"
}

/** Page to open on launch, asked by a notification: the Budgets tab of a month. */
data class OpenRequest(val month: YearMonth?, val subCategoryId: Long? = null) {
    companion object {
        fun from(intent: Intent?): OpenRequest? {
            if (intent?.getStringExtra(DueReminders.EXTRA_OPEN) != DueReminders.OPEN_BUDGETS) return null
            val month = intent.getStringExtra(DueReminders.EXTRA_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            val sub = intent.getLongExtra(DueReminders.EXTRA_SUB, -1L).takeIf { it > 0 }
            return OpenRequest(month, sub)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetApp(
    navController: NavHostController = rememberNavController(),
    openRequest: OpenRequest? = null,
    onOpenHandled: () -> Unit = {},
) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    // Bottom bar on every page, hidden only while typing on the keyboard.
    val showBottomBar = !WindowInsets.isImeVisible
    val openSettings: (() -> Unit)? =
        if (currentRoute == Routes.SETTINGS) null
        else ({ navController.navigate(Routes.SETTINGS) { launchSingleTop = true } })
    // Projects button in the header of the main pages.
    val openProjects: () -> Unit = { navController.navigate(Routes.PROJECTS) { launchSingleTop = true } }

    fun goTo(dest: TopLevel) = navController.navigate(dest.route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    // Bell next to Settings: unpaid due dates.
    val dueViewModel: DueViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val due by dueViewModel.state.collectAsStateWithLifecycle()
    var showDue by rememberSaveable { mutableStateOf(false) }
    val dueBell = DueBell(due.urgentCount) { showDue = true }
    if (showDue) {
        DueSheet(
            state = due,
            onDismiss = { showDue = false },
            onOpen = { item ->
                showDue = false
                dueViewModel.focus(item)
                goTo(TopLevel.Budgets)
            },
            onSettings = { showDue = false; navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
        )
    }

    val context = LocalContext.current
    LaunchedEffect(openRequest) {
        val request = openRequest ?: return@LaunchedEffect
        val repo = (context.applicationContext as BudgetApplication).repository
        val month = request.month
        when {
            month != null && request.subCategoryId != null -> repo.focusBudget(request.subCategoryId, month)
            month != null -> repo.selectMonth(month)
        }
        goTo(TopLevel.Budgets)
        onOpenHandled()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TopLevel.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = { goTo(dest) },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                selectedIconColor = MaterialTheme.colorScheme.onSecondary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentRoute == TopLevel.Dashboard.route || currentRoute == TopLevel.Transactions.route) {
                FloatingActionButton(
                    onClick = { navController.navigate(Routes.edit()) },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_transaction))
                }
            }
        },
    ) { padding ->
        CompositionLocalProvider(
            LocalOpenSettings provides openSettings, LocalDueBell provides dueBell, LocalOpenProjects provides openProjects,
        ) {
        NavHost(
            navController = navController,
            startDestination = TopLevel.Dashboard.route,
            // Shrink every page above the soft keyboard so the focused field scrolls into view
            // (edge-to-edge makes adjustResize a no-op, so the IME inset is applied here).
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
        ) {
            // Every page (except the edit form): pull down at the very top to refresh the data.
            composable(TopLevel.Dashboard.route) {
                Refreshable {
                    DashboardScreen(
                        onSeeAll = { goTo(TopLevel.Transactions) },
                        onOpenBudgets = { goTo(TopLevel.Budgets) },
                        onEdit = { navController.navigate(Routes.edit(it)) },
                    )
                }
            }
            composable(TopLevel.Transactions.route) {
                Refreshable { TransactionsScreen(onEdit = { navController.navigate(Routes.edit(it)) }) }
            }
            composable(TopLevel.Budgets.route) {
                Refreshable {
                    BudgetsScreen(
                        onNewOperation = { sub, amount -> navController.navigate(Routes.editFromBudget(sub, amount)) },
                        onEditTransaction = { navController.navigate(Routes.edit(it)) },
                    )
                }
            }
            composable(TopLevel.History.route) {
                Refreshable { HistoryScreen(onEdit = { navController.navigate(Routes.edit(it)) }) }
            }
            composable(TopLevel.Analytics.route) { Refreshable { AnalyticsScreen() } }
            composable(Routes.PROJECTS) {
                Refreshable {
                    ProjectsScreen(
                        onBack = { navController.popBackStack() },
                        onOpen = { navController.navigate(Routes.project(it)) },
                    )
                }
            }
            composable(Routes.PROJECT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                Refreshable {
                    ProjectDetailScreen(
                        projectId = entry.arguments?.getLong("id") ?: -1L,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable(Routes.SETTINGS) { Refreshable { SettingsScreen(onBack = { navController.popBackStack() }) } }
            composable(
                route = Routes.EDIT,
                arguments = listOf("id", "sub", "amount").map { name ->
                    navArgument(name) { type = NavType.LongType; defaultValue = -1L }
                },
            ) {
                EditTransactionScreen(onDone = { navController.popBackStack() })
            }
        }
        }
    }
}
