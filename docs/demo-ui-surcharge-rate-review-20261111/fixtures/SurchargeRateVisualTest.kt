package com.sunmi.tapro.taplink.demo.ui.screens.settings

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.LocalSurchargePreferences.SurchargeSettings
import com.sunmi.tapro.taplink.demo.service.SurchargeRemovalInfo
import com.sunmi.tapro.taplink.demo.ui.components.AdditionalAmountsDialog
import com.sunmi.tapro.taplink.demo.ui.components.SurchargeRemovalDialog
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import java.math.BigDecimal
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Rendering-only fixture for the Sale surcharge rate settings and Debit prompt; attached temporarily. */
@RunWith(Parameterized::class)
class SurchargeRateVisualTest(
    private val label: String,
    private val width: Int, private val height: Int,
    private val dark: Boolean, private val scale: Float,
    private val variant: String
) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(screenWidth = width, screenHeight = height,
            density = Density.MEDIUM, xdpi = 160, ydpi = 160,
            fontScale = scale, softButtons = false,
            orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT),
        theme = "android:Theme.Material.Light.NoActionBar"
    )

    @Test fun render() {
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        when (variant) {
                            "prompt" -> SurchargeRemovalDialog(
                                info = SurchargeRemovalInfo("TXN1", "ORDER1", BigDecimal("0.30"),
                                    BigDecimal("10.30"), BigDecimal("10.00"), 60),
                                onRemoveSurcharge = {}, onCancelSale = {}
                            )
                            "amounts" -> AdditionalAmountsDialog(onDismiss = {}, onConfirm = {}, surchargeRateMode = true)
                            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                Column(Modifier.widthIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                                    SurchargeConfigSectionContent(state = stateFor(variant), onIntent = {})
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stateFor(variant: String) = when (variant) {
        "off" -> SettingsState()
        "invalid" -> SettingsState(surcharge = SurchargeSettings(enabled = true))
        "host" -> SettingsState(surcharge = SurchargeSettings(enabled = true, useHostConfig = true),
            selectedMode = ConnectionMode.CLOUD)
        else -> SettingsState(surcharge = SurchargeSettings(enabled = true, rate = "3.5", posConfirmation = true))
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
                listOf("off", "invalid", "custom", "host", "prompt", "amounts").map { v ->
                    arrayOf("${c[0]}_$v", c[1], c[2], c[3], c[4], v)
                }
            }
        }
    }
}
