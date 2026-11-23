package com.sunmi.tapro.taplink.demo.ui.screens.main

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.android.resources.Density
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.OrderItem
import com.sunmi.tapro.taplink.demo.model.Product
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal

/** Rendering-only fixture; temporarily attach this source directory and Paparazzi to app-compose. */
@RunWith(Parameterized::class)
class PortraitHeaderVisualTest(
    private val label: String,
    private val width: Int,
    private val height: Int,
    private val dark: Boolean,
    private val fontScale: Float,
    private val variant: String,
) {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = width,
            screenHeight = height,
            density = Density.MEDIUM,
            xdpi = 160,
            ydpi = 160,
            fontScale = fontScale,
            softButtons = false,
            nightMode = if (dark) NightMode.NIGHT else NightMode.NOTNIGHT,
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test
    fun render() {
        val products = listOf(
            "Flat white" to "4.50",
            "Iced matcha" to "5.50",
            "Butter croissant" to "3.75",
            "Almond cookie" to "2.50",
            "Pour over coffee" to "5.00",
            "Seasonal fruit bowl" to "8.50"
        ).mapIndexed { i, (name, price) -> Product("p$i", name, BigDecimal(price)) }

        val (connectionState, terminals, selectedSn) = when (variant) {
            "single" -> Triple(
                ConnectionState.Connected(ConnectionMode.APP_TO_APP, "SN-A2A-01", "1.0.0"),
                listOf(DemoTerminal("SN-A2A-01", "CONNECTED", "READY", listOf("APP_TO_APP"), "ONLINE")),
                "SN-A2A-01"
            )
            "multi" -> Triple(
                ConnectionState.Connected(ConnectionMode.LAN, "SN-LAN-01", "1.0.0"),
                listOf(
                    DemoTerminal("SN-LAN-01", "CONNECTED", "READY", listOf("LAN"), "ONLINE"),
                    DemoTerminal("SN-LAN-02", "CONNECTED", "BUSY", listOf("LAN"), "ONLINE"),
                    DemoTerminal("SN-USB-01", "CONNECTED", "READY", listOf("USB"), "ONLINE"),
                    DemoTerminal("SN-A2A-01", "CONNECTED", "READY", listOf("APP_TO_APP"), "ONLINE")
                ),
                "SN-LAN-01"
            )
            else -> Triple(ConnectionState.Disconnected, emptyList(), null)
        }

        val items = listOf(OrderItem(products[0], 2), OrderItem(products[2], 1))
        val state = MainState(
            products = products,
            orderItems = items,
            totalAmount = BigDecimal("12.75"),
            connectionStatus = connectionState,
            connectedTerminals = terminals,
            selectedTerminalSn = selectedSn,
            canProcessPayment = true
        )

        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Scaffold(
                        topBar = {
                            ModernTopBar(
                                connectionState = state.connectionStatus,
                                safOfflineModeEnabled = true,
                                onSettingsClick = {},
                                onHistoryClick = {},
                                onSafClick = {},
                                connectedTerminals = state.connectedTerminals,
                                selectedTerminalSn = state.selectedTerminalSn,
                                onSelectTerminal = {}
                            )
                        }
                    ) { padding ->
                        Box(Modifier.fillMaxSize().padding(padding)) {
                            CheckoutWorkspace(state, width > height, {}, {}, {})
                        }
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun configs(): List<Array<Any>> = listOf(
            arrayOf<Any>("p360", 360, 800, false, 1f),
            arrayOf<Any>("p320", 320, 640, false, 1f),
            arrayOf<Any>("l640", 640, 360, false, 1f),
            arrayOf<Any>("t1024", 1024, 720, false, 1f),
            arrayOf<Any>("p360dark", 360, 800, true, 1f),
            arrayOf<Any>("p320fs15", 320, 640, false, 1.5f),
            arrayOf<Any>("p360fs15", 360, 800, false, 1.5f),
        ).flatMap { vp ->
            listOf("disconnected", "single", "multi").map { variant ->
                arrayOf("${vp[0]}_$variant", vp[1], vp[2], vp[3], vp[4], variant)
            }
        }
    }
}
