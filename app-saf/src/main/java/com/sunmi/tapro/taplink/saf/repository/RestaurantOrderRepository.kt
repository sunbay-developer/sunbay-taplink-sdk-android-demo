package com.sunmi.tapro.taplink.saf.repository

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.DiningMode
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.RestaurantRelatedTransaction
import com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode
import com.sunmi.tapro.taplink.saf.model.dollarsToCentsExactOrNull
import com.sunmi.tapro.taplink.saf.model.resolvedTransactionAmount
import com.sunmi.tapro.taplink.saf.model.resolveRestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.resolveRestaurantSafStatus
import com.sunmi.tapro.taplink.saf.model.toRestaurantPaymentAmounts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class RestaurantOrderRepository private constructor(context: Context) {

    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val recordListType = object : TypeToken<List<RestaurantOrderRecord>>() {}.type
    private val _orders = MutableStateFlow(load())
    val orders: StateFlow<List<RestaurantOrderRecord>> = _orders.asStateFlow()

    fun create(record: RestaurantOrderRecord) {
        update { current ->
            listOf(record) + current.filterNot {
                it.transactionRequestId == record.transactionRequestId
            }
        }
    }

    fun get(transactionRequestId: String): RestaurantOrderRecord? =
        _orders.value.firstOrNull { it.transactionRequestId == transactionRequestId }

    fun applyPaymentResult(transactionRequestId: String, result: PaymentResult) {
        val amounts = result.amount?.toRestaurantPaymentAmounts(result.tipAmount)
        updateRecord(transactionRequestId) {
            it.copy(
                status = resolveRestaurantPaymentStatus(result),
                updatedAt = System.currentTimeMillis(),
                transactionId = result.transactionId ?: result.originalTransactionId,
                resultCode = result.transactionResultCode ?: result.code,
                resultMessage = result.transactionResultMsg ?: result.message,
                safStatus = result.safStatus,
                offlineApproved = result.offlineApproved,
                subtotalCents = amounts?.orderAmountCents ?: it.subtotalCents,
                taxCents = amounts?.taxAmountCents ?: it.taxCents,
                tipCents = amounts?.tipAmountCents
                    ?: result.tipAmount?.dollarsToCentsExactOrNull()
                    ?: it.tipCents,
                finalTotalCents = amounts?.transactionAmountCents ?: it.finalTotalCents,
            )
        }
    }

    fun applySafResult(result: SafUploadSummary) {
        applySafResults(listOf(result))
    }

    fun applySafResults(results: List<SafUploadSummary>) {
        val uniqueResults = results.distinctBy(SafUploadSummary::transactionRequestId)
        if (uniqueResults.isEmpty()) return

        update { current ->
            val existingByRequestId = current.associateBy(RestaurantOrderRecord::transactionRequestId)
            val syncedOrders = uniqueResults.map { result ->
                mergeSafResult(existingByRequestId[result.transactionRequestId], result)
            }
            val syncedRequestIds = uniqueResults.mapTo(mutableSetOf()) {
                it.transactionRequestId
            }
            syncedOrders + current.filterNot {
                it.transactionRequestId in syncedRequestIds
            }
        }
    }

    fun clearAll() {
        update { emptyList() }
    }

    private fun mergeSafResult(
        existing: RestaurantOrderRecord?,
        result: SafUploadSummary,
    ): RestaurantOrderRecord {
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
        )
    }

    fun markCommunicationUnknown(
        transactionRequestId: String,
        code: String,
        message: String,
    ) {
        updateRecord(transactionRequestId) {
            it.copy(
                status = RestaurantPaymentStatus.NEEDS_REVIEW,
                updatedAt = System.currentTimeMillis(),
                resultCode = code,
                resultMessage = message,
            )
        }
    }

    fun markStatus(
        transactionRequestId: String,
        status: RestaurantPaymentStatus,
        message: String? = null,
        safStatus: com.sunmi.tapro.taplink.demo.service.SafStatusOption? = null,
    ) {
        updateRecord(transactionRequestId) {
            it.copy(
                status = status,
                safStatus = safStatus ?: it.safStatus,
                updatedAt = System.currentTimeMillis(),
                resultMessage = message ?: it.resultMessage,
            )
        }
    }

    fun upsertRelatedTransaction(
        originalTransactionRequestId: String,
        transaction: RestaurantRelatedTransaction,
        previousRequestId: String? = null,
    ) {
        updateRecord(originalTransactionRequestId) { order ->
            order.copy(
                updatedAt = maxOf(order.updatedAt, transaction.updatedAt),
                relatedTransactions = listOf(transaction) +
                    order.relatedTransactions.orEmpty().filterNot {
                        it.transactionRequestId == transaction.transactionRequestId ||
                            it.transactionRequestId == previousRequestId
                    },
            )
        }
    }

    private fun updateRecord(
        transactionRequestId: String,
        transform: (RestaurantOrderRecord) -> RestaurantOrderRecord,
    ) {
        update { current ->
            current.map {
                if (it.transactionRequestId == transactionRequestId) transform(it) else it
            }
        }
    }

    private fun update(transform: (List<RestaurantOrderRecord>) -> List<RestaurantOrderRecord>) {
        _orders.update(transform)
        preferences.edit {
            putString(KEY_ORDERS, gson.toJson(_orders.value))
        }
    }

    private fun load(): List<RestaurantOrderRecord> {
        val json = preferences.getString(KEY_ORDERS, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<RestaurantOrderRecord>>(json, recordListType).orEmpty()
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFERENCES_NAME = "taplink_saf_restaurant_orders"
        private const val KEY_ORDERS = "orders"

        @Volatile
        private var instance: RestaurantOrderRepository? = null

        fun getInstance(context: Context): RestaurantOrderRepository =
            instance ?: synchronized(this) {
                instance ?: RestaurantOrderRepository(context.applicationContext)
                    .also { instance = it }
            }
    }
}
