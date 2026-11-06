package com.sunmi.tapro.taplink.demo.service

import android.util.Log
import com.sunmi.tapro.taplink.demo.model.resolveSafResultStatus
import com.sunmi.tapro.taplink.demo.repository.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class SafResultEventType {
    FINAL_RESULT,
}

data class SafResultEvent(
    val type: SafResultEventType,
    val result: SafUploadSummary,
)

class SafResultCoordinator(
    private val paymentService: PaymentService,
    private val transactionRepository: TransactionRepository,
) {
    companion object {
        private const val TAG = "SafResultCoordinator"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val started = AtomicBoolean(false)
    private val _latestEvent = MutableStateFlow<SafResultEvent?>(null)
    val latestEvent: StateFlow<SafResultEvent?> = _latestEvent.asStateFlow()

    fun start() {
        started.compareAndSet(false, true)
        try {
            paymentService.registerSafResultListener(resultListener)
        } catch (error: Exception) {
            started.set(false)
            Log.e(TAG, "Failed to register SAF result callback", error)
            throw error
        }
    }

    fun close() {
        if (started.compareAndSet(true, false)) {
            paymentService.removeSafResultListener()
        }
        scope.cancel()
    }

    private val resultListener = object : SafResultListener {
        override fun onFinalResult(result: SafUploadSummary) {
            handleResult(SafResultEventType.FINAL_RESULT, result)
        }
    }

    private fun handleResult(type: SafResultEventType, result: SafUploadSummary) {
        scope.launch {
            val transactionStatus = resolveSafResultStatus(result)
            if (transactionStatus == null) {
                Log.w(
                    TAG,
                    "Ignoring SAF result without a supported status: " +
                        "requestId=${result.transactionRequestId}, status=${result.safStatus}"
                )
                return@launch
            }

            val updated = transactionRepository.applySafFinalResult(result)
            if (!updated) {
                Log.w(
                    TAG,
                    "No local transaction found for SAF result: " +
                        "requestId=${result.transactionRequestId}, status=${result.safStatus}"
                )
            }
            _latestEvent.value = SafResultEvent(type, result)
        }
    }
}
