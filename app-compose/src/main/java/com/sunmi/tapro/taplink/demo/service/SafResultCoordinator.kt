package com.sunmi.tapro.taplink.demo.service

import android.util.Log
import com.sunmi.tapro.taplink.demo.model.resolveSafTransactionStatus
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
    UPLOADED,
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
        if (!started.compareAndSet(false, true)) return

        try {
            paymentService.registerSafResultListener(object : SafResultListener {
                override fun onUploaded(result: SafUploadSummary) {
                    handleResult(SafResultEventType.UPLOADED, result)
                }

                override fun onFinalResult(result: SafUploadSummary) {
                    handleResult(SafResultEventType.FINAL_RESULT, result)
                }
            })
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

    private fun handleResult(type: SafResultEventType, result: SafUploadSummary) {
        scope.launch {
            val transactionStatus = resolveSafTransactionStatus(
                offlineApproved = result.offlineApproved,
                safStatus = result.safStatus,
            )
            if (transactionStatus == null) {
                Log.w(
                    TAG,
                    "Ignoring SAF result without a supported status: " +
                        "requestId=${result.transactionRequestId}, status=${result.safStatus}"
                )
                return@launch
            }

            val updated = transactionRepository.updateTransactionWithAmounts(
                transactionRequestId = result.transactionRequestId,
                status = transactionStatus,
                transactionId = result.transactionId,
                authCode = result.authCode,
                errorCode = result.transactionResultCode,
                errorMessage = result.transactionResultMsg,
                orderAmount = result.baseAmount ?: result.amount,
                totalAmount = result.totalAmount?.takeIf { it.signum() > 0 },
                tipAmount = result.tipAmount,
                batchNo = result.batchNo,
                offlineApproved = result.offlineApproved,
                safStatus = result.safStatus,
                safDetail = result.statusDescription,
            )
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
