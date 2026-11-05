package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.TransactionAmount
import org.junit.Assert.assertEquals
import com.sunmi.tapro.taplink.saf.ui.screens.detail.isApprovedTransaction
import org.junit.Test
import java.math.BigDecimal

class SafUploadSummaryMapperTest {

    @Test
    fun paymentResultDollars_mapToSafSummaryCentsWithResolvedTotal() {
        val summary = paymentResult().toSafUploadSummary()

        assertEquals(BigDecimal("2190"), summary?.baseAmount)
        assertEquals(BigDecimal("548"), summary?.tipAmount)
        assertEquals(BigDecimal("2738"), summary?.amount)
        assertEquals(BigDecimal("2738"), summary?.totalAmount)
    }

    @Test
    fun gatewayHistoryWithoutSafMarkerSurvivesPersistenceAndEnablesApprovedActions() {
        val response = paymentResult().copy(
            offlineApproved = false, safStatus = null, transactionStatus = "SUCCESS",
        )
        val summary = requireNotNull(response.toSafUploadSummary())
        val gson = com.google.gson.Gson()
        val restored = gson.fromJson(gson.toJson(summary),
            com.sunmi.tapro.taplink.demo.service.SafUploadSummary::class.java)
        assertEquals(null, restored.safStatus)
        assertEquals("SUCCESS", restored.transactionStatus)
        assertEquals(RestaurantPaymentStatus.APPROVED, mergeRestaurantSafResult(null, restored).status)
        org.junit.Assert.assertTrue(
            com.sunmi.tapro.taplink.saf.ui.screens.detail.SafTransactionDetailState(transaction = restored)
                .isApprovedTransaction
        )
    }

    @Test
    fun voidedQueryKeepsLocalVoidWithoutSynthesizingGatewayStatus() {
        val response = paymentResult().copy(safStatus = SafStatusOption.VOIDED, transactionStatus = null)
        val summary = requireNotNull(response.toSafUploadSummary())
        assertEquals(RestaurantPaymentStatus.VOIDED, resolveRestaurantPaymentStatus(response))
        assertEquals(RestaurantPaymentStatus.VOIDED, mergeRestaurantSafResult(null, summary).status)
        assertEquals(null, summary.transactionStatus)
    }

    private fun paymentResult() = PaymentResult(
        code = "100",
        message = "Success",
        traceId = null,
        transactionId = null,
        referenceOrderId = "TABLE12",
        transactionRequestId = "request",
        transactionStatus = "PROCESSING",
        transactionBatchStatus = null,
        relatedTransactionStatus = null,
        transactionType = "SALE",
        amount = TransactionAmount(
            priceCurrency = "USD",
            transAmount = BigDecimal.ZERO,
            orderAmount = BigDecimal("21.90"),
            taxAmount = null,
            serviceFee = null,
            tipAmount = BigDecimal("5.48"),
            cashbackAmount = null,
        ),
        createTime = null,
        completeTime = null,
        cardInfo = null,
        batchNo = null,
        voucherNo = null,
        stan = null,
        rrn = null,
        authCode = null,
        transactionResultCode = null,
        transactionResultMsg = null,
        description = null,
        attach = null,
        receiptJson = null,
        batchCloseInfo = null,
        tipAmount = BigDecimal("5.48"),
        totalAuthorizedAmount = null,
        merchantRefundNo = null,
        originalTransactionId = null,
        originalTransactionRequestId = null,
        offlineApproved = true,
        safStatus = SafStatusOption.APPROVED,
        safDetail = null,
    )
}
