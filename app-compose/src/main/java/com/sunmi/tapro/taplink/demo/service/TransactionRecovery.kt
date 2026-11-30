package com.sunmi.tapro.taplink.demo.service

import android.util.Log
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.resolveSafTransactionStatus
import com.sunmi.tapro.taplink.demo.repository.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Confirms the real outcome of a transaction whose request was sent but whose response was lost
 * (response timeout, connection lost, Tapro crashed). It queries the original request ID a few
 * times and writes the result to the repository, so the user never has to query by hand.
 * It lives at app level, so it keeps running after the progress screen is closed.
 */
object TransactionRecovery {
    private const val TAG = "TransactionRecovery"

    /** 306 response timeout, 213 connection disconnected, C36 Tapro crashed. */
    val UNKNOWN_OUTCOME_CODES = setOf("306", "213", "C36")

    private val retryDelaysMs = listOf(3_000L, 10_000L, 30_000L)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val running = ConcurrentHashMap.newKeySet<String>()

    fun start(repository: TransactionRepository, transactionRequestId: String) {
        if (!running.add(transactionRequestId)) return
        scope.launch {
            try {
                recover(repository, transactionRequestId)
            } finally {
                running.remove(transactionRequestId)
            }
        }
    }

    private suspend fun recover(repository: TransactionRepository, requestId: String) {
        for (wait in retryDelaysMs) {
            delay(wait)
            val txn = repository.getTransactionByRequestId(requestId) ?: return
            if (txn.status != TransactionStatus.PROCESSING) return
            val result = query(txn.terminalSn, requestId)
            val status = result?.let(::resolveStatus)
            if (result != null && status != null && status != TransactionStatus.PROCESSING) {
                Log.d(TAG, "Outcome confirmed: $requestId -> $status")
                apply(repository, requestId, status, result)
                return
            }
        }
        // Still unknown: leave a clear, retryable failure rather than a record stuck in PROCESSING.
        repository.updateTransaction(requestId) {
            if (it.status != TransactionStatus.PROCESSING) it else it.copy(
                status = TransactionStatus.FAILED,
                errorMessage = "Outcome unconfirmed. Query the transaction once the terminal is reachable."
            )
        }
    }

    private suspend fun query(terminalSn: String?, requestId: String): PaymentResult? =
        suspendCancellableCoroutine { cont ->
            val done = java.util.concurrent.atomic.AtomicBoolean(false)
            fun finish(value: PaymentResult?) { if (done.compareAndSet(false, true)) cont.resume(value) }
            try {
                DependencyProvider.serviceForTransaction(terminalSn).executeQuery(
                    requestId,
                    object : PaymentCallback {
                        override fun onSuccess(result: PaymentResult) = finish(result)
                        override fun onFailure(code: String, message: String) = finish(null)
                        override fun onProgress(status: String, message: String) = Unit
                    }
                )
            } catch (e: Exception) {
                finish(null)
            }
        }

    private fun resolveStatus(result: PaymentResult): TransactionStatus? =
        resolveSafTransactionStatus(result.offlineApproved, result.safStatus, result.transactionStatus)
            ?: when (result.transactionStatus) {
                "S", "SUCCESS" -> TransactionStatus.SUCCESS
                "F", "FAILED", "C", "CANCELLED", "CANCELED" -> TransactionStatus.FAILED
                "P", "I", "PROCESSING" -> TransactionStatus.PROCESSING
                else -> null
            }

    private fun apply(
        repository: TransactionRepository,
        requestId: String,
        status: TransactionStatus,
        result: PaymentResult,
    ) {
        repository.updateTransactionWithAmounts(
            transactionRequestId = requestId,
            status = status,
            transactionId = result.transactionId ?: result.originalTransactionId,
            authCode = result.authCode,
            errorCode = result.transactionResultCode,
            errorMessage = result.transactionResultMsg,
            orderAmount = result.amount?.orderAmount,
            totalAmount = result.amount?.transAmount?.takeIf { it.signum() > 0 },
            tipAmount = result.amount?.tipAmount ?: result.tipAmount,
            taxAmount = result.amount?.taxAmount,
            cashbackAmount = result.amount?.cashbackAmount,
            serviceFee = result.amount?.serviceFee,
            completeTime = result.completeTime,
            batchNo = result.batchNo,
            offlineApproved = result.offlineApproved,
            safStatus = result.safStatus,
            safDetail = result.safDetail,
        )
        if (status == TransactionStatus.SUCCESS) {
            // Drop the timeout error left by the lost response.
            repository.updateTransaction(requestId) { it.copy(errorCode = null, errorMessage = null) }
        }
    }
}
