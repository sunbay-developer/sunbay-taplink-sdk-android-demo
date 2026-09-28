package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class SafTransactionAmountsTest {

    @Test
    fun zeroTotalAmount_fallsBackToBasePlusTip() {
        val transaction = summary(
            baseAmount = BigDecimal("2190"),
            amount = BigDecimal("2190"),
            tipAmount = BigDecimal("548"),
            totalAmount = BigDecimal.ZERO,
        )

        assertEquals(BigDecimal("2738"), transaction.resolvedTransactionAmount())
    }

    @Test
    fun positiveTotalAmount_isAuthoritative() {
        val transaction = summary(
            baseAmount = BigDecimal("795"),
            amount = BigDecimal("795"),
            tipAmount = BigDecimal("199"),
            totalAmount = BigDecimal("994"),
        )

        assertEquals(BigDecimal("994"), transaction.resolvedTransactionAmount())
    }

    private fun summary(
        baseAmount: BigDecimal?,
        amount: BigDecimal?,
        tipAmount: BigDecimal?,
        totalAmount: BigDecimal?,
    ) = SafUploadSummary(
        transactionRequestId = "request",
        safStatus = SafStatusOption.PENDING,
        offlineApproved = true,
        referenceOrderId = null,
        transactionId = null,
        baseAmount = baseAmount,
        amount = amount,
        tipAmount = tipAmount,
        totalAmount = totalAmount,
        createTime = null,
        receivedAt = null,
        finalResultAt = null,
        transactionResultCode = null,
        transactionResultMsg = null,
        maskedPan = null,
        rrn = null,
        authCode = null,
        batchNo = null,
        statusDescription = null,
        receptionUnknown = false,
        lastError = null,
    )
}
