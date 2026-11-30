package com.sunmi.tapro.taplink.saf.repository

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.saf.model.TransactionStatus
import com.sunmi.tapro.taplink.saf.model.resolveSafResultStatus
import com.sunmi.tapro.taplink.saf.model.resolveSafTransactionStatus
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
class TransactionRepository private constructor(context: Context) {

    data class SafRecord(
        val transactionRequestId: String,
        val status: TransactionStatus,
        val transactionId: String? = null,
        val safStatus: SafStatusOption? = null,
        val totalAmount: BigDecimal? = null,
    )

    private val records = ConcurrentHashMap<String, SafRecord>()
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val summaryListType = object : TypeToken<List<SafUploadSummary>>() {}.type
    private val _safTransactions = MutableStateFlow(loadTransactions())
    val safTransactions: StateFlow<Map<String, SafUploadSummary>> =
        _safTransactions.asStateFlow()

    fun cachePendingTransactions(items: List<SafUploadSummary>) {
        updateTransactions { current ->
            current + items.associate { item ->
                item.transactionRequestId to mergeSafSummary(
                    current[item.transactionRequestId],
                    item,
                )
            }
        }
        items.forEach { item ->
            getSafTransaction(item.transactionRequestId)?.let(::updateLocalTransactionStatus)
        }
    }

    fun upsertPendingTransaction(item: SafUploadSummary) {
        updateTransactions { current ->
            current + (
                item.transactionRequestId to mergeSafSummary(
                    current[item.transactionRequestId],
                    item,
                )
            )
        }
        getSafTransaction(item.transactionRequestId)?.let(::updateLocalTransactionStatus)
    }

    fun removePendingTransaction(transactionRequestId: String) {
        updateTransactions { it - transactionRequestId }
    }

    /**
     * Keep a confirmed local void as a VOIDED entry instead of deleting it, so a later
     * pending-list refresh that still reports the record cannot revive it.
     */
    fun markVoided(transactionRequestId: String) {
        val existing = getSafTransaction(transactionRequestId)
        upsertPendingTransaction(
            (existing ?: SafUploadSummary(transactionRequestId = transactionRequestId, safStatus = SafStatusOption.VOIDED))
                .copy(safStatus = SafStatusOption.VOIDED, transactionStatus = null)
        )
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
        val previous = records[transactionRequestId]
        records[transactionRequestId] = SafRecord(
            transactionRequestId = transactionRequestId,
            status = status,
            transactionId = transactionId ?: previous?.transactionId,
            safStatus = safStatus ?: previous?.safStatus,
            totalAmount = totalAmount ?: previous?.totalAmount,
        )
        TLog.Log(
            TAG,
            "SAF record updated: id=$transactionRequestId, status=$status, safStatus=$safStatus"
        )
    }

    fun get(transactionRequestId: String): SafRecord? = records[transactionRequestId]

    fun clearAllTransactions() {
        records.clear()
        updateTransactions { emptyMap() }
    }

    private fun updateLocalTransactionStatus(item: SafUploadSummary) {
        val status = resolveSafResultStatus(item) ?: return
        updateTransactionWithAmounts(
            transactionRequestId = item.transactionRequestId,
            status = status,
            transactionId = item.transactionId,
            authCode = item.authCode,
            errorCode = item.transactionResultCode,
            errorMessage = item.transactionResultMsg,
            orderAmount = item.baseAmount,
            totalAmount = item.totalAmount ?: item.amount,
            tipAmount = item.tipAmount,
            batchNo = item.batchNo,
            offlineApproved = item.offlineApproved,
            safStatus = item.safStatus,
            safDetail = item.transactionResultMsg,
        )
    }

    private fun mergeSafSummary(
        existing: SafUploadSummary?,
        incoming: SafUploadSummary,
    ): SafUploadSummary = if ((existing?.isFinal == true && !incoming.isFinal && incoming.safStatus != SafStatusOption.VOIDED) ||
        (existing?.safStatus == SafStatusOption.VOIDED && incoming.isPending)
    ) existing else incoming.copy(
        referenceOrderId = incoming.referenceOrderId ?: existing?.referenceOrderId,
        transactionId = incoming.transactionId ?: existing?.transactionId,
        baseAmount = incoming.baseAmount ?: existing?.baseAmount,
        amount = incoming.amount ?: existing?.amount,
        tipAmount = incoming.tipAmount ?: existing?.tipAmount,
        totalAmount = incoming.totalAmount ?: existing?.totalAmount,
        createTime = incoming.createTime ?: existing?.createTime,
        completeTime = incoming.completeTime ?: existing?.completeTime,

        transactionResultCode = incoming.transactionResultCode ?: existing?.transactionResultCode,
        transactionResultMsg = incoming.transactionResultMsg ?: existing?.transactionResultMsg,
        maskedPan = incoming.maskedPan ?: existing?.maskedPan,
        rrn = incoming.rrn ?: existing?.rrn,
        authCode = incoming.authCode ?: existing?.authCode,
        batchNo = incoming.batchNo ?: existing?.batchNo,
    )

    private fun updateTransactions(
        transform: (Map<String, SafUploadSummary>) -> Map<String, SafUploadSummary>,
    ) {
        _safTransactions.update(transform)
        preferences.edit {
            putString(
                KEY_TRANSACTIONS,
                gson.toJson(_safTransactions.value.values.toList()),
            )
        }
    }

    private fun loadTransactions(): Map<String, SafUploadSummary> {
        val json = preferences.getString(KEY_TRANSACTIONS, null) ?: return emptyMap()
        return runCatching {
            gson.fromJson<List<SafUploadSummary>>(json, summaryListType)
                .orEmpty()
                .associateBy(SafUploadSummary::transactionRequestId)
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val TAG = "SafTxnRepository"
        private const val PREFERENCES_NAME = "taplink_saf_transactions"
        private const val KEY_TRANSACTIONS = "transactions"

        @Volatile
        private var instance: TransactionRepository? = null

        fun getInstance(context: Context): TransactionRepository =
            instance ?: synchronized(this) {
                instance ?: TransactionRepository(context.applicationContext)
                    .also { instance = it }
            }
    }
}
