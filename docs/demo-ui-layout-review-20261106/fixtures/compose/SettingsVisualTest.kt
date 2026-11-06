package com.sunmi.tapro.taplink.demo.ui.screens.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.android.resources.Density
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SettingsVisualTest(private val label: String, private val width: Int, private val scale: Float, private val dark: Boolean) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig(screenWidth = width, screenHeight = 800, fontScale = scale,
        density = Density.MEDIUM, xdpi = 160, ydpi = 160, softButtons = false),
        theme = "android:Theme.Material.Light.NoActionBar")
    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun settings() { paparazzi.snapshot(label) {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            TaplinkTheme(darkTheme = dark) {
                Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        PortraitSettingsList("App-to-App", {}, {})
                    }
                }
            }
        }
    } }
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun configs() = listOf(
            arrayOf<Any>("settings-phone", 360, 1f, false),
            arrayOf<Any>("settings-large-narrow", 320, 1.5f, false),
            arrayOf<Any>("settings-dark", 360, 1f, true)
        )
    }
}
