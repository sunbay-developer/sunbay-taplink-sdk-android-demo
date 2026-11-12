package com.sunmi.tapro.taplink.saf.ui.screens.detail

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.RestaurantStatusDisplay
import com.sunmi.tapro.taplink.saf.model.restaurantStatusDisplay

enum class SafDetailOperation {
    QUERY,
    UPLOAD,
    VOID,
    REFUND,
}

data class SafTransactionDetailState(
    val transaction: SafUploadSummary? = null,
    val restaurantOrder: RestaurantOrderRecord? = null,
    val latestPaymentResult: PaymentResult? = null,
    val activeOperation: SafDetailOperation? = null,
    val message: Message? = null,
    val queriedPaymentResult: PaymentResult? = null,
)

/** Keep original-query metadata that the SAF summary does not contain. */
val SafTransactionDetailState.originalPaymentMetadata: PaymentResult?
    get() = latestPaymentResult?.takeIf {
        val originalId = transaction?.transactionRequestId ?: restaurantOrder?.transactionRequestId
        originalId == null || it.transactionRequestId.isNullOrBlank() || it.transactionRequestId == originalId
    }

/** Final status, amounts and references come from the merged repository snapshot. */
val SafTransactionDetailState.displayPaymentResult: PaymentResult?
    get() = originalPaymentMetadata.takeUnless { transaction?.isFinal == true }

val SafTransactionDetailState.statusDisplay: RestaurantStatusDisplay
    get() = restaurantStatusDisplay(
        restaurantOrder?.status,
        transaction?.safStatus ?: restaurantOrder?.safStatus,
        transaction?.transactionStatus ?: displayPaymentResult?.transactionStatus,
    )

val SafTransactionDetailState.isPendingSaf: Boolean
    get() = statusDisplay.status == RestaurantPaymentStatus.LOCALLY_ACCEPTED

val SafTransactionDetailState.isApprovedTransaction: Boolean
    get() = statusDisplay.status == RestaurantPaymentStatus.APPROVED
