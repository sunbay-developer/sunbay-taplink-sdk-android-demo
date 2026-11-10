package com.sunmi.tapro.taplink.demo.ui.screens.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState
import com.sunmi.tapro.taplink.demo.repository.unlistedLanEndpoint
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.ui.components.ConnectedDevicesContent
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Rendering-only fixture, enabled through a temporary Paparazzi source set. */
@RunWith(Parameterized::class)
class LegacyLanVisualTest(val label: String, val width: Int, val height: Int, val scale: Float, val dark: Boolean, val mixed: Boolean) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig(
        screenWidth = width, screenHeight = height, density = Density.MEDIUM,
        xdpi = 160, ydpi = 160, fontScale = scale, softButtons = false,
        orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT),
        theme = "android:Theme.Material.Light.NoActionBar")

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun render() {
        val endpoint = LanEndpoint("192.168.188.155", "8443")
        val other = endpoint.copy(ip = "192.168.188.156")
        val state = SettingsState(selectedMode = ConnectionMode.CROSS_DEVICE, crossDeviceIpAddress = endpoint.ip,
            crossDevicePort = endpoint.port, additionalEndpoints = if (mixed) listOf(other) else emptyList())
        val directory = if (mixed) TerminalDirectoryState().bound(other, "TEST-TERMINAL-B").refreshed(
            listOf(DemoTerminal("TEST-TERMINAL-B", "CONNECTED", "BUSY", listOf("LAN"), "ONLINE"))) else TerminalDirectoryState()
        val connection = ConnectionState.Connected(ConnectionMode.CROSS_DEVICE, "unknown", "unknown", endpoint)
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Scaffold(topBar = { TopAppBar(title = { Text("Connection") }) }) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(
                            rememberScrollState(initial = if (label.endsWith("bottom")) 10000 else 0)).padding(16.dp)) {
                            LanAddressListContent(state, directory, connection) {}
                            Spacer(Modifier.height(20.dp))
                            ConnectedDevicesContent(directory, {}, {}, {}, directory.unlistedLanEndpoint(connection))
                        }
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun configs(): List<Array<Any>> {
            val sizes = listOf(arrayOf<Any>("narrow",320,640,1f,false), arrayOf<Any>("phone",360,800,1f,false),
                arrayOf<Any>("short",640,360,1f,false), arrayOf<Any>("tablet",1024,720,1f,false),
                arrayOf<Any>("large",320,640,1.5f,false), arrayOf<Any>("dark",360,800,1f,true))
            val cases = listOf(false,true).flatMap { mixed -> sizes.map { s ->
                arrayOf<Any>("${if(mixed) "mixed" else "legacy"}-${s[0]}",*s.drop(1).toTypedArray(),mixed)
            } }
            return cases + cases.filter { it[0].toString().endsWith("short") || it[0].toString().endsWith("large") }
                .map { it.copyOf().apply { this[0] = "${this[0]}-bottom" } }
        }
    }
}
