package com.sunmi.tapro.taplink.demo.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import org.junit.Assert.*
import org.junit.Test

class SafTransactionStatusMapperTest {
    @Test fun localAcceptanceCompletesInteractionWithoutInventingGatewaySuccess() {
        assertTrue(isSafOfflineAcceptanceComplete(true, SafStatusOption.APPROVED))
        assertEquals(TransactionStatus.LOCALLY_ACCEPTED,
            resolveSafTransactionStatus(true, SafStatusOption.APPROVED, null))
    }
    @Test fun approvedSafMarkerPreservesActualDeclineAndSuccess() {
        assertEquals(TransactionStatus.FAILED,
            resolveSafTransactionStatus(true, SafStatusOption.APPROVED, "FAILED"))
        assertEquals(TransactionStatus.SUCCESS,
            resolveSafTransactionStatus(true, SafStatusOption.APPROVED, "SUCCESS"))
        assertFalse(isSafOfflineAcceptanceComplete(true, SafStatusOption.APPROVED, "FAILED"))
        assertFalse(isSafOfflineAcceptanceComplete(true, SafStatusOption.APPROVED, "SUCCESS"))
    }
    @Test fun localVoidAndOrdinaryResultsKeepTheirOwnMeaning() {
        assertFalse(isSafOfflineAcceptanceComplete(true, SafStatusOption.VOIDED))
        assertEquals(TransactionStatus.FAILED, resolveSafTransactionStatus(true, SafStatusOption.VOIDED))
        assertNull(resolveSafTransactionStatus(false, null, "SUCCESS"))
    }

    @Test fun safFinalResultWithoutProvenanceStillUsesInterfaceStatus() {
        assertEquals(TransactionStatus.SUCCESS, resolveSafResultStatus(
            com.sunmi.tapro.taplink.demo.service.SafUploadSummary("original", null, "SUCCESS")))
        assertEquals(TransactionStatus.FAILED, resolveSafResultStatus(
            com.sunmi.tapro.taplink.demo.service.SafUploadSummary("original", null, "FAILED")))
    }

    @Test fun offlineAcceptanceCompletesProgressAndKeepsDistinctPresentation() {
        val state = com.sunmi.tapro.taplink.demo.ui.screens.progress.TransactionProgressState(
            status = TransactionStatus.LOCALLY_ACCEPTED, canRetry = false)
        assertTrue(state.isComplete())
        assertTrue(state.isLocallyAccepted())
        assertFalse(state.isSuccess())
        assertFalse(state.isFailed())
        assertFalse(state.canRetry)
        assertEquals("Accepted offline", state.getStatusDisplayText())
    }
    @Test fun originalQueryAcceptsFinalStatusWithoutProvenanceOrGatewayId() {
        assertEquals(TransactionStatus.FAILED, resolveQueryTransactionStatus(null, "FAILED"))
        assertEquals(TransactionStatus.SUCCESS, resolveQueryTransactionStatus(null, "SUCCESS"))
        assertNull(resolveQueryTransactionStatus(null, null))
        assertEquals(TransactionStatus.FAILED, resolveQueryTransactionStatus(SafStatusOption.VOIDED, null))
    }

    @Test fun processingDoesNotFinishProgressAsOfflineAcceptance() {
        assertFalse(isSafOfflineAcceptanceComplete(true, SafStatusOption.APPROVED, "PROCESSING"))
        assertFalse(isSafOfflineAcceptanceComplete(true, SafStatusOption.APPROVED, "P"))
        assertTrue(isSafOfflineAcceptanceComplete(true, SafStatusOption.APPROVED, "LOCALLY_ACCEPTED"))
        assertEquals(TransactionStatus.PROCESSING,
            resolveQueryTransactionStatus(SafStatusOption.APPROVED, "PROCESSING"))
    }

    @Test fun unknownGatewayStatusDoesNotBecomeLocalAcceptance() {
        assertNull(resolveSafTransactionStatus(true, SafStatusOption.APPROVED, "UNKNOWN"))
    }
}
