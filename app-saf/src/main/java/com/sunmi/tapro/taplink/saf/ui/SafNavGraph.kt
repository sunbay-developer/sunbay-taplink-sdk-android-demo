package com.sunmi.tapro.taplink.saf.ui

import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sunmi.tapro.taplink.demo.ui.screens.detail.TransactionDetailScreen
import com.sunmi.tapro.taplink.demo.ui.screens.main.MainScreen
import com.sunmi.tapro.taplink.demo.ui.screens.list.TransactionListScreen
import com.sunmi.tapro.taplink.demo.ui.screens.progress.TransactionProgressScreen
import com.sunmi.tapro.taplink.demo.ui.screens.settings.SettingsScreen
import com.sunmi.tapro.taplink.saf.ui.screens.detail.SafTransactionDetailScreen
import com.sunmi.tapro.taplink.saf.ui.screens.saf.SafScreen

private const val NAVIGATION_LOCK_DURATION_MS = 700L

private object Routes {
    const val MAIN = "main"
    const val PROGRESS = "progress/{transactionId}"
    const val DETAIL = "detail/{transactionId}"
    const val TRANSACTION_LIST = "transaction-list"
    const val SETTINGS = "settings"
    const val SAF = "saf"
    const val SAF_DETAIL = "saf-detail/{transactionRequestId}"

    fun progress(transactionId: String): String = "progress/${Uri.encode(transactionId)}"
    fun detail(transactionId: String): String = "detail/${Uri.encode(transactionId)}"
    fun safDetail(transactionRequestId: String): String =
        "saf-detail/${Uri.encode(transactionRequestId)}"
}

@Composable
fun SafNavGraph() {
    val navController = rememberNavController()
    var navigationLockedUntil by remember { mutableStateOf(0L) }

    fun beginNavigation(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now < navigationLockedUntil) return false
        navigationLockedUntil = now + NAVIGATION_LOCK_DURATION_MS
        return true
    }

    fun navigateOnce(route: String) {
        if (navController.currentDestination?.route != route && beginNavigation()) {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    fun popBackStackOnce() {
        if (beginNavigation() && !navController.popBackStack()) {
            navigationLockedUntil = 0L
        }
    }

    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) {
            MainScreen(
                onNavigateToTransactionList = { navigateOnce(Routes.TRANSACTION_LIST) },
                onNavigateToSettings = { navigateOnce(Routes.SETTINGS) },
                onNavigateToSaf = { navigateOnce(Routes.SAF) },
                onNavigateToProgress = { navigateOnce(Routes.progress(it)) },
            )
        }
        composable(Routes.TRANSACTION_LIST) {
            TransactionListScreen(
                onNavigateToDetail = { navigateOnce(Routes.detail(it)) },
                onNavigateBack = ::popBackStackOnce,
                onNavigateToProgress = { navigateOnce(Routes.progress(it)) },
            )
        }
        composable(
            route = Routes.PROGRESS,
            arguments = listOf(navArgument("transactionId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val transactionId = Uri.decode(
                backStackEntry.arguments?.getString("transactionId").orEmpty()
            )
            TransactionProgressScreen(
                transactionId = transactionId,
                onNavigateBack = ::popBackStackOnce,
                onNavigateToDetail = { transactionRequestId ->
                    if (beginNavigation()) {
                        navController.navigate(Routes.detail(transactionRequestId)) {
                            popUpTo(Routes.PROGRESS) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("transactionId") { type = NavType.StringType }),
        ) { backStackEntry ->
            TransactionDetailScreen(
                transactionId = Uri.decode(
                    backStackEntry.arguments?.getString("transactionId").orEmpty()
                ),
                onNavigateBack = ::popBackStackOnce,
                onNavigateToProgress = { navigateOnce(Routes.progress(it)) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = ::popBackStackOnce,
                onNavigateToSaf = { navigateOnce(Routes.SAF) },
            )
        }
        composable(Routes.SAF) {
            SafScreen(
                onNavigateBack = ::popBackStackOnce,
                onNavigateToDetail = { navigateOnce(Routes.safDetail(it)) },
            )
        }
        composable(
            route = Routes.SAF_DETAIL,
            arguments = listOf(
                navArgument("transactionRequestId") { type = NavType.StringType }
            ),
        ) { backStackEntry ->
            SafTransactionDetailScreen(
                transactionRequestId = Uri.decode(
                    backStackEntry.arguments?.getString("transactionRequestId").orEmpty()
                ),
                onNavigateBack = ::popBackStackOnce,
            )
        }
    }
}
