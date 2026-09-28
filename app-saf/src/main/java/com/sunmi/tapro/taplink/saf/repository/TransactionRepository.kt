package com.sunmi.tapro.taplink.saf.repository

import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.saf.model.TransactionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap

/**
 * Minimal in-memory transaction store for the standalone SAF demo.
 *
 * The full demo persists a rich transaction list; the SAF demo only needs to keep the
 * last known status per request ID so SAF result callbacks have somewhere to land. This
 * keeps app-saf self-contained and free of the main demo's persistence stack.
 */
class TransactionRepository private constructor() {

    data class SafRecord(
        val transactionRequestId: String,
        val status: TransactionStatus,
        val transactionId: String? = null,
        val safStatus: SafStatusOption? = null,
        val totalAmount: BigDecimal? = null,
    )

    private val records = ConcurrentHashMap<String, SafRecord>()
    private val _safTransactions = MutableStateFlow<Map<String, SafUploadSummary>>(emptyMap())
    val safTransactions: StateFlow<Map<String, SafUploadSummary>> =
        _safTransactions.asStateFlow()

    fun cachePendingTransactions(items: List<SafUploadSummary>) {
        _safTransactions.update { current ->
            current + items.associateBy(SafUploadSummary::transactionRequestId)
        }
    }

    fun upsertPendingTransaction(item: SafUploadSummary) {
        _safTransactions.update { it + (item.transactionRequestId to item) }
    }

    fun removePendingTransaction(transactionRequestId: String) {
        _safTransactions.update { it - transactionRequestId }
    }

    fun getSafTransaction(transactionRequestId: String): SafUploadSummary? =
        _safTransactions.value[transactionRequestId]

    @Suppress("LongParameterList")
    fun updateTransactionWithAmounts(
        transactionRequestId: String,
        status: TransactionStatus,
        transactionId: String? = null,
        authCode: String? = null,
        errorCode: String? = null,
        errorMessage: String? = null,
        orderAmount: BigDecimal? = null,
        totalAmount: BigDecimal? = null,
        tipAmount: BigDecimal? = null,
        batchNo: Int? = null,
        offlineApproved: Boolean? = null,
        safStatus: SafStatusOption? = null,
        safDetail: String? = null,
    ) {
        records[transactionRequestId] = SafRecord(
            transactionRequestId = transactionRequestId,
            status = status,
            transactionId = transactionId,
            safStatus = safStatus,
            totalAmount = totalAmount,
        )
        TLog.Log(
            TAG,
            "SAF record updated: id=$transactionRequestId, status=$status, safStatus=$safStatus"
        )
    }

    fun get(transactionRequestId: String): SafRecord? = records[transactionRequestId]

    companion object {
        private const val TAG = "SafTxnRepository"

        @Volatile
        private var instance: TransactionRepository? = null

        fun getInstance(): TransactionRepository =
            instance ?: synchronized(this) {
                instance ?: TransactionRepository().also { instance = it }
            }
    }
}
