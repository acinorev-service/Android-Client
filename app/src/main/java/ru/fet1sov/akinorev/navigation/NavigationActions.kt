package ru.fet1sov.akinorev.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import ru.fet1sov.akinorev.model.HomeDestination
import ru.fet1sov.akinorev.model.TopLevelDestination

class NavigationActions(
    private val navController: NavController,
) {
    fun navigateToTopLevelDestination(destination: TopLevelDestination) {
        val startDestination = navController.graph.findStartDestination()
        val recreateStart = startDestination.hasRoute<HomeDestination>() &&
            destination == HomeDestination
        navController.navigate(destination) {
            popUpTo(startDestination.id) {
                saveState = false
                inclusive = recreateStart
            }
            launchSingleTop = true
            restoreState = false
        }
    }
}

@Composable
fun rememberNavigationActions(navController: NavController): NavigationActions =
    remember(navController) {
        NavigationActions(navController)
    }
