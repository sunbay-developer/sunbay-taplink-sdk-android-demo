package com.sunmi.tapro.taplink.saf.ui.screens.detail

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.Message

enum class SafDetailOperation {
    QUERY,
    UPLOAD,
    VOID,
    REFUND,
    BATCH_CLOSE,
}

data class SafTransactionDetailState(
    val transaction: SafUploadSummary? = null,
    val latestPaymentResult: PaymentResult? = null,
    val activeOperation: SafDetailOperation? = null,
    val message: Message? = null,
)
