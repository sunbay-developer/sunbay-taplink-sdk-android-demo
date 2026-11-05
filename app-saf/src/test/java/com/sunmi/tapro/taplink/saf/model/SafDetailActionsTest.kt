package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.ui.screens.detail.SafTransactionDetailState
import com.sunmi.tapro.taplink.saf.ui.screens.detail.isPendingSaf
import com.sunmi.tapro.taplink.saf.ui.screens.detail.isApprovedTransaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafDetailActionsTest {
    @Test fun localAcceptanceAllowsUploadButRequiresFinalApprovalForRefund() {
        val state = SafTransactionDetailState(transaction = SafUploadSummary("original", SafStatusOption.APPROVED))
        assertTrue(state.isPendingSaf)
        assertFalse(state.isApprovedTransaction)
        val approved = state.copy(transaction = state.transaction!!.copy(transactionStatus = "SUCCESS"))
        assertFalse(approved.isPendingSaf)
        assertTrue(approved.isApprovedTransaction)
        val declined = state.copy(transaction = state.transaction!!.copy(transactionStatus = "FAILED"))
        assertFalse(declined.isPendingSaf)
        assertFalse(declined.isApprovedTransaction)
    }
    @Test fun confirmedLocalVoidAndMissingProvenanceKeepTheirActualMeaning() {
        val voided = SafTransactionDetailState(transaction = SafUploadSummary("original", SafStatusOption.VOIDED))
        assertFalse(voided.isPendingSaf)
        assertFalse(voided.isApprovedTransaction)
        val gateway = SafTransactionDetailState(transaction = SafUploadSummary("original", null, "SUCCESS"))
        assertFalse(gateway.isPendingSaf)
        assertTrue(gateway.isApprovedTransaction)
    }
}
