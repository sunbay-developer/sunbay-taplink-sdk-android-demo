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
import com.sunmi.tapro.taplink.demo.ui.components.useHistoryTwoPanes
import com.sunmi.tapro.taplink.demo.ui.components.HistoryWorkspace
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal

@RunWith(Parameterized::class)
class SafAlignmentVisualTest(private val label: String, private val page: String, private val width: Int, private val height: Int,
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
                        "recent" -> RecentChecksContent(state, {}, {}, {}, detailContent = { id, embedded, back ->
                            RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder = state.recentOrders.first { it.transactionRequestId == id }), id, {}, back, embedded)
                        })
                        "selected" -> {
                            val twoPanes=useHistoryTwoPanes()
                            Scaffold(topBar = { if(twoPanes) Text("Recent Checks", style=MaterialTheme.typography.headlineSmall,modifier=Modifier.padding(16.dp)) }) { padding ->
                            Box(Modifier.fillMaxSize().padding(padding)) {
                                HistoryWorkspace(order.transactionRequestId,
                                    listContent={ LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                        items(state.recentOrders) { entry -> RecentCheckCard(entry, entry.transactionRequestId==order.transactionRequestId, true, {}) }
                                    } },
                                    detailContent={ RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder=order),order.transactionRequestId,{},{},embedded=twoPanes) })
                            }
                        }
                        }
                        "saf" -> SafScreenContent(SafState(offlineModeEnabled = true, isRegistered = true,
                            safConfig = SafConfig(BigDecimal("10000"), BigDecimal("100000"), 100),
                            pendingPage = SafPendingPage(emptyList(), 3, BigDecimal("12044"), BigDecimal("0"), 1, 1, 20)), {}, {}, {})
                        "result" -> RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder = order), order.transactionRequestId, {}, {})
                        "approved" -> RestaurantPaymentResultContent(SafTransactionDetailState(restaurantOrder = order.copy(status = RestaurantPaymentStatus.APPROVED, safStatus = null, offlineApproved = false)), order.transactionRequestId, {}, {})
                        "usb" -> UsbDeviceContent(UsbDeviceState(), {}, {})
                        "progress", "pin", "reconnect", "cancel", "finishing" -> RestaurantPaymentReviewContent(state.copy(
                            isPaying = true, paymentProgress = RestaurantPaymentProgress("demo-request", "ORDER 1042", 4088, "DEMO",
                                stage = when(page) { "pin" -> PaymentStage.PIN; "reconnect" -> PaymentStage.RECONNECTING; "finishing" -> PaymentStage.FINISHING; else -> PaymentStage.CARD },
                                abortState = if(page=="cancel") AbortState.ACKNOWLEDGED else AbortState.IDLE,
                                canQueryResult = page=="cancel", notice = if(page=="cancel") "Waiting for the confirmed transaction result." else null),
                            connectionState = if(page=="reconnect") ConnectionState.Disconnected else connected), {}, {}, {})
                        "add" -> RestaurantCheckoutContent(state.copy(showAddProductDialog = true), {}, {}, {}, {}, {}, {})
                        else -> RestaurantCheckoutContent(state, {}, {}, {}, {}, {}, {})
                    }
                }
            }
        }
    }
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun configs(): List<Array<Any>> = buildList {
        val sizes = listOf(arrayOf<Any>("phone",360,800,false,1f), arrayOf<Any>("short",640,360,false,1f),
            arrayOf<Any>("tablet",1024,720,false,1f), arrayOf<Any>("wide",1280,800,false,1f),
            arrayOf<Any>("large",320,640,false,1.5f), arrayOf<Any>("dark",1024,720,true,1f), arrayOf<Any>("wide-large",1280,800,false,1.5f))
            for(page in listOf("recent","progress","checkout","review")) for(size in sizes) add(arrayOf("$page-${size[0]}",page,*size.drop(1).toTypedArray()))
            add(arrayOf("add-large", "add", 320, 640, false, 1.5f))
            for (page in listOf("empty","add","pin","reconnect","cancel","finishing")) {
                add(arrayOf("$page-phone",page,360,800,false,1f))
                add(arrayOf("$page-short",page,640,360,false,1f))
            }
        }
    }
}
