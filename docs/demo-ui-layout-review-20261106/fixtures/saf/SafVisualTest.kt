package com.sunmi.tapro.taplink.saf

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.service.*
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.saf.model.*
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.*
import com.sunmi.tapro.taplink.saf.ui.screens.saf.*
import com.sunmi.tapro.taplink.saf.ui.screens.detail.*
import com.sunmi.tapro.taplink.saf.ui.screens.usb.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal

@RunWith(Parameterized::class)
class SafVisualTest(private val label: String, private val page: String, private val width: Int, private val height: Int,
    private val dark: Boolean, private val fontScale: Float) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig(
        screenWidth = width, screenHeight = height, density = Density.MEDIUM,
        xdpi = 160, ydpi = 160, fontScale = fontScale,
        orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        softButtons = false), theme = "android:Theme.Material.Light.NoActionBar")

    @Test fun screen() {
        val order = RestaurantOrderRecord("ORDER 1042", "demo-request-1042", "Table 08", DiningMode.DINE_IN,
            "2 × Classic Burger · 1 × Truffle Fries", 3785, 303, 4088, RestaurantSaleMode.AUTO,
            RestaurantPaymentStatus.LOCALLY_ACCEPTED, 1793926800000, 1793926800000,
            safStatus = SafStatusOption.APPROVED, offlineApproved = true)
        val connected = ConnectionState.Connected(ConnectionMode.CABLE, "DEMO", "1.0.5")
        val state = RestaurantCheckoutState(quantities = if (page == "empty") emptyMap() else mapOf("burger" to 2, "fries" to 1),
            connectionState = connected, taxInput = "3.03", terminalOfflineModeEnabled = true,
            menuItems = if(page == "search-empty") emptyList() else defaultRestaurantMenu, recentOrders = listOf(order,
                order.copy(referenceOrderId = "ORDER 1041", transactionRequestId = "demo-request-1041", tableName = "Table 03", status = RestaurantPaymentStatus.APPROVED, safStatus = null),
                order.copy(referenceOrderId = "ORDER 1040", transactionRequestId = "demo-request-1040", tableName = "Takeout", status = RestaurantPaymentStatus.NEEDS_REVIEW, safStatus = null)))
        paparazzi.snapshot(label) {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TaplinkTheme(darkTheme = dark) {
                    when (page) {
                        "cart" -> Surface { CartContent(state, {}, {}, Modifier.fillMaxSize().padding(20.dp)) }
                        "offline-prompt" -> RestaurantPaymentReviewContent(state.copy(offlineAcceptancePrompt = OfflineAcceptancePrompt("demo-request-1042", "ORDER 1042", 4088, 45)), {}, {}, {})
                        "saf-prompt" -> SafScreenContent(SafState(showEnableAuthorizationDialog = true), {}, {}, {})
                        "usb-data" -> UsbDeviceContent(UsbDeviceState(listOf(UsbDeviceInfo(7, "/dev/bus/usb/001/007", "SUNMI Terminal", "SUNMI", "0x2B2E", "0x0021", 0, 0, 0, "2.00", "DEMO-SERIAL", 1, emptyList(), true))), {}, {})
                        "routes" -> Surface { PaymentOptions(state, {}, {}, Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) }
                        "unknown" -> RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder = order.copy(status = RestaurantPaymentStatus.NEEDS_REVIEW, safStatus = null, offlineApproved = false)), order.transactionRequestId, {}, {})
                        "review" -> RestaurantPaymentReviewContent(state, {}, {}, {})
                        "recent" -> RecentChecksContent(state, {}, {}, {})
                        "saf" -> SafScreenContent(SafState(offlineModeEnabled = true, isRegistered = true,
                            safConfig = SafConfig(BigDecimal("10000"), BigDecimal("100000"), 100),
                            pendingPage = SafPendingPage(emptyList(), 3, BigDecimal("12044"), BigDecimal("0"), 1, 1, 20)), {}, {}, {})
                        "result" -> RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder = order), order.transactionRequestId, {}, {})
                        "approved" -> RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder = order.copy(status = RestaurantPaymentStatus.APPROVED, safStatus = null, offlineApproved = false)), order.transactionRequestId, {}, {})
                        "usb" -> UsbDeviceContent(UsbDeviceState(), {}, {})
                        "progress" -> Surface { RestaurantPaymentProgressContent(RestaurantPaymentProgress("demo-request", "ORDER 1042", 4088, "DEMO").onProgress("WAITING_CARD"), true, {}, {}) }
                        else -> RestaurantCheckoutContent(state, {}, {}, {}, {}, {}, {})
                    }
                }
            }
        }
    }
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun configs(): List<Array<Any>> = buildList {
            add(arrayOf("checkout-phone", "checkout", 360, 800, false, 1f))
            add(arrayOf("checkout-narrow", "checkout", 320, 640, false, 1f))
            add(arrayOf("checkout-tablet", "checkout", 1024, 720, false, 1f))
            add(arrayOf("checkout-landscape", "checkout", 640, 360, false, 1f))
            add(arrayOf("checkout-dark", "checkout", 360, 800, true, 1f))
            add(arrayOf("checkout-large-type", "checkout", 360, 800, false, 1.5f))
            add(arrayOf("checkout-empty", "empty", 1024, 720, false, 1f))
            add(arrayOf("checkout-no-results", "search-empty", 360, 800, false, 1f))
            for (page in listOf("review", "saf", "recent", "result")) {
                add(arrayOf("$page-phone", page, 360, 800, false, 1f))
                add(arrayOf("$page-tablet", page, 1024, 720, false, 1f))
                add(arrayOf("$page-large-type", page, 360, 800, false, 1.5f))
                add(arrayOf("$page-dark", page, 360, 800, true, 1f))
            }
            for (page in listOf("review", "saf", "recent", "result")) add(arrayOf("$page-narrow", page, 320, 640, false, 1f))
            add(arrayOf("cart-phone", "cart", 360, 800, false, 1f))
            add(arrayOf("cart-large-type", "cart", 320, 640, false, 1.5f))
            add(arrayOf("offline-prompt", "offline-prompt", 360, 800, false, 1f))
            add(arrayOf("offline-prompt-large-type", "offline-prompt", 320, 640, false, 1.5f))
            add(arrayOf("saf-prompt", "saf-prompt", 360, 800, false, 1f))
            add(arrayOf("saf-prompt-large-type", "saf-prompt", 320, 640, false, 1.5f))
            add(arrayOf("usb-device", "usb-data", 360, 800, false, 1f))
            for (page in listOf("checkout", "review", "saf", "recent", "result")) add(arrayOf("$page-large-narrow", page, 320, 640, false, 1.5f))
            add(arrayOf("routes-phone", "routes", 360, 800, false, 1f))
            add(arrayOf("routes-large-narrow", "routes", 320, 640, false, 1.5f))
            add(arrayOf("result-unknown", "unknown", 360, 800, false, 1f))
            add(arrayOf("approved-phone", "approved", 360, 800, false, 1f))
            add(arrayOf("usb-empty", "usb", 360, 800, false, 1f))
            add(arrayOf("progress-phone", "progress", 360, 800, false, 1f))
        }
    }
}
