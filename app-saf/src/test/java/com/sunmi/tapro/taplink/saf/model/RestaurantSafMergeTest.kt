package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class RestaurantSafMergeTest {
    @Test fun stalePendingPageDoesNotOverwriteSuccessfulDeclinedOrVoidedOrders() {
        val pending = SafUploadSummary("original", SafStatusOption.APPROVED)
        val initial = mergeRestaurantSafResult(null, pending)
        listOf(
            pending.copy(transactionStatus = "SUCCESS"),
            pending.copy(transactionStatus = "FAILED"),
            pending.copy(safStatus = SafStatusOption.VOIDED),
        ).forEach { final ->
            val confirmed = mergeRestaurantSafResult(initial, final)
            assertEquals(confirmed, mergeRestaurantSafResult(confirmed, pending))
            assertEquals(confirmed.status, mergeRestaurantSafResult(confirmed, final).status)
        }
    }

    @Test fun actualFinalWithoutProvenanceReplacesLocalAcceptance() {
        val initial = mergeRestaurantSafResult(null, SafUploadSummary("original", SafStatusOption.APPROVED))
        val result = mergeRestaurantSafResult(initial, SafUploadSummary("original", null, "FAILED"))
        assertEquals(RestaurantPaymentStatus.DECLINED, result.status)
        assertEquals(null, result.safStatus)
    }
    @Test fun staleOriginalQueryAndCancellationUseTheSameConfirmedStatusRules() {
        listOf(RestaurantPaymentStatus.APPROVED, RestaurantPaymentStatus.DECLINED,
            RestaurantPaymentStatus.VOIDED).forEach { status ->
            org.junit.Assert.assertTrue(status.keepsConfirmedSafResult(SafStatusOption.APPROVED, null))
        }
        listOf("C", "CANCELLED", "CANCELED").forEach { raw ->
            val result = mergeRestaurantSafResult(null, SafUploadSummary("original", null, raw))
            assertEquals(RestaurantPaymentStatus.CANCELLED, result.status)
        }
    }
    @Test fun originalTerminalSurvivesFinalResultMergeAndAppRestart() {
        val original = mergeRestaurantSafResult(null, SafUploadSummary("original", null, "PROCESSING"))
            .copy(terminalSn = "terminal-A")
        val final = mergeRestaurantSafResult(original, SafUploadSummary("original", null, "SUCCESS"))
        val gson = com.google.gson.Gson()
        val restored = gson.fromJson(gson.toJson(final), RestaurantOrderRecord::class.java)
        assertEquals("terminal-A", restored.terminalSn)
        assertEquals("original", restored.transactionRequestId)
    }
}
