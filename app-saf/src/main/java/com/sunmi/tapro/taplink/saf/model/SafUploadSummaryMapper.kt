package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import java.math.BigDecimal

fun PaymentResult.toSafUploadSummary(
    fallback: SafUploadSummary? = null,
    restaurantOrder: RestaurantOrderRecord? = null,
): SafUploadSummary? {
    val resolvedStatus = safStatus ?: fallback?.safStatus ?: return null
    val requestId = transactionRequestId
        ?: originalTransactionRequestId
        ?: fallback?.transactionRequestId
        ?: restaurantOrder?.transactionRequestId
        ?: return null
    val amounts = amount?.toRestaurantPaymentAmounts(tipAmount)
    val orderAmount = amounts?.orderAmountCents?.let(BigDecimal::valueOf)
    val transactionAmount = amounts?.transactionAmountCents?.let(BigDecimal::valueOf)
    val resolvedTipAmount = amounts?.tipAmountCents?.let(BigDecimal::valueOf)
        ?: tipAmount?.dollarsToCentsExactOrNull()?.let(BigDecimal::valueOf)
    val localTransactionAmount = restaurantOrder?.estimatedTotalCents?.let { estimated ->
        BigDecimal.valueOf(
            estimated + (
                resolvedTipAmount?.toLong()
                    ?: restaurantOrder.tipCents
                    ?: 0L
                )
        )
    }
    return SafUploadSummary(
        transactionRequestId = requestId,
        safStatus = resolvedStatus,
        offlineApproved = offlineApproved || fallback?.offlineApproved == true,
        referenceOrderId = referenceOrderId
            ?: fallback?.referenceOrderId
            ?: restaurantOrder?.referenceOrderId,
        transactionId = transactionId ?: originalTransactionId ?: fallback?.transactionId,
        baseAmount = orderAmount
            ?: fallback?.baseAmount
            ?: restaurantOrder?.subtotalCents?.let(BigDecimal::valueOf),
        amount = transactionAmount
            ?: fallback?.amount
            ?: localTransactionAmount,
        tipAmount = resolvedTipAmount ?: fallback?.tipAmount,
        totalAmount = transactionAmount
            ?: fallback?.totalAmount
            ?: localTransactionAmount,
        createTime = fallback?.createTime ?: restaurantOrder?.createdAt,
        receivedAt = fallback?.receivedAt,
        finalResultAt = fallback?.finalResultAt,
        transactionResultCode = transactionResultCode ?: fallback?.transactionResultCode,
        transactionResultMsg = transactionResultMsg ?: message,
        maskedPan = cardInfo?.maskedPan ?: fallback?.maskedPan,
        rrn = rrn ?: fallback?.rrn,
        authCode = authCode ?: fallback?.authCode,
        batchNo = batchNo ?: fallback?.batchNo,
        statusDescription = safDetail ?: fallback?.statusDescription,
        receptionUnknown = fallback?.receptionUnknown ?: false,
        lastError = fallback?.lastError,
    )
}
