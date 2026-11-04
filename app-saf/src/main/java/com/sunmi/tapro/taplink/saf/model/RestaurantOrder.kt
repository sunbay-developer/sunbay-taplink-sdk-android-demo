package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.service.SafStatusOption

data class RestaurantMenuItem(
    val id: String,
    val name: String,
    val priceCents: Long,
    val category: RestaurantMenuCategory,
    val description: String,
)

enum class RestaurantMenuCategory(val displayName: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    ENTREES("Entrees"),
    SIDES("Sides"),
    DRINKS("Drinks"),
}

enum class DiningMode {
    DINE_IN,
    TAKEOUT,
}

enum class RestaurantSaleMode(val displayName: String, val safMode: SafModeOption?) {
    AUTO("Auto: online first, terminal SAF fallback", null),
    ONLINE_ONLY("Online only", SafModeOption.ONLINE_ONLY),
    OFFLINE_ONLY("Offline only", SafModeOption.OFFLINE_ONLY),
}

enum class RestaurantPaymentStatus {
    READY,
    PROCESSING,
    LOCALLY_ACCEPTED,
    APPROVED,
    DECLINED,
    CANCELLED,
    NEEDS_REVIEW,
    VOIDED,
}

enum class RestaurantRelatedTransactionType {
    REFUND,
    VOID,
}

data class RestaurantRelatedTransaction(
    val transactionRequestId: String,
    val originalTransactionRequestId: String,
    val type: RestaurantRelatedTransactionType,
    val status: RestaurantPaymentStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val amountCents: Long? = null,
    val transactionId: String? = null,
    val resultCode: String? = null,
    val resultMessage: String? = null,
)

fun RestaurantPaymentStatus.displayText(): String = when (this) {
    RestaurantPaymentStatus.READY -> "Ready"
    RestaurantPaymentStatus.PROCESSING -> "Processing"
    RestaurantPaymentStatus.LOCALLY_ACCEPTED -> "Locally accepted — pending final approval"
    RestaurantPaymentStatus.APPROVED -> "Approved"
    RestaurantPaymentStatus.DECLINED -> "Declined"
    RestaurantPaymentStatus.CANCELLED -> "Cancelled"
    RestaurantPaymentStatus.NEEDS_REVIEW -> "Status unknown — query required"
    RestaurantPaymentStatus.VOIDED -> "Voided"
}

data class RestaurantOrderRecord(
    val referenceOrderId: String,
    val transactionRequestId: String,
    val tableName: String,
    val diningMode: DiningMode,
    val lineSummary: String,
    val subtotalCents: Long,
    val taxCents: Long,
    val estimatedTotalCents: Long,
    val saleMode: RestaurantSaleMode,
    val status: RestaurantPaymentStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val transactionId: String? = null,
    val resultCode: String? = null,
    val resultMessage: String? = null,
    val safStatus: SafStatusOption? = null,
    val offlineApproved: Boolean = false,
    val tipCents: Long? = null,
    val finalTotalCents: Long? = null,
    val relatedTransactions: List<RestaurantRelatedTransaction> = emptyList(),
)

fun resolveRestaurantPaymentStatus(result: PaymentResult): RestaurantPaymentStatus = when {
    result.isSuccess() -> RestaurantPaymentStatus.APPROVED
    result.isProcessing() && result.offlineApproved ->
        RestaurantPaymentStatus.LOCALLY_ACCEPTED
    result.isProcessing() -> RestaurantPaymentStatus.PROCESSING
    result.isCancelled() -> RestaurantPaymentStatus.CANCELLED
    else -> RestaurantPaymentStatus.DECLINED
}

fun resolveRestaurantSafStatus(status: SafStatusOption): RestaurantPaymentStatus = when (status) {
    SafStatusOption.PENDING,
    SafStatusOption.PROCESSING -> RestaurantPaymentStatus.LOCALLY_ACCEPTED
    SafStatusOption.APPROVED -> RestaurantPaymentStatus.APPROVED
    SafStatusOption.DECLINED -> RestaurantPaymentStatus.DECLINED
    SafStatusOption.VOIDED -> RestaurantPaymentStatus.VOIDED
}
