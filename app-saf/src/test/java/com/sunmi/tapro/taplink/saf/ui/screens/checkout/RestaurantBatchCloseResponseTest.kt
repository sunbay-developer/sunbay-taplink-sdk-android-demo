package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.google.gson.Gson
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.OperationGeneration
import com.sunmi.tapro.taplink.demo.service.SafPendingSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class RestaurantBatchCloseResponseTest {
    @Test fun losingOriginalTerminalStopsRecoveryEvenWhenAnotherTerminalStaysConnected() {
        var connection: ConnectionState = ConnectionState.Connected(ConnectionMode.LAN, "A", "")
        val guard = OperationGeneration(isSessionAvailable = {
            isOriginalBatchTerminalConnected("A", connection)
        }) { 7 }
        val recovery = guard.next()
        connection = ConnectionState.Connected(ConnectionMode.LAN, "B", "")
        var batchCalls = 0
        if (guard.isCurrent(recovery)) batchCalls++
        if (guard.owns(recovery) && !guard.isCurrent(recovery)) guard.invalidate()
        connection = ConnectionState.Connected(ConnectionMode.LAN, "A", "")
        if (guard.isCurrent(recovery)) batchCalls++
        assertEquals(0, batchCalls)
    }

    @Test fun uploadFailureKeepsTheOriginalBatchResponseAndPendingSummaryVisible() {
        val summary = SafPendingSummary(2, BigDecimal("1234"), 1)
        val blocked = RestaurantBatchCloseResponse("original-batch", "terminal-A")
            .rejected("317", "Pending SAF transactions", summary)
        val state = RestaurantCheckoutState(batchCloseResponse = blocked)
            .copy(batchCloseError = "Unable to query the SAF upload task")

        assertEquals("317", state.batchCloseResponse?.code)
        assertEquals("Pending SAF transactions", state.batchCloseResponse?.message)
        assertEquals(summary, state.batchCloseResponse?.safPendingSummary)
        assertNull(state.batchCloseResponse?.transactionStatus)
        assertEquals("original-batch", state.batchCloseResponse?.transactionRequestId)
        assertEquals("terminal-A", state.batchCloseResponse?.terminalSn)
    }

    @Test fun retryDisplaysActualTransactionFailureDespiteAcceptedRequestAndClearsOldSummary() {
        val blocked = RestaurantBatchCloseResponse("original-batch", "terminal-A")
            .rejected("317", "Pending SAF transactions", SafPendingSummary(1, BigDecimal("100"), 0))
        val result = Gson().fromJson(
            """{"code":"100","message":"Accepted","transactionStatus":"FAILED",
                "transactionResultCode":"B12","transactionResultMsg":"Settlement failed"}""",
            PaymentResult::class.java,
        )
        val response = blocked.received(result)

        assertEquals("100", response.code)
        assertEquals("FAILED", response.transactionStatus)
        assertEquals("B12", response.transactionResultCode)
        assertEquals("Settlement failed", response.transactionResultMsg)
        assertNull(response.safPendingSummary)
        assertEquals("original-batch", response.transactionRequestId)
    }
}
