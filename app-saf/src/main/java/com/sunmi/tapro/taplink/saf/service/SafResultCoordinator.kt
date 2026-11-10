package com.sunmi.tapro.taplink.saf.service

import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.SafFeatureSession
import com.sunmi.tapro.taplink.demo.service.SafResultEvent
import com.sunmi.tapro.taplink.demo.service.SafResultEventType
import com.sunmi.tapro.taplink.demo.service.SafResultListener
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.saf.repository.RestaurantOrderRepository
import com.sunmi.tapro.taplink.saf.repository.TransactionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SafResultCoordinator(
    private val paymentService: PaymentService,
    private val transactionRepository: TransactionRepository,
    private val restaurantOrderRepository: RestaurantOrderRepository,
) {
    val feature by lazy { SafFeatureSession(paymentService, listener) }
    private val _latestEvent = MutableStateFlow<SafResultEvent?>(null)
    val latestEvent: StateFlow<SafResultEvent?> = _latestEvent.asStateFlow()

    fun close() {
        feature.stop()
    }

    private val listener = object : SafResultListener {
        override fun onFinalResult(result: SafUploadSummary) {
            apply(SafResultEventType.FINAL_RESULT, result)
        }
    }

    private fun apply(type: SafResultEventType, result: SafUploadSummary) {
        transactionRepository.upsertPendingTransaction(result)
        restaurantOrderRepository.applySafResult(result)
        _latestEvent.value = SafResultEvent(type, result)
        TLog.Log(
            TAG,
            "SAF result received: type=$type, requestId=${result.transactionRequestId}, " +
                "transactionStatus=${result.transactionStatus}, safStatus=${result.safStatus}",
        )
    }

    private companion object {
        const val TAG = "SafResultCoordinator"
    }
}
