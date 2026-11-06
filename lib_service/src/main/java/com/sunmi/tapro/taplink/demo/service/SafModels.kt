package com.sunmi.tapro.taplink.demo.service

import java.math.BigDecimal

enum class SafModeOption {
    DEFAULT,
    ONLINE_ONLY,
    OFFLINE_ONLY
}

enum class SafStatusOption {
    APPROVED,
    VOIDED
}

enum class SafUploadModeOption {
    AUTO,
    MANUAL
}

enum class SafUploadTaskStatusOption {
    RUNNING,
    COMPLETED,
    COMPLETED_WITH_PENDING
}

data class OfflineAcceptanceInfo(
    val transactionRequestId: String,
    val referenceOrderId: String,
    val amount: BigDecimal,
    val timeoutSeconds: Int
)

interface OfflineAcceptanceDecision {
    fun accept()
    fun reject()
}

data class SafConfig(
    val singleTransactionLimit: BigDecimal?,
    val cumulativeAmountLimit: BigDecimal?,
    val cumulativeCountLimit: Int?
)

/** Demo snapshot of public SAF fields; monetary values remain in minor currency units. */
data class SafUploadSummary(
    val transactionRequestId: String,
    val safStatus: SafStatusOption?,
    val transactionStatus: String? = null,
    val referenceOrderId: String? = null,
    val transactionId: String? = null,
    val baseAmount: BigDecimal? = null,
    val amount: BigDecimal? = null,
    val tipAmount: BigDecimal? = null,
    val totalAmount: BigDecimal? = null,
    val createTime: String? = null,
    val completeTime: String? = null,
    val transactionResultCode: String? = null,
    val transactionResultMsg: String? = null,
    val maskedPan: String? = null,
    val rrn: String? = null,
    val authCode: String? = null,
    val batchNo: Int? = null,
) {
    val offlineApproved: Boolean get() = safStatus != null
    val isFinal: Boolean get() = transactionStatus in setOf("SUCCESS", "FAILED", "S", "F")
    val isPending: Boolean get() = safStatus == SafStatusOption.APPROVED && transactionStatus == null
}

data class SafPendingPage(
    val items: List<SafUploadSummary>,
    val totalCount: Int,
    val totalAmount: BigDecimal,
    val totalTip: BigDecimal?,
    val receiveUnknownCount: Int,
    val pageNo: Int,
    val pageSize: Int
)

data class SafTransactionsPage(
    val items: List<SafUploadSummary>,
    val totalCount: Int,
    val pageNo: Int,
    val pageSize: Int,
    val totalAmount: BigDecimal?
)

data class SafUploadTask(
    val uploadTaskId: String,
    val status: SafUploadTaskStatusOption,
    val operationId: String,
    val totalCount: Int,
    val finalCount: Int,
    val pendingCount: Int,
    val items: List<SafUploadSummary>,
    val errors: List<SafUploadError>
)

data class SafUploadError(
    val transactionRequestId: String,
    val errorCode: String,
    val errorMessage: String,
)

data class SafPendingSummary(
    val pendingCount: Int,
    val totalAmount: BigDecimal,
    val receiveUnknownCount: Int
)

data class SafOperationError(
    val code: String,
    val message: String,
    val suggestion: String? = null,
    val canRetryWithSameId: Boolean = false,
    val safPendingBlocked: Boolean = false,
    val safPendingSummary: SafPendingSummary? = null,
    val operationId: String? = null,
    val uploadTaskId: String? = null,
    val traceId: String? = null,
    val referenceOrderId: String? = null,
    val transactionId: String? = null,
    val transactionRequestId: String? = null,
    val terminalSn: String? = null
)

interface SafResultListener {
    fun onFinalResult(result: SafUploadSummary)
}

interface SafCallback<T> {
    fun onSuccess(result: T)
    fun onFailure(error: SafOperationError)
}
