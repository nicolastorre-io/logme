package com.nicolastorreio.logme.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nicolastorreio.logme.ui.dashboard.DashboardScreen
import com.nicolastorreio.logme.ui.history.HistoryScreen
import com.nicolastorreio.logme.ui.log.LogScreen
import com.nicolastorreio.logme.ui.notebooks.NotebookEditScreen
import com.nicolastorreio.logme.ui.notebooks.NotebooksScreen
import com.nicolastorreio.logme.ui.variables.VariableEditScreen
import com.nicolastorreio.logme.ui.variables.VariablesScreen

/** Routes of the screens opened from the three tabs. An edit route without id creates. */
private object Routes {
    const val NOTEBOOKS = "notebooks"
    const val NOTEBOOK_EDIT = "notebook?id={id}"
    const val VARIABLE_EDIT = "variable?id={id}"
    const val HISTORY = "history/{notebookId}/{variableId}"
    const val NO_ID = -1L

    fun notebookEdit(id: Long? = null) = "notebook?id=${id ?: NO_ID}"
    fun variableEdit(id: Long? = null) = "variable?id=${id ?: NO_ID}"
    fun history(notebookId: Long, variableId: Long) = "history/$notebookId/$variableId"

    val optionalId = listOf(
        navArgument("id") {
            type = NavType.LongType
            defaultValue = NO_ID
        },
    )

    fun NavBackStackEntry.longArgument(name: String): Long = arguments?.getLong(name) ?: NO_ID
    fun NavBackStackEntry.optionalId(): Long? = longArgument("id").takeIf { it != NO_ID }
}

/** The unlocked app: the three tabs with their bottom bar, and the screens opened from them. */
@Composable
fun LogmeNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            // Only on the tabs: the screens opened from them take the whole height.
            if (TopLevelDestination.entries.any { it.route == currentRoute }) {
                LogmeBottomBar(currentRoute, onSelect = navController::navigateToTopLevel)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.LOG.route,
            // Consumed here, so the screens' own Scaffolds don't add the system bars a second time.
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            composable(TopLevelDestination.LOG.route) {
                LogScreen(
                    onManageNotebooks = { navController.navigate(Routes.NOTEBOOKS) },
                    onCreateNotebook = { navController.navigate(Routes.notebookEdit()) },
                    onEditNotebook = { navController.navigate(Routes.notebookEdit(it)) },
                )
            }
            composable(TopLevelDestination.DASHBOARD.route) {
                DashboardScreen(
                    onManageNotebooks = { navController.navigate(Routes.NOTEBOOKS) },
                    onCreateNotebook = { navController.navigate(Routes.notebookEdit()) },
                    onOpenHistory = { notebookId, variableId -> navController.navigate(Routes.history(notebookId, variableId)) },
                )
            }
            composable(TopLevelDestination.VARIABLES.route) {
                VariablesScreen(
                    onAddVariable = { navController.navigate(Routes.variableEdit()) },
                    onEditVariable = { navController.navigate(Routes.variableEdit(it)) },
                )
            }
            composable(Routes.NOTEBOOKS) {
                NotebooksScreen(
                    onBack = navController::popBackStack,
                    onAddNotebook = { navController.navigate(Routes.notebookEdit()) },
                    onEditNotebook = { navController.navigate(Routes.notebookEdit(it)) },
                )
            }
            composable(Routes.NOTEBOOK_EDIT, arguments = Routes.optionalId) { entry ->
                with(Routes) { NotebookEditScreen(notebookId = entry.optionalId(), onDone = navController::popBackStack) }
            }
            composable(Routes.VARIABLE_EDIT, arguments = Routes.optionalId) { entry ->
                with(Routes) { VariableEditScreen(variableId = entry.optionalId(), onDone = navController::popBackStack) }
            }
            composable(
                Routes.HISTORY,
                arguments = listOf(
                    navArgument("notebookId") { type = NavType.LongType },
                    navArgument("variableId") { type = NavType.LongType },
                ),
            ) { entry ->
                with(Routes) {
                    HistoryScreen(
                        notebookId = entry.longArgument("notebookId"),
                        variableId = entry.longArgument("variableId"),
                        onBack = navController::popBackStack,
                    )
                }
            }
        }
    }
}

/** The three tabs as three cells under a rule; the current one is inverted. */
@Composable
private fun LogmeBottomBar(currentRoute: String?, onSelect: (TopLevelDestination) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    Column(modifier = Modifier.background(paper)) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(64.dp)
                .selectableGroup(),
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentRoute == destination.route
                val content = if (selected) paper else ink
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (selected) ink else paper)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(destination) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Icon(painterResource(destination.iconRes), contentDescription = null, tint = content)
                    Text(stringResource(destination.labelRes), style = MaterialTheme.typography.labelMedium, color = content)
                }
            }
        }
    }
}

/** Switches tab keeping one copy of each tab and its state. */
private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
