package com.sunmi.tapro.taplink.saf.repository

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.mergeRestaurantSafResult
import com.sunmi.tapro.taplink.saf.model.keepsConfirmedSafResult
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.RestaurantRelatedTransaction
import com.sunmi.tapro.taplink.saf.model.dollarsToCentsExactOrNull
import com.sunmi.tapro.taplink.saf.model.resolveRestaurantPaymentStatus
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
            if (it.status.keepsConfirmedSafResult(result.safStatus, result.transactionStatus)) return@updateRecord it
            if (it.status == RestaurantPaymentStatus.VOIDED && result.safStatus != com.sunmi.tapro.taplink.demo.service.SafStatusOption.VOIDED) return@updateRecord it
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
                mergeRestaurantSafResult(existingByRequestId[result.transactionRequestId], result)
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
        preferences.edit {
            remove(KEY_ORDERS)
            remove(KEY_BATCH_CLOSE_TIMESTAMPS)
        }
        _orders.update { emptyList() }
    }

    fun recordBatchClose(timestamp: Long = System.currentTimeMillis()) {
        val current = getBatchCloseTimestamps()
        val updated = (current + timestamp).sorted()
        preferences.edit {
            putString(KEY_BATCH_CLOSE_TIMESTAMPS, gson.toJson(updated))
        }
        _orders.update { it.toList() }
    }

    fun getBatchCloseTimestamps(): List<Long> {
        val json = preferences.getString(KEY_BATCH_CLOSE_TIMESTAMPS, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<Long>>(json, object : TypeToken<List<Long>>() {}.type).orEmpty()
        }.getOrDefault(emptyList())
    }

    fun getOrderNumbersMap(ordersList: List<RestaurantOrderRecord>): Map<String, Int> {
        val batchCloseTimes = getBatchCloseTimestamps()
        val byBatch = ordersList.groupBy { order ->
            batchCloseTimes.count { order.createdAt > it }
        }
        val result = mutableMapOf<String, Int>()
        byBatch.values.forEach { batchOrders ->
            val sorted = batchOrders.sortedBy { it.createdAt }
            sorted.forEachIndexed { index, order ->
                result[order.transactionRequestId] = index + 1
            }
        }
        return result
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
        private const val KEY_BATCH_CLOSE_TIMESTAMPS = "batch_close_timestamps"

        @Volatile
        private var instance: RestaurantOrderRepository? = null

        fun getInstance(context: Context): RestaurantOrderRepository =
            instance ?: synchronized(this) {
                instance ?: RestaurantOrderRepository(context.applicationContext)
                    .also { instance = it }
            }
    }
}
