package com.sunmi.tapro.taplink.saf.ui

import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sunmi.tapro.taplink.demo.ui.screens.settings.SettingsScreen
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RecentChecksScreen
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RestaurantCheckoutScreen
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RestaurantCheckoutViewModel
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RestaurantCheckoutViewModelFactory
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RestaurantPaymentReviewScreen
import com.sunmi.tapro.taplink.saf.ui.screens.detail.RestaurantPaymentResultScreen
import com.sunmi.tapro.taplink.saf.ui.screens.saf.SafScreen
import com.sunmi.tapro.taplink.saf.ui.screens.usb.UsbDeviceScreen

private const val NAVIGATION_LOCK_DURATION_MS = 700L

private object Routes {
    const val CHECKOUT = "restaurant-checkout"
    const val REVIEW = "restaurant-review"
    const val RECENT_CHECKS = "restaurant-recent-checks"
    const val RESULT = "restaurant-result/{transactionRequestId}"
    const val SETTINGS = "settings"
    const val SAF = "saf"
    const val USB_DEVICES = "usb-devices"

    fun result(transactionRequestId: String): String =
        "restaurant-result/${Uri.encode(transactionRequestId)}"
}

@Composable
fun SafNavGraph() {
    val navController = rememberNavController()
    val application = LocalContext.current.applicationContext as android.app.Application
    val checkoutViewModel: RestaurantCheckoutViewModel = viewModel(
        factory = RestaurantCheckoutViewModelFactory(application),
    )
    var navigationLockedUntil by remember { mutableLongStateOf(0L) }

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

    NavHost(
        navController = navController,
        startDestination = Routes.CHECKOUT,
        enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 24 } },
        exitTransition = { fadeOut(tween(140)) },
        popEnterTransition = { fadeIn(tween(180)) },
        popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it / 24 } },
    ) {
        composable(Routes.CHECKOUT) {
            RestaurantCheckoutScreen(
                viewModel = checkoutViewModel,
                onReviewCheck = { navigateOnce(Routes.REVIEW) },
                onOpenRecentChecks = { navigateOnce(Routes.RECENT_CHECKS) },
                onOpenSettings = { navigateOnce(Routes.SETTINGS) },
                onOpenSafQueue = { navigateOnce(Routes.SAF) },
                onOpenUsbDevices = { navigateOnce(Routes.USB_DEVICES) },
            )
        }
        composable(Routes.REVIEW) {
            RestaurantPaymentReviewScreen(
                viewModel = checkoutViewModel,
                onBack = ::popBackStackOnce,
                onOpenResult = { requestId ->
                    if (beginNavigation()) {
                        navController.navigate(Routes.result(requestId)) {
                            popUpTo(Routes.CHECKOUT)
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable(Routes.RECENT_CHECKS) {
            RecentChecksScreen(
                viewModel = checkoutViewModel,
                onBack = ::popBackStackOnce,
                onOpenResult = { navigateOnce(Routes.result(it)) },
            )
        }
        composable(
            route = Routes.RESULT,
            arguments = listOf(
                navArgument("transactionRequestId") { type = NavType.StringType }
            ),
        ) { backStackEntry ->
            RestaurantPaymentResultScreen(
                transactionRequestId = Uri.decode(
                    backStackEntry.arguments?.getString("transactionRequestId").orEmpty()
                ),
                onNavigateBack = ::popBackStackOnce,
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
                onNavigateToDetail = { navigateOnce(Routes.result(it)) },
            )
        }
        composable(Routes.USB_DEVICES) {
            UsbDeviceScreen(onNavigateBack = ::popBackStackOnce)
        }
    }
}
