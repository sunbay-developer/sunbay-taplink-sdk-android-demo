package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.SafPendingSummary

/** Keeps the batch response separate from later upload/recovery messages. */
data class RestaurantBatchCloseResponse(
    val transactionRequestId: String,
    val terminalSn: String?,
    val code: String? = null,
    val message: String? = null,
    val transactionStatus: String? = null,
    val transactionResultCode: String? = null,
    val transactionResultMsg: String? = null,
    val safPendingSummary: SafPendingSummary? = null,
) {
    fun received(result: PaymentResult): RestaurantBatchCloseResponse = copy(
        code = result.code,
        message = result.message,
        transactionStatus = result.transactionStatus,
        transactionResultCode = result.transactionResultCode,
        transactionResultMsg = result.transactionResultMsg,
        safPendingSummary = null,
    )

    fun rejected(
        code: String,
        message: String,
        summary: SafPendingSummary? = null,
    ): RestaurantBatchCloseResponse = copy(
        code = code,
        message = message,
        transactionStatus = null,
        transactionResultCode = null,
        transactionResultMsg = null,
        safPendingSummary = summary,
    )
}

internal fun isOriginalBatchTerminalConnected(terminalSn: String?, state: ConnectionState): Boolean =
    state is ConnectionState.Connected && (terminalSn == null || state.deviceId == terminalSn)
