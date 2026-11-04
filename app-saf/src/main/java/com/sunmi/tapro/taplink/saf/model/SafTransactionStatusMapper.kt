package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption

/** Minimal transaction status used by the SAF demo for local bookkeeping. */
enum class TransactionStatus { PENDING, PROCESSING, SUCCESS, FAILED }

/**
 * Maps an offline (SAF) result to a local [TransactionStatus].
 *
 * Mirrors the contract: PENDING/PROCESSING -> PROCESSING, APPROVED -> SUCCESS,
 * DECLINED/VOIDED -> FAILED. Returns null for non-SAF results.
 */
fun resolveSafTransactionStatus(
    offlineApproved: Boolean,
    safStatus: SafStatusOption?,
): TransactionStatus? {
    if (!offlineApproved || safStatus == null) return null
    return when (safStatus) {
        SafStatusOption.PENDING,
        SafStatusOption.PROCESSING -> TransactionStatus.PROCESSING
        SafStatusOption.APPROVED -> TransactionStatus.SUCCESS
        SafStatusOption.DECLINED,
        SafStatusOption.VOIDED -> TransactionStatus.FAILED
    }
}
