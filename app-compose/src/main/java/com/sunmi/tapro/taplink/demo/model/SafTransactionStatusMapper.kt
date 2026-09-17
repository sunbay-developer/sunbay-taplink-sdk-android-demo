package com.sunmi.tapro.taplink.demo.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption

fun resolveSafTransactionStatus(
    offlineApproved: Boolean,
    safStatus: SafStatusOption?,
): TransactionStatus? {
    if (!offlineApproved || safStatus == null) {
        return null
    }
    return when (safStatus) {
        SafStatusOption.PENDING,
        SafStatusOption.PROCESSING -> TransactionStatus.PROCESSING
        SafStatusOption.APPROVED -> TransactionStatus.SUCCESS
        SafStatusOption.DECLINED,
        SafStatusOption.VOIDED -> TransactionStatus.FAILED
    }
}

fun isSafOfflineAcceptanceComplete(
    offlineApproved: Boolean,
    safStatus: SafStatusOption?,
): Boolean =
    offlineApproved &&
        (safStatus == SafStatusOption.PENDING || safStatus == SafStatusOption.PROCESSING)
