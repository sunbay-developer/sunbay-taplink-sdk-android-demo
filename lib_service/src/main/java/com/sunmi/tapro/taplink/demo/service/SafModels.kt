package com.sunmi.tapro.taplink.demo.service

import java.math.BigDecimal

enum class SafModeOption {
    DEFAULT,
    ONLINE_ONLY,
    OFFLINE_ONLY
}

enum class SafStatusOption {
    PENDING,
    PROCESSING,
    APPROVED,
    DECLINED,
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

data class SafUploadSummary(
    val transactionRequestId: String,
    val safStatus: SafStatusOption,
    val offlineApproved: Boolean,
    val referenceOrderId: String?,
    val transactionId: String?,
    val baseAmount: BigDecimal?,
    val amount: BigDecimal?,
    val tipAmount: BigDecimal?,
    val totalAmount: BigDecimal?,
    val createTime: Long?,
    val receivedAt: Long?,
    val finalResultAt: Long?,
    val transactionResultCode: String?,
    val transactionResultMsg: String?,
    val maskedPan: String?,
    val rrn: String?,
    val authCode: String?,
    val batchNo: Int?,
    val statusDescription: String?,
    val receptionUnknown: Boolean,
    val lastError: String?
)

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
    val operationId: String?,
    val totalCount: Int,
    val processedCount: Int,
    val receivedCount: Int,
    val finalCount: Int,
    val pendingCount: Int,
    val failedCount: Int,
    val items: List<SafUploadSummary>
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
    val transactionRequestId: String? = null
)

interface SafResultListener {
    fun onUploaded(result: SafUploadSummary)
    fun onFinalResult(result: SafUploadSummary)
}

interface SafCallback<T> {
    fun onSuccess(result: T)
    fun onFailure(error: SafOperationError)
}
