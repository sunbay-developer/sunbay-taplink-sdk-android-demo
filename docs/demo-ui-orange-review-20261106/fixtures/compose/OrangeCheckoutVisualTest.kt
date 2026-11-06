package com.sunmi.tapro.taplink.demo.ui.screens.main

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.model.*
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal

@RunWith(Parameterized::class)
class OrangeCheckoutVisualTest(private val label: String, private val width: Int, private val height: Int,
    private val dark: Boolean, private val fontScale: Float, private val populated: Boolean) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig(
        screenWidth = width, screenHeight = height, density = Density.MEDIUM,
        xdpi = 160, ydpi = 160, fontScale = fontScale,
        orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        softButtons = false), theme = "android:Theme.Material.Light.NoActionBar")

    @Test fun checkout() {
        val products = listOf("Flat white" to "4.50", "Iced matcha" to "5.50", "Butter croissant" to "3.75",
            "Almond cookie" to "2.50", "Pour over coffee" to "5.00", "Seasonal fruit bowl" to "8.50")
            .mapIndexed { i, (name, price) -> Product("p$i", name, BigDecimal(price)) }
        val items = if (populated) listOf(OrderItem(products[0], 2), OrderItem(products[2], 1)) else emptyList()
        val state = MainState(products = products, orderItems = items, totalAmount = BigDecimal(if (populated) "12.75" else "0"),
            connectionStatus = ConnectionState.Disconnected, canProcessPayment = populated)
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Scaffold(topBar = { ModernTopBar(state.connectionStatus, true, {}, {}, {}) }) { padding ->
                        Box(Modifier.fillMaxSize().padding(padding)) {
                            CheckoutWorkspace(state, width > height, {}, {}, {})
                        }
                    }
                }
            }
        }
    }
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun configs() = listOf(
            arrayOf<Any>("phone-empty", 360, 800, false, 1f, false),
            arrayOf<Any>("phone-order", 360, 800, false, 1f, true),
            arrayOf<Any>("narrow-order", 320, 640, false, 1f, true),
            arrayOf<Any>("tablet-order", 1024, 720, false, 1f, true),
            arrayOf<Any>("short-landscape", 640, 360, false, 1f, true),
            arrayOf<Any>("phone-dark", 360, 800, true, 1f, true),
            arrayOf<Any>("large-narrow", 320, 640, false, 1.5f, true),
            arrayOf<Any>("large-type", 360, 800, false, 1.5f, true)
        )
    }
}
