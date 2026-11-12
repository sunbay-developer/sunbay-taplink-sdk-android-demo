package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCategory

sealed class RestaurantCheckoutIntent {
    data object ShowAddProduct : RestaurantCheckoutIntent()
    data object HideAddProduct : RestaurantCheckoutIntent()
    data class AddProduct(val name: String, val price: java.math.BigDecimal) : RestaurantCheckoutIntent()
    data class ChangeQuantity(val itemId: String, val delta: Int) : RestaurantCheckoutIntent()
    data class RemoveItem(val itemId: String) : RestaurantCheckoutIntent()
    data class SetCategory(val value: RestaurantMenuCategory) : RestaurantCheckoutIntent()
    data class SetSearchQuery(val value: String) : RestaurantCheckoutIntent()
    data class SetTaxInput(val value: String) : RestaurantCheckoutIntent()
    data class SetSaleMode(val value: RestaurantSaleMode) : RestaurantCheckoutIntent()
    data object RefreshTerminalState : RestaurantCheckoutIntent()
    data object SubmitPayment : RestaurantCheckoutIntent()
    data object RequestAbort : RestaurantCheckoutIntent()
    data object ConfirmAbort : RestaurantCheckoutIntent()
    data object DismissAbort : RestaurantCheckoutIntent()
    data object ShowQueryDialog : RestaurantCheckoutIntent()
    data object HideQueryDialog : RestaurantCheckoutIntent()
    data class QueryTransaction(val transactionId: String, val requestId: String) : RestaurantCheckoutIntent()
    data object DismissQueryResultDialog : RestaurantCheckoutIntent()
    data object QueryActivePayment : RestaurantCheckoutIntent()
    data class BatchClose(val printReceipt: PrintReceipt) : RestaurantCheckoutIntent()
    data object LoadSafPendingTransactions : RestaurantCheckoutIntent()
    data object ClearRecentTransactions : RestaurantCheckoutIntent()
    data object ConfirmBatchCloseSafUpload : RestaurantCheckoutIntent()
    data object CancelBatchCloseSafUpload : RestaurantCheckoutIntent()
    data object DismissBatchCloseResult : RestaurantCheckoutIntent()
    data object AcceptOffline : RestaurantCheckoutIntent()
    data object RejectOffline : RestaurantCheckoutIntent()
    data object DismissMessage : RestaurantCheckoutIntent()
    data object NavigationHandled : RestaurantCheckoutIntent()
}
