package com.sunmi.tapro.taplink.demo.ui.components

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.ui.screens.settings.table.SettingsTableScreen
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Rendering-only fixture; attached temporarily when running Paparazzi. */
@RunWith(Parameterized::class)
class ConnectedDevicesVisualTest(
    private val label: String, private val page: String,
    private val width: Int, private val height: Int,
    private val dark: Boolean, private val scale: Float
) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(screenWidth = width, screenHeight = height,
            density = Density.MEDIUM, xdpi = 160, ydpi = 160,
            fontScale = scale, softButtons = false,
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT),
        theme = "android:Theme.Material.Light.NoActionBar"
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun render() {
        val first = DemoTerminal("P339252L11100", "CONNECTED", "READY", listOf("LAN"), "ONLINE")
        val state = when (page) {
            "empty" -> TerminalDirectoryState()
            "single" -> TerminalDirectoryState(terminals = listOf(first))
            "mixed" -> TerminalDirectoryState(terminals = listOf(
                first,
                first.copy(terminalSn = "P339252L11101", availability = "BUSY", modes = listOf("CABLE"), networkStatus = "OFFLINE"),
                first.copy(terminalSn = "P339252L11102", state = "RECOVERING", availability = "RECOVERING", networkStatus = "UNKNOWN"),
                first.copy(terminalSn = "P339252L11103", availability = "NOT_READY", modes = listOf("LAN", "CABLE"))
            ))
            else -> TerminalDirectoryState(terminals = listOf(
                first.copy(terminalSn = "TERMINAL-1234567890-1234567890-1234567890", state = "AWAITING_CONNECTION",
                    availability = "UNKNOWN", modes = listOf("LAN", "CABLE", "APP_TO_APP", "FUTURE_MODE"), networkStatus = "UNKNOWN")
            ), error = "Unable to refresh devices. Check the connection and try again.")
        }
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Scaffold(topBar = {
                        TopAppBar(title = { Text(if (width >= 1000) "Settings" else "Connection") },
                            navigationIcon = { IconButton(onClick = {}) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            } })
                    }) { padding ->
                        Box(Modifier.fillMaxSize().padding(padding)) {
                            if (width >= 1000) {
                                SettingsTableScreen(
                                    sectionTitle = "Connection",
                                    sidebar = {
                                        Column(Modifier.width(240.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Connection", style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.primary)
                                            Text("Merchant profile")
                                            Text("Tip")
                                            Text("Tax")
                                            Text("Diagnostics")
                                        }
                                    },
                                    detailContent = { ConnectedDevicesContent(state, {}, {}, {}) }
                                )
                            } else {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(initial = if (label.endsWith("bottom")) 10000 else 0)).padding(16.dp)) {
                                    ConnectedDevicesContent(state, {}, {}, {})
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}")
        fun configs(): List<Array<Any>> {
            val sizes = listOf(
                arrayOf<Any>("narrow", 320, 640, false, 1f),
                arrayOf<Any>("phone", 360, 800, false, 1f),
                arrayOf<Any>("short", 640, 360, false, 1f),
                arrayOf<Any>("tablet", 1024, 720, false, 1f),
                arrayOf<Any>("large", 320, 640, false, 1.5f),
                arrayOf<Any>("dark-phone", 360, 800, true, 1f),
                arrayOf<Any>("dark-tablet", 1024, 720, true, 1f)
            )
            val cases = listOf("empty", "single", "mixed", "edge").flatMap { page ->
                sizes.map { size -> arrayOf("$page-${size[0]}", page, *size.drop(1).toTypedArray()) }
            }
            return cases + cases.filter { it[0] == "mixed-large" || it[0] == "mixed-short" }
                .map { it.copyOf().apply { this[0] = "${this[0]}-bottom" } }
        }
    }
}
