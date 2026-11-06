package com.sunmi.tapro.taplink.demo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentStageTest {
    @Test fun bothDemosUseTheSameTerminalStageNames() {
        assertEquals(PaymentStage.CARD, PaymentStage.fromEvent("WaitingCard"))
        assertEquals(PaymentStage.PIN, PaymentStage.fromEvent("WAITING_PIN"))
        assertEquals(PaymentStage.PRINTING, PaymentStage.fromEvent("PRINTING"))
        assertEquals(PaymentStage.RECONNECTING, PaymentStage.fromEvent("RECONNECTING"))
    }

    @Test fun completionEventsStillWaitForThePaymentResult() {
        for (code in listOf("COMPLETED", "CANCEL", "PRINT_COMPLETED", "PRINT_FAILED")) {
            assertEquals(PaymentStage.FINISHING, PaymentStage.fromEvent(code))
        }
        assertEquals(PaymentStage.PROCESSING, PaymentStage.fromEvent("UNRECOGNIZED_EVENT"))
    }
}
