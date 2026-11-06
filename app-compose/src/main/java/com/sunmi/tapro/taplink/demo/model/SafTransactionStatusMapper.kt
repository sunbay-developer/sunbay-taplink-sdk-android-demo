package com.sunmi.tapro.taplink.demo.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption

/** Local presentation state; transactionStatus itself is preserved from the interface. */
fun resolveSafTransactionStatus(
    offlineApproved: Boolean,
    safStatus: SafStatusOption?,
    transactionStatus: String? = null,
): TransactionStatus? {
    if (!offlineApproved && safStatus == null) return null
    if (safStatus == SafStatusOption.VOIDED) return TransactionStatus.FAILED
    return when (transactionStatus) {
        "SUCCESS", "S" -> TransactionStatus.SUCCESS
        "FAILED", "F" -> TransactionStatus.FAILED
        "PROCESSING", "P" -> TransactionStatus.PROCESSING
        null -> if (safStatus == SafStatusOption.APPROVED) TransactionStatus.LOCALLY_ACCEPTED else null
        else -> null
    }
}

fun isSafOfflineAcceptanceComplete(
    offlineApproved: Boolean,
    safStatus: SafStatusOption?,
    transactionStatus: String? = null,
): Boolean = offlineApproved && safStatus == SafStatusOption.APPROVED &&
    transactionStatus in setOf(null, "LOCALLY_ACCEPTED")

/** Upload, task and history results already belong to SAF, even without a provenance marker. */
fun resolveSafResultStatus(result: com.sunmi.tapro.taplink.demo.service.SafUploadSummary): TransactionStatus? =
    resolveSafTransactionStatus(true, result.safStatus, result.transactionStatus)

/** A query may return a final gateway outcome without SAF provenance or a transaction ID. */
fun resolveQueryTransactionStatus(
    safStatus: SafStatusOption?,
    transactionStatus: String?,
): TransactionStatus? = resolveSafTransactionStatus(true, safStatus, transactionStatus)
    ?: when (transactionStatus) {
        "C", "CANCELLED", "CANCELED" -> TransactionStatus.FAILED
        "I" -> TransactionStatus.PENDING
        else -> null
    }
