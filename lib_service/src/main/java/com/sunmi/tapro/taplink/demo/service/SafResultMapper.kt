package com.sunmi.tapro.taplink.demo.service

import com.sunmi.tapro.taplink.sdk.enums.SafUploadTaskStatus
import com.sunmi.tapro.taplink.sdk.error.PaymentError as SdkPaymentError
import com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadTaskResult as SdkSafUploadTaskResult
import com.sunmi.tapro.taplink.sdk.model.response.PaymentResult as SdkPaymentResult
import com.sunmi.tapro.taplink.sdk.model.response.saf.SafPendingItem

internal fun toSafSummary(item: SdkPaymentResult) = SafUploadSummary(
    transactionRequestId = requireNotNull(item.transactionRequestId),
    safStatus = item.safStatus?.let { SafStatusOption.valueOf(it.name) },
    transactionStatus = item.transactionStatus,
    referenceOrderId = item.referenceOrderId,
    transactionId = item.transactionId,
    baseAmount = item.amount?.orderAmount,
    amount = item.amount?.transAmount,
    tipAmount = item.amount?.tipAmount ?: item.tipAmount,
    totalAmount = item.amount?.transAmount,
    createTime = item.createTime,
    completeTime = item.completeTime,
    transactionResultCode = item.transactionResultCode,
    transactionResultMsg = item.transactionResultMsg,
    maskedPan = item.cardInfo?.maskedPan,
    rrn = item.rrn,
    authCode = item.authCode,
    batchNo = item.batchNo,
)

internal fun toSafSummary(item: SafPendingItem) = SafUploadSummary(
    transactionRequestId = item.transactionRequestId,
    safStatus = SafStatusOption.valueOf(item.safStatus.name),
    referenceOrderId = item.referenceOrderId,
    baseAmount = item.amount?.orderAmount,
    amount = item.amount?.transAmount,
    tipAmount = item.amount?.tipAmount,
    totalAmount = item.amount?.transAmount,
    createTime = item.createTime,
    maskedPan = item.cardInfo?.maskedPan,
)

private fun mapSafTaskStatus(status: SafUploadTaskStatus): SafUploadTaskStatusOption =
    when (status) {
        SafUploadTaskStatus.RUNNING -> SafUploadTaskStatusOption.RUNNING
        SafUploadTaskStatus.COMPLETED -> SafUploadTaskStatusOption.COMPLETED
        SafUploadTaskStatus.COMPLETED_WITH_PENDING -> SafUploadTaskStatusOption.COMPLETED_WITH_PENDING
    }

internal fun mapSafError(error: SdkPaymentError): SafOperationError {
    SafUploadTaskHistory.record(error.uploadTaskId)
    return SafOperationError(
        code = error.code,
        message = error.message,
        suggestion = error.suggestion.takeIf(String::isNotBlank),
        canRetryWithSameId = error.canRetryWithSameId,
        safPendingBlocked = error.safPendingBlocked,
        safPendingSummary = error.safPendingSummary?.let {
            SafPendingSummary(
                pendingCount = it.pendingCount,
                totalAmount = it.totalAmount,
                receiveUnknownCount = it.receiveUnknownCount
            )
        },
        operationId = error.operationId,
        uploadTaskId = error.uploadTaskId,
        traceId = error.traceId,
        referenceOrderId = error.referenceOrderId,
        transactionId = error.transactionId,
        transactionRequestId = error.transactionRequestId,
        terminalSn = error.terminalSn
    )
}

internal fun mapSafTask(result: SdkSafUploadTaskResult): SafUploadTask {
    SafUploadTaskHistory.record(result.uploadTaskId)
    return SafUploadTask(
        uploadTaskId = result.uploadTaskId,
        status = mapSafTaskStatus(result.status),
        operationId = result.operationId,
        totalCount = result.totalCount,
        finalCount = result.finalCount,
        pendingCount = result.pendingCount,
        items = result.items.map(::toSafSummary),
        errors = result.errors.map { SafUploadError(it.transactionRequestId, it.errorCode, it.errorMessage) }
    )
}

