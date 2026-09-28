package com.sunmi.tapro.taplink.saf.repository

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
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
        updateRecord(result.transactionRequestId) {
            it.copy(
                status = resolveRestaurantSafStatus(result.safStatus),
                updatedAt = result.finalResultAt ?: result.receivedAt
                    ?: System.currentTimeMillis(),
                transactionId = result.transactionId ?: it.transactionId,
                resultCode = result.transactionResultCode,
                resultMessage = result.transactionResultMsg
                    ?: result.statusDescription,
                safStatus = result.safStatus,
                offlineApproved = result.offlineApproved,
                tipCents = result.tipAmount?.toLong() ?: it.tipCents,
                finalTotalCents = result.resolvedTransactionAmount()?.toLong()
                    ?: it.finalTotalCents,
            )
        }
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
    ) {
        updateRecord(transactionRequestId) {
            it.copy(
                status = status,
                updatedAt = System.currentTimeMillis(),
                resultMessage = message ?: it.resultMessage,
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
