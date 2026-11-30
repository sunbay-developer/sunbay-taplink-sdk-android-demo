package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary

internal fun mergeRestaurantSafResult(
    existing: RestaurantOrderRecord?,
    result: SafUploadSummary,
): RestaurantOrderRecord {
    if (existing?.status?.keepsConfirmedSafResult(result.safStatus, result.transactionStatus) == true) {
        return existing
    }
    // A confirmed void is terminal; later upload/query/list results must not revive the record.
    if (existing?.status == RestaurantPaymentStatus.VOIDED && result.safStatus != SafStatusOption.VOIDED) {
        return existing
    }
    val now = System.currentTimeMillis()
    val subtotalCents = result.baseAmount?.toLong()
        ?: existing?.subtotalCents
        ?: result.amount?.toLong()
        ?: 0L
    val totalCents = result.resolvedTransactionAmount()?.toLong()
        ?: existing?.finalTotalCents
        ?: existing?.estimatedTotalCents
        ?: subtotalCents
    val referenceOrderId = result.referenceOrderId
        ?: existing?.referenceOrderId
        ?: result.transactionRequestId

    return RestaurantOrderRecord(
        referenceOrderId = referenceOrderId,
        transactionRequestId = result.transactionRequestId,
        tableName = existing?.tableName ?: "SAF transaction",
        diningMode = existing?.diningMode ?: DiningMode.TAKEOUT,
        lineSummary = existing?.lineSummary
            ?: "Synced from the SAF pending list",
        subtotalCents = subtotalCents,
        taxCents = existing?.taxCents ?: 0L,
        estimatedTotalCents = totalCents,
        saleMode = existing?.saleMode
            ?: if (result.offlineApproved) {
                RestaurantSaleMode.OFFLINE_ONLY
            } else {
                RestaurantSaleMode.AUTO
            },
        status = resolveRestaurantSafStatus(result.safStatus, result.transactionStatus),
        createdAt = existing?.createdAt ?: now,
        updatedAt = now,
        transactionId = result.transactionId ?: existing?.transactionId,
        resultCode = result.transactionResultCode ?: existing?.resultCode,
        resultMessage = result.transactionResultMsg
            ?: existing?.resultMessage,
        safStatus = result.safStatus,
        offlineApproved = result.offlineApproved,
        tipCents = result.tipAmount?.toLong() ?: existing?.tipCents,
        finalTotalCents = result.resolvedTransactionAmount()?.toLong()
            ?: existing?.finalTotalCents,
        relatedTransactions = existing?.relatedTransactions.orEmpty(),
        terminalSn = existing?.terminalSn,
    )
}


internal fun RestaurantPaymentStatus.keepsConfirmedSafResult(
    safStatus: SafStatusOption?,
    transactionStatus: String?,
): Boolean = this in setOf(
    RestaurantPaymentStatus.APPROVED, RestaurantPaymentStatus.DECLINED,
    RestaurantPaymentStatus.CANCELLED, RestaurantPaymentStatus.VOIDED,
) && safStatus == SafStatusOption.APPROVED && transactionStatus !in setOf("SUCCESS", "FAILED", "S", "F")
