package com.sunmi.tapro.taplink.demo.ui.screens.cloud

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import com.android.resources.Density
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Rendering-only fixture; temporarily attach this source directory and Paparazzi to app-compose. */
@RunWith(Parameterized::class)
class CloudTerminalFilterVisualTest(
    private val label: String,
    private val width: Int,
    private val height: Int,
    private val dark: Boolean,
    private val scale: Float,
    private val variant: String,
) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = width, screenHeight = height,
            density = Density.MEDIUM, xdpi = 160, ydpi = 160,
            fontScale = scale, softButtons = false,
            nightMode = if (dark) NightMode.NIGHT else NightMode.NOTNIGHT,
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun render() {
        val request = CloudQueryRequest(
            startTime = "2026-11-11T09:00:00+08:00",
            endTime = "2026-11-12T09:00:00+08:00",
            terminalSn = if (variant == "empty") "" else "P3-SN12345678901234567890123456789",
            filterByTerminal = variant != "all",
            byBatch = variant == "batch",
            batchNo = if (variant == "batch") "1234567890" else "",
        )
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        CloudSyncFiltersDialog(request = request, onApply = {}, onDismiss = {})
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data(): List<Array<Any>> = listOf(
            arrayOf<Any>("p320", 320, 640, false, 1f),
            arrayOf<Any>("p360", 360, 800, false, 1f),
            arrayOf<Any>("l640", 640, 360, false, 1f),
            arrayOf<Any>("t1024", 1024, 720, false, 1f),
            arrayOf<Any>("p360dark", 360, 800, true, 1f),
            arrayOf<Any>("p320fs15", 320, 640, false, 1.5f),
        ).flatMap { config ->
            listOf("all", "selected", "empty", "batch").map { variant ->
                arrayOf("${config[0]}_$variant", config[1], config[2], config[3], config[4], variant)
            }
        }
    }
}
