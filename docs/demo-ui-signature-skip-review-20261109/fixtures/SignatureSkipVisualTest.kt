package com.sunmi.tapro.taplink.demo.ui.screens.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Rendering-only fixture for the signature Skip option; attached temporarily when running Paparazzi. */
@RunWith(Parameterized::class)
class SignatureSkipVisualTest(
    private val label: String,
    private val width: Int, private val height: Int,
    private val dark: Boolean, private val scale: Float,
    private val variant: String, private val bottom: Boolean
) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(screenWidth = width, screenHeight = height,
            density = Density.MEDIUM, xdpi = 160, ydpi = 160,
            fontScale = scale, softButtons = false,
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT),
        theme = "android:Theme.Material.Light.NoActionBar"
    )

    @Test fun render() {
        val state = when (variant) {
            "default" -> SettingsState(signatureEnabled = true)
            else -> SettingsState(
                signatureEnabled = true,
                signatureUseHostConfig = false,
                signatureMode = SignatureMode.ON_SCREEN,
                signatureThresholdEnabled = true,
                signatureSkipOption = SignatureSkipOption.REQUIRE_SIGNATURE,
            )
        }
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        val scroll = remember { ScrollState(if (bottom) Int.MAX_VALUE else 0) }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Column(
                                Modifier.widthIn(max = 720.dp).verticalScroll(scroll).padding(16.dp)
                            ) {
                                ParameterConfigurationSectionContent(state = state, onIntent = {})
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data(): List<Array<Any>> {
            val configs = listOf(
                arrayOf<Any>("p320", 320, 640, false, 1f),
                arrayOf<Any>("p360", 360, 800, false, 1f),
                arrayOf<Any>("l640", 640, 360, false, 1f),
                arrayOf<Any>("t1024", 1024, 720, false, 1f),
                arrayOf<Any>("p360dark", 360, 800, true, 1f),
                arrayOf<Any>("t1024dark", 1024, 720, true, 1f),
                arrayOf<Any>("p320fs15", 320, 640, false, 1.5f),
            )
            return configs.flatMap { c ->
                listOf("default", "required").flatMap { v ->
                    listOf(false, true).map { b ->
                        arrayOf("${c[0]}_${v}_${if (b) "bottom" else "top"}", c[1], c[2], c[3], c[4], v, b)
                    }
                }
            }
        }
    }
}
