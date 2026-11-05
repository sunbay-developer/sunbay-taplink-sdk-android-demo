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

enum class PaymentStage(val title: String, val instruction: String, val defaultCancelable: Boolean = false) {
    STARTING("Starting payment", "Please wait while the terminal prepares your payment."),
    PREPARING("Preparing terminal", "Keep the terminal connected.", true),
    TIP("Choose a tip", "Make your selection on the payment terminal.", true),
    CARD("Present card", "Tap, insert or swipe your card on the terminal.", true),
    READING("Reading card", "Keep your card in place and follow the terminal."),
    PIN("Enter PIN", "Enter your PIN securely on the payment terminal.", true),
    SIGNATURE("Sign on terminal", "Complete your signature on the payment terminal."),
    MANUAL("Enter card details", "Complete the card entry on the payment terminal.", true),
    APPLICATION("Choose card application", "Make your selection on the payment terminal.", true),
    PROCESSING("Processing payment", "Please wait for the terminal result."),
    REMOVE_CARD("Remove card", "Take your card from the payment terminal."),
    PRINTING("Printing receipt", "Please wait while the terminal finishes."),
    FINISHING("Finishing payment", "Waiting for the confirmed transaction result."),
    RECONNECTING("Reconnecting to terminal", "Keep this screen open while the connection recovers."),
    OFFLINE_ACCEPTANCE("Offline payment", "Review the offline acceptance request."),
    ;

    companion object {
        fun fromEvent(code: String): PaymentStage = when (
            code.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()
        ) {
            "TRANSACTION_INITIATED", "INITIALIZING_READER" -> PREPARING
            "TIP_PROCESSING" -> TIP
            "WAITING_CARD" -> CARD
            "CARD_DETECTED", "READING_CARD", "EMV_PROCESSING", "ENTRY_MODE_CONFIRMED" -> READING
            "WAITING_PIN" -> PIN
            "WAITING_SIGNATURE" -> SIGNATURE
            "WAITING_MANUAL_ENTRY" -> MANUAL
            "WAITING_APP_SELECTION" -> APPLICATION
            "REMOVE_CARD" -> REMOVE_CARD
            "PRINTING" -> PRINTING
            "COMPLETED", "CANCEL", "CARD_REMOVED", "PRINT_COMPLETED", "PRINT_FAILED" -> FINISHING
            "RECONNECTING" -> RECONNECTING
            else -> PROCESSING
        }
    }
}
