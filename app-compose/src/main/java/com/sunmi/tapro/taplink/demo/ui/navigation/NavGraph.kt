package com.sunmi.tapro.taplink.demo.ui.navigation

import android.os.SystemClock
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.ui.components.ActiveTransactionsBar
import com.sunmi.tapro.taplink.demo.ui.screens.main.MainScreen
import com.sunmi.tapro.taplink.demo.ui.screens.progress.TransactionProgressScreen
import com.sunmi.tapro.taplink.demo.ui.screens.list.TransactionListScreen
import com.sunmi.tapro.taplink.demo.ui.screens.detail.TransactionDetailScreen
import com.sunmi.tapro.taplink.demo.ui.screens.settings.SettingsScreen
import com.sunmi.tapro.taplink.demo.ui.screens.saf.SafScreen

/**
 * Main navigation graph for the application.
 * Defines all screen destinations and their navigation relationships.
 * 
 * @param navController The navigation controller to use. Defaults to a new instance.
 * @param startDestination The initial screen to display. Defaults to Main screen.
 */
@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Main.route
) {
    val navigationGate = remember { NavigationGate() }

    fun navigateOnce(route: String) {
        if (navController.currentDestination?.route != route && navigationGate.accept("open:$route", SystemClock.elapsedRealtime())) {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    fun popBackStackOnce() {
        if (navigationGate.accept("back", SystemClock.elapsedRealtime())) {
            navController.popBackStack()
        }
    }

    fun navigateToProgress(transactionId: String) {
        val currentRoute = navController.currentDestination?.route
        val currentProgressId = navController.currentBackStackEntry?.arguments?.getString("transactionId")
        if (currentRoute == Screen.TransactionProgress.route && currentProgressId == transactionId) {
            return
        }
        if (!navigationGate.accept("open:${Screen.TransactionProgress.createRoute(transactionId)}", SystemClock.elapsedRealtime())) {
            return
        }
        val targetRoute = Screen.TransactionProgress.createRoute(transactionId)
        if (currentRoute == Screen.TransactionProgress.route) {
            navController.navigate(targetRoute) {
                popUpTo(Screen.TransactionProgress.route) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            navController.navigate(targetRoute) {
                launchSingleTop = true
            }
        }
    }

    val bannerItems by DependencyProvider.activeTransactionCoordinator.bannerItems.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentProgressTransactionId = if (backStackEntry?.destination?.route == Screen.TransactionProgress.route) {
        backStackEntry?.arguments?.getString("transactionId")
    } else {
        null
    }
    val visibleBannerItems = bannerItems.filter { it.transactionRequestId != currentProgressTransactionId }

    Column(modifier = Modifier.fillMaxSize()) {
        ActiveTransactionsBar(
            items = bannerItems,
            currentProgressTransactionId = currentProgressTransactionId,
            onTransactionClick = { transactionId ->
                navigateToProgress(transactionId)
            },
            onDismissCompleted = { transactionId ->
                DependencyProvider.activeTransactionCoordinator.dismissCompleted(transactionId)
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (visibleBannerItems.isNotEmpty()) {
                        Modifier.consumeWindowInsets(WindowInsets.statusBars)
                    } else {
                        Modifier
                    }
                )
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 24 } },
                exitTransition = { fadeOut(tween(140)) },
                popEnterTransition = { fadeIn(tween(180)) },
                popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it / 24 } }
            ) {
        // Main Screen - Product selection and order management
        composable(Screen.Main.route) {
            MainScreen(
                onNavigateToTransactionList = {
                    navigateOnce(Screen.TransactionList.route)
                },
                onNavigateToSettings = {
                    navigateOnce(Screen.Settings.route)
                },
                onNavigateToSaf = {
                    navigateOnce(Screen.Saf.route)
                },
                onNavigateToProgress = { transactionId ->
                    navigateToProgress(transactionId)
                }
            )
        }
        
        // Transaction Progress Screen - Real-time transaction status
        composable(
            route = Screen.TransactionProgress.route,
            arguments = listOf(
                navArgument("transactionId") { 
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getString("transactionId") ?: ""
            TransactionProgressScreen(
                transactionId = transactionId,
                onNavigateBack = {
                    if (navigationGate.accept("back", SystemClock.elapsedRealtime())) {
                        if (!navController.popBackStack(Screen.Main.route, inclusive = false)) {
                            navController.popBackStack()
                        }
                    }
                },
                onNavigateToDetail = { id ->
                    // Replace progress so back from detail returns to the previous list/main screen.
                    navController.navigate(Screen.TransactionDetail.createRoute(id)) {
                        popUpTo(Screen.TransactionProgress.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        
        // Transaction List Screen - Transaction history
        composable(Screen.TransactionList.route) {
            TransactionListScreen(
                onNavigateToDetail = { transactionId ->
                    navigateOnce(Screen.TransactionDetail.createRoute(transactionId))
                },
                onNavigateBack = { 
                    popBackStackOnce()
                },
                onNavigateToProgress = { transactionId ->
                    navigateToProgress(transactionId)
                }
            )
        }
        
        // Transaction Detail Screen - Detailed transaction information
        composable(
            route = Screen.TransactionDetail.route,
            arguments = listOf(
                navArgument("transactionId") { 
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getString("transactionId") ?: ""
            TransactionDetailScreen(
                transactionId = transactionId,
                onNavigateBack = { 
                    popBackStackOnce()
                },
                onNavigateToProgress = { id ->
                    navigateToProgress(id)
                }
            )
        }
        
        // Settings Screen - Connection configuration
        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = { 
                    popBackStackOnce()
                },
                onNavigateToSaf = {
                    navigateOnce(Screen.Saf.route)
                }
            )
        }

        composable(Screen.Saf.route) {
            SafScreen(
                onNavigateBack = {
                    popBackStackOnce()
                }
            )
        }
            }
        }
    }
}
