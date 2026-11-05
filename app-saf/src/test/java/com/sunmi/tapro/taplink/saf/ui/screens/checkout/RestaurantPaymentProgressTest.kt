package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.demo.service.HeadlessProgressEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestaurantPaymentProgressTest {
    private fun initial() = RestaurantPaymentProgress("original", "order", 1234, "terminal-A")

    @Test fun stageInstructionsFollowActualTerminalEvents() {
        assertFalse(initial().canAbort)
        assertEquals(PaymentStage.CARD, initial().onProgress("WaitingCard").stage)
        assertTrue(initial().onProgress("WAITING_CARD").canAbort)
        assertFalse(initial().onProgress("ONLINE_PROCESSING").canAbort)
        assertEquals(PaymentStage.REMOVE_CARD, initial().onProgress("REMOVE_CARD").stage)
        assertEquals(PaymentStage.FINISHING, initial().onProgress("COMPLETED").stage)
    }

    @Test fun headlessCancelableOverridesLegacyStageAndRejectsOtherOrOldEvents() {
        val first = HeadlessProgressEvent("WAITING_CARD", "Card", "e1", "original", "order", true, 1)
        val waiting = initial().onHeadlessProgress(first)
        val processing = waiting.onHeadlessProgress(first.copy(
            eventCode = "ONLINE_PROCESSING", eventId = "e2", timestamp = 2, cancelable = false))
        assertFalse(processing.canAbort)
        assertEquals(processing, processing.onHeadlessProgress(first))
        assertEquals(processing, processing.onHeadlessProgress(first.copy(transactionRequestId = "another", timestamp = 3)))
        assertFalse(waiting.onHeadlessProgress(first.copy(eventId = "e3", timestamp = 3, cancelable = false)).canAbort)
    }

    @Test fun abortAcknowledgmentKeepsOriginalIdentityAndWaitsForPaymentResult() {
        val requested = initial().onProgress("WAITING_CARD").requestAbort()
        assertEquals(AbortState.REQUESTING, requested.abortState)
        assertFalse(requested.canAbort)
        assertEquals(requested, requested.requestAbort())
        val acknowledged = requested.abortResponse(true, "Awaiting original result")
        assertEquals("original", acknowledged.transactionRequestId)
        assertEquals("terminal-A", acknowledged.terminalSn)
        assertEquals(AbortState.ACKNOWLEDGED, acknowledged.abortState)
        assertFalse(acknowledged.canAbort)
        assertTrue(acknowledged.canQueryResult)
        assertEquals(PaymentStage.CARD, acknowledged.stage)
    }

    @Test fun rejectedAbortKeepsPaymentActiveAndPermitsQuery() {
        val rejected = initial().onProgress("WAITING_CARD").requestAbort().abortResponse(false, "Busy")
        assertEquals(AbortState.IDLE, rejected.abortState)
        assertTrue(rejected.canAbort)
        assertTrue(rejected.canQueryResult)
        assertEquals("Busy", rejected.notice)
        assertEquals(1234, rejected.amountCents)
    }
}
