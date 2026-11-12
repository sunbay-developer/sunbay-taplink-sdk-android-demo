package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.BatchCloseInfo
import com.sunmi.tapro.taplink.saf.model.DiningMode
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuItem
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCategory
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode

data class OfflineAcceptancePrompt(
    val transactionRequestId: String,
    val referenceOrderId: String,
    val amountCents: Long,
    val remainingSeconds: Int,
)

data class RestaurantCheckoutState(
    val menuItems: List<RestaurantMenuItem> = defaultRestaurantMenu,
    val quantities: Map<String, Int> = emptyMap(),
    val selectedCategory: RestaurantMenuCategory = RestaurantMenuCategory.ALL,
    val searchQuery: String = "",
    val showAddProductDialog: Boolean = false,
    val tableName: String = "Current Order",
    val diningMode: DiningMode = DiningMode.TAKEOUT,
    val taxInput: String = "0.00",
    val saleMode: RestaurantSaleMode = RestaurantSaleMode.AUTO,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val networkStatus: String = "UNKNOWN",
    val terminalOfflineModeEnabled: Boolean? = null,
    val isLoadingTerminalState: Boolean = false,
    val isPaying: Boolean = false,
    val isQuerying: Boolean = false,
    val showQueryDialog: Boolean = false,
    val queriedPaymentResult: com.sunmi.tapro.taplink.demo.service.PaymentResult? = null,
    val paymentProgress: RestaurantPaymentProgress? = null,
    val showAbortConfirmation: Boolean = false,
    val isBatchClosing: Boolean = false,
    val isLoadingSafPending: Boolean = false,
    val showBatchCloseResultDialog: Boolean = false,
    val batchCloseResult: BatchCloseInfo? = null,
    val batchCloseBatchNo: String? = null,
    val batchCloseResponse: RestaurantBatchCloseResponse? = null,
    val batchCloseError: String? = null,
    val batchCloseProgressMessage: String? = null,
    val showBatchCloseSafPendingDialog: Boolean = false,
    val batchCloseSafPendingMessage: String? = null,
    val progressMessage: String? = null,
    val offlineAcceptancePrompt: OfflineAcceptancePrompt? = null,
    val recentOrders: List<RestaurantOrderRecord> = emptyList(),
    val message: Message? = null,
    val navigationRequestId: String? = null,
) {
    val subtotalCents: Long
        get() = menuItems.sumOf { item ->
            item.priceCents * (quantities[item.id] ?: 0)
        }

    val taxCents: Long?
        get() = com.sunmi.tapro.taplink.saf.util.RestaurantAmount.parseUsdToCents(taxInput)

    val estimatedTotalCents: Long
        get() = subtotalCents + (taxCents ?: 0L)

    val visibleMenuItems: List<RestaurantMenuItem>
        get() = menuItems.filter { item ->
            val categoryMatches = when (selectedCategory) {
                RestaurantMenuCategory.ALL -> true
                RestaurantMenuCategory.FAVORITES -> item.id in favoriteMenuItemIds
                else -> item.category == selectedCategory
            }
            val queryMatches = searchQuery.isBlank() ||
                item.name.contains(searchQuery.trim(), ignoreCase = true) ||
                item.description.contains(searchQuery.trim(), ignoreCase = true)
            categoryMatches && queryMatches
        }
}

val defaultRestaurantMenu = listOf(
    RestaurantMenuItem(
        "burger",
        "Classic Burger",
        1495,
        RestaurantMenuCategory.ENTREES,
        "Angus beef, cheddar, lettuce, house sauce",
    ),
    RestaurantMenuItem(
        "salmon",
        "Grilled Salmon",
        2495,
        RestaurantMenuCategory.ENTREES,
        "Herb butter and seasonal vegetables",
    ),
    RestaurantMenuItem(
        "pasta",
        "House Pasta",
        1895,
        RestaurantMenuCategory.ENTREES,
        "Tomato cream, parmesan and fresh basil",
    ),
    RestaurantMenuItem(
        "salad",
        "Caesar Salad",
        1095,
        RestaurantMenuCategory.SIDES,
        "Romaine, parmesan and garlic croutons",
    ),
    RestaurantMenuItem(
        "fries",
        "Truffle Fries",
        795,
        RestaurantMenuCategory.SIDES,
        "Parmesan, herbs and truffle oil",
    ),
    RestaurantMenuItem(
        "tea",
        "Iced Tea",
        395,
        RestaurantMenuCategory.DRINKS,
        "Fresh brewed black tea",
    ),
)

private val favoriteMenuItemIds = setOf("burger", "salmon", "fries")
