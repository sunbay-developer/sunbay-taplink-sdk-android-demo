package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_CAPTURE
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_INCREMENTAL
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_PART_REFUNDED
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_REFUNDED
import com.sunmi.tapro.taplink.demo.model.RELATED_STATUS_VOIDED
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import java.math.BigDecimal

/**
 * Writes the confirmed outcome of a follow-up record (VOID, REFUND, TIP_ADJUST, POST_AUTH,
 * INCREMENT_AUTH) back to the original record, so lists and details update from SDK callbacks
 * without a manual query. Amount changes apply once, on the first transition to SUCCESS.
 *
 * Pure list logic with no Android dependency, so it is unit-testable.
 */
internal object FollowUpPropagation {

    fun apply(transactions: MutableList<Transaction>, old: Transaction, followUp: Transaction) {
        val firstSuccess = old.status != TransactionStatus.SUCCESS &&
            followUp.status == TransactionStatus.SUCCESS
        when (followUp.type) {
            TransactionType.VOID -> void(transactions, followUp)
            TransactionType.REFUND ->
                if (followUp.status == TransactionStatus.SUCCESS) refund(transactions, followUp)
            TransactionType.TIP_ADJUST -> if (firstSuccess) tipAdjust(transactions, followUp)
            TransactionType.POST_AUTH -> if (firstSuccess) {
                update(transactions, followUp) { it.copy(relatedTransactionStatus = RELATED_STATUS_CAPTURE) }
            }
            TransactionType.INCREMENT_AUTH -> if (firstSuccess) {
                update(transactions, followUp) {
                    it.copy(
                        relatedTransactionStatus = RELATED_STATUS_INCREMENTAL,
                        totalAmount = (it.totalAmount ?: it.amount).add(followUp.amount),
                    )
                }
            }
            else -> Unit
        }
    }

    private fun findOriginalIndex(transactions: List<Transaction>, followUp: Transaction): Int {
        val byRequestId = followUp.originalTransactionRequestId?.takeIf { it.isNotBlank() }
        val byTransactionId = followUp.originalTransactionId?.takeIf { it.isNotBlank() }
        return transactions.indexOfFirst {
            it.transactionRequestId != followUp.transactionRequestId &&
                it.transactionRequestId == byRequestId
        }.takeIf { it >= 0 } ?: transactions.indexOfFirst {
            it.type != followUp.type &&
                byTransactionId != null && it.transactionId == byTransactionId
        }
    }

    private fun update(
        transactions: MutableList<Transaction>,
        followUp: Transaction,
        change: (Transaction) -> Transaction,
    ) {
        val index = findOriginalIndex(transactions, followUp)
        if (index < 0) return
        transactions[index] = change(transactions[index])
    }

    private fun void(transactions: MutableList<Transaction>, voidTxn: Transaction) {
        if (voidTxn.status != TransactionStatus.SUCCESS && voidTxn.safStatus != SafStatusOption.VOIDED) return
        update(transactions, voidTxn) { original ->
            val isSaf = original.offlineApproved || original.safStatus != null
            original.copy(
                relatedTransactionStatus = RELATED_STATUS_VOIDED,
                safStatus = if (isSaf) SafStatusOption.VOIDED else original.safStatus,
            )
        }
    }

    private fun refund(transactions: MutableList<Transaction>, refund: Transaction) {
        val index = findOriginalIndex(transactions, refund)
        if (index < 0) return
        val original = transactions[index]
        val refunded = transactions
            .filter {
                it.type == TransactionType.REFUND && it.status == TransactionStatus.SUCCESS &&
                    ((it.originalTransactionRequestId?.isNotBlank() == true &&
                        it.originalTransactionRequestId == original.transactionRequestId) ||
                        (it.originalTransactionId?.isNotBlank() == true &&
                            it.originalTransactionId == original.transactionId))
            }
            .fold(BigDecimal.ZERO) { sum, it -> sum.add(it.amount) }
        val total = original.totalAmount ?: original.amount
        transactions[index] = original.copy(
            relatedTransactionStatus =
                if (refunded >= total) RELATED_STATUS_REFUNDED else RELATED_STATUS_PART_REFUNDED
        )
    }

    private fun tipAdjust(transactions: MutableList<Transaction>, tipTxn: Transaction) {
        val newTip = tipTxn.tipAmount ?: return
        update(transactions, tipTxn) { original ->
            val oldTip = original.tipAmount ?: BigDecimal.ZERO
            original.copy(
                tipAmount = newTip,
                totalAmount = tipTxn.totalAmount?.takeIf { it.signum() > 0 }
                    ?: ((original.totalAmount ?: original.amount) - oldTip + newTip),
            )
        }
    }
}
