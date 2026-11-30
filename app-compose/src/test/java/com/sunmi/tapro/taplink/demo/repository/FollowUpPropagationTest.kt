package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_CAPTURE
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_INCREMENTAL
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_PART_REFUNDED
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_REFUNDED
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_VOIDED
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FollowUpPropagationTest {

    private fun bd(v: String) = BigDecimal(v)

    private fun txn(
        id: String,
        type: TransactionType,
        status: TransactionStatus = TransactionStatus.SUCCESS,
        amount: String = "10.00",
        original: String? = null,
        transactionId: String? = null,
        originalTransactionId: String? = null,
        tip: String? = null,
        total: String? = null,
        saf: SafStatusOption? = null,
        offline: Boolean = false,
    ) = Transaction(
        transactionRequestId = id, transactionId = transactionId, type = type,
        amount = bd(amount), totalAmount = total?.let(::bd), currency = "USD",
        status = status, timestamp = 1L, originalTransactionRequestId = original,
        originalTransactionId = originalTransactionId, tipAmount = tip?.let(::bd),
        safStatus = saf, offlineApproved = offline,
    )

    /** Mimics the repository: replace [followUp] in the list, then propagate. */
    private fun commit(list: MutableList<Transaction>, followUp: Transaction) {
        val i = list.indexOfFirst { it.transactionRequestId == followUp.transactionRequestId }
        val old = if (i >= 0) list[i] else followUp.copy(status = TransactionStatus.PROCESSING)
        if (i >= 0) list[i] = followUp else list.add(followUp)
        FollowUpPropagation.apply(list, old, followUp)
    }

    private fun MutableList<Transaction>.get(id: String) = first { it.transactionRequestId == id }

    @Test fun voidMarksOriginalVoided() {
        val list = mutableListOf(txn("S1", TransactionType.SALE))
        commit(list, txn("V1", TransactionType.VOID, original = "S1"))
        assertEquals(RELATED_STATUS_VOIDED, list.get("S1").relatedTransactionStatus)
        assertTrue(list.get("S1").isVoided())
        assertFalse(list.get("S1").canVoid())
        assertFalse(list.get("S1").canRefund())
    }

    @Test fun voidIgnoredWhileProcessing() {
        val list = mutableListOf(txn("S1", TransactionType.SALE))
        commit(list, txn("V1", TransactionType.VOID, TransactionStatus.PROCESSING, original = "S1"))
        assertNull(list.get("S1").relatedTransactionStatus)
    }

    @Test fun voidOfSafOriginalSetsSafVoided() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, saf = SafStatusOption.APPROVED, offline = true))
        commit(list, txn("V1", TransactionType.VOID, original = "S1"))
        assertEquals(SafStatusOption.VOIDED, list.get("S1").safStatus)
    }

    @Test fun localSafVoidMarksOriginalEvenWithoutSuccessStatus() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, saf = SafStatusOption.APPROVED, offline = true))
        commit(list, txn("V1", TransactionType.VOID, TransactionStatus.FAILED, original = "S1", saf = SafStatusOption.VOIDED))
        assertEquals(RELATED_STATUS_VOIDED, list.get("S1").relatedTransactionStatus)
    }

    @Test fun originalIsFoundByTransactionIdWhenRequestIdMissing() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, transactionId = "T-1"))
        commit(list, txn("V1", TransactionType.VOID, originalTransactionId = "T-1"))
        assertEquals(RELATED_STATUS_VOIDED, list.get("S1").relatedTransactionStatus)
    }

    @Test fun unknownOriginalIsIgnored() {
        val list = mutableListOf(txn("S1", TransactionType.SALE))
        commit(list, txn("V1", TransactionType.VOID, original = "NOPE"))
        assertNull(list.get("S1").relatedTransactionStatus)
    }

    @Test fun partialThenFullRefund() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, amount = "10.00"))
        commit(list, txn("R1", TransactionType.REFUND, amount = "4.00", original = "S1"))
        assertEquals(RELATED_STATUS_PART_REFUNDED, list.get("S1").relatedTransactionStatus)
        assertTrue(list.get("S1").canRefund())
        commit(list, txn("R2", TransactionType.REFUND, amount = "6.00", original = "S1"))
        assertEquals(RELATED_STATUS_REFUNDED, list.get("S1").relatedTransactionStatus)
        assertFalse(list.get("S1").canRefund())
    }

    @Test fun failedRefundDoesNotCount() {
        val list = mutableListOf(txn("S1", TransactionType.SALE))
        commit(list, txn("R1", TransactionType.REFUND, TransactionStatus.FAILED, amount = "10.00", original = "S1"))
        assertNull(list.get("S1").relatedTransactionStatus)
    }

    @Test fun refundRepeatedCallbackIsIdempotent() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, amount = "10.00"))
        val refund = txn("R1", TransactionType.REFUND, amount = "4.00", original = "S1")
        commit(list, refund)
        commit(list, refund)
        assertEquals(RELATED_STATUS_PART_REFUNDED, list.get("S1").relatedTransactionStatus)
    }

    @Test fun tipAdjustUpdatesTipAndTotalOnce() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, amount = "10.00", tip = "1.00", total = "11.00"))
        val tip = txn("T1", TransactionType.TIP_ADJUST, tip = "3.00", original = "S1")
        commit(list, tip)
        assertEquals(bd("3.00"), list.get("S1").tipAmount)
        assertEquals(bd("13.00"), list.get("S1").totalAmount)
        commit(list, tip)
        assertEquals(bd("13.00"), list.get("S1").totalAmount)
    }

    @Test fun tipAdjustPrefersTotalReportedByTerminal() {
        val list = mutableListOf(txn("S1", TransactionType.SALE, amount = "10.00"))
        commit(list, txn("T1", TransactionType.TIP_ADJUST, tip = "2.00", total = "12.50", original = "S1"))
        assertEquals(bd("12.50"), list.get("S1").totalAmount)
    }

    @Test fun postAuthMarksAuthCaptured() {
        val list = mutableListOf(txn("A1", TransactionType.AUTH))
        commit(list, txn("P1", TransactionType.POST_AUTH, original = "A1"))
        assertEquals(RELATED_STATUS_CAPTURE, list.get("A1").relatedTransactionStatus)
        assertFalse(list.get("A1").canPostAuth())
        assertFalse(list.get("A1").canIncrementalAuth())
    }

    @Test fun incrementalAuthAddsAmountOnce() {
        val list = mutableListOf(txn("A1", TransactionType.AUTH, amount = "10.00"))
        val inc = txn("I1", TransactionType.INCREMENT_AUTH, amount = "5.00", original = "A1")
        commit(list, inc)
        commit(list, inc)
        assertEquals(RELATED_STATUS_INCREMENTAL, list.get("A1").relatedTransactionStatus)
        assertEquals(bd("15.00"), list.get("A1").totalAmount)
    }
}
