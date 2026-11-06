package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.demo.service.HeadlessProgressEvent

/** Presentation of an in-flight request; only the original payment result ends the payment. */
data class RestaurantPaymentProgress(
    val transactionRequestId: String,
    val referenceOrderId: String,
    val amountCents: Long,
    val terminalSn: String?,
    val amountIncludesTip: Boolean = false,
    val lastEventId: String? = null,
    val lastEventTimestamp: Long? = null,
    val stage: PaymentStage = PaymentStage.STARTING,
    val terminalCancelable: Boolean? = null,
    val abortState: AbortState = AbortState.IDLE,
    val notice: String? = null,
    val canQueryResult: Boolean = false,
    val isQuerying: Boolean = false,
) {
    val canAbort: Boolean
        get() = abortState == AbortState.IDLE && !isQuerying &&
            (terminalCancelable ?: stage.defaultCancelable)

    fun onProgress(code: String, cancelable: Boolean? = null): RestaurantPaymentProgress = copy(
        stage = PaymentStage.fromEvent(code),
        terminalCancelable = cancelable,
    )

    fun onHeadlessProgress(event: HeadlessProgressEvent): RestaurantPaymentProgress {
        if (event.transactionRequestId?.let { it != transactionRequestId } == true ||
            event.referenceOrderId?.let { it != referenceOrderId } == true ||
            (event.eventId != null && event.eventId == lastEventId) ||
            (lastEventTimestamp != null && event.timestamp < lastEventTimestamp)
        ) return this
        return onProgress(event.eventCode, event.cancelable).copy(
            lastEventId = event.eventId, lastEventTimestamp = event.timestamp,
        )
    }

    fun requestAbort(): RestaurantPaymentProgress =
        if (canAbort) copy(abortState = AbortState.REQUESTING, notice = null) else this

    fun abortResponse(accepted: Boolean, message: String): RestaurantPaymentProgress = copy(
        abortState = if (accepted) AbortState.ACKNOWLEDGED else AbortState.IDLE,
        notice = message,
        canQueryResult = true,
    )
}

enum class AbortState { IDLE, REQUESTING, ACKNOWLEDGED }

typealias PaymentStage = com.sunmi.tapro.taplink.demo.ui.components.PaymentStage
