package com.sunmi.tapro.taplink.saf.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sunmi.tapro.taplink.saf.ui.screens.connection.ConnectionScreen
import com.sunmi.tapro.taplink.saf.ui.screens.saf.SafScreen

private object Routes {
    const val CONNECTION = "connection"
    const val SAF = "saf"
}

/**
 * SAF demo navigation: connection screen -> SAF management screen.
 */
@Composable
fun SafNavGraph() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.CONNECTION) {
        composable(Routes.CONNECTION) {
            ConnectionScreen(
                onConnected = { navController.navigate(Routes.SAF) }
            )
        }
        composable(Routes.SAF) {
            SafScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
