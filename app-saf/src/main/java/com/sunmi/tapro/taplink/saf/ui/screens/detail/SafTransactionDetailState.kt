package com.sunmi.tapro.taplink.saf.ui.screens.detail

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord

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
)
