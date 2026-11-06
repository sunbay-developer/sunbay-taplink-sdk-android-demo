package com.sunmi.tapro.taplink.demo.service

import com.sunmi.tapro.taplink.sdk.model.request.QueryRequest

/** Preserve null versus explicit blank SN so the SDK owns routing and validation. */
internal object SdkQueryRequests {
    fun create(transactionRequestId: String, terminalSn: String?, transactionId: String? = null): QueryRequest =
        QueryRequest().setTransactionRequestId(transactionRequestId).setTerminalSn(terminalSn).apply {
            transactionId?.let(::setTransactionId)
        }
}
