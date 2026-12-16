package com.sunmi.tapro.taplink.demo.service

import android.content.Context
import android.util.Log
import com.sunmi.tapro.taplink.demo.model.CardInfo
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.repository.TransactionRepository
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Immutable UI model representing a transaction item in the top active-transactions bar.
 */
data class ActiveTransactionBannerItem(
    val transaction: Transaction,
    val isMinimizedDraft: Boolean = false
) {
    val transactionRequestId: String get() = transaction.transactionRequestId
    val terminalSn: String? get() = transaction.terminalSn
    val isInProgress: Boolean
        get() = transaction.status == TransactionStatus.PENDING ||
            transaction.status == TransactionStatus.PROCESSING
}

/**
 * Application-scoped coordinator for parallel and minimized transactions.
 *
 * Keeps background cloud polling alive across screen navigation and exposes
 * reactive state for the top active-transactions bar and terminal busy tracking.
 */
class ActiveTransactionCoordinator(
    private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val paymentServiceProvider: (String?) -> PaymentService
) {
    companion object {
        private const val TAG = "ActiveTxnCoordinator"
        private const val CLOUD_POLL_INTERVAL_MS = 3000L
        private const val CLOUD_POLL_MAX_ATTEMPTS = 60
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val pollingJobs = ConcurrentHashMap<String, Job>()

    private val minimizedIds = MutableStateFlow<Set<String>>(emptySet())
    private val trackedCompletionIds = MutableStateFlow<Set<String>>(emptySet())
    private val dismissedIds = MutableStateFlow<Set<String>>(emptySet())
    private val viewedTransactionId = MutableStateFlow<String?>(null)

    private val _bannerItems = MutableStateFlow<List<ActiveTransactionBannerItem>>(emptyList())
    val bannerItems: StateFlow<List<ActiveTransactionBannerItem>> = _bannerItems.asStateFlow()

    private val _busyTerminalSns = MutableStateFlow<Set<String>>(emptySet())
    val busyTerminalSns: StateFlow<Set<String>> = _busyTerminalSns.asStateFlow()

    init {
        observeTransactions()
    }

    private fun observeTransactions() {
        scope.launch {
            transactionRepository.transactionsFlow.collect { transactions ->
                recomputeState(transactions)
            }
        }
    }

    private fun recomputeState(transactions: List<Transaction>) {
        val currentViewedId = viewedTransactionId.value
        val dismissed = dismissedIds.value

        // If the user is currently viewing a transaction on TransactionProgressScreen and it reaches
        // a terminal state, clear its minimized/completion tracking so returning via Done won't keep it in the bar.
        if (currentViewedId != null) {
            val viewedTxn = transactions.firstOrNull { it.transactionRequestId == currentViewedId }
            val viewedIsTerminal = viewedTxn != null &&
                viewedTxn.status != TransactionStatus.PENDING &&
                viewedTxn.status != TransactionStatus.PROCESSING
            if (viewedIsTerminal) {
                trackedCompletionIds.update { it - currentViewedId }
                minimizedIds.update { it - currentViewedId }
            }
        }

        val minimized = minimizedIds.value

        val activeIds = transactions
            .filter { it.status == TransactionStatus.PENDING || it.status == TransactionStatus.PROCESSING }
            .map { it.transactionRequestId }
            .toSet()
        pollingJobs.keys.toList().forEach { id ->
            if (id !in activeIds) {
                pollingJobs.remove(id)?.cancel()
            }
        }

        val busySns = transactions
            .filter { isActiveNonDraft(it) }
            .mapNotNull { it.terminalSn?.takeIf { sn -> sn.isNotBlank() } }
            .toSet()
        _busyTerminalSns.value = busySns

        val tracked = trackedCompletionIds.value
        val items = transactions.mapNotNull { txn ->
            val id = txn.transactionRequestId
            if (id in dismissed) return@mapNotNull null

            val isDraft = txn.progressStatus.equals("READY_TO_PAY", ignoreCase = true)
            val isPendingOrProcessing = txn.status == TransactionStatus.PENDING ||
                txn.status == TransactionStatus.PROCESSING

            when {
                isPendingOrProcessing && !isDraft -> {
                    ActiveTransactionBannerItem(transaction = txn, isMinimizedDraft = false)
                }
                isPendingOrProcessing && isDraft && id in minimized -> {
                    ActiveTransactionBannerItem(transaction = txn, isMinimizedDraft = true)
                }
                !isPendingOrProcessing && id in tracked && id != currentViewedId -> {
                    ActiveTransactionBannerItem(transaction = txn, isMinimizedDraft = false)
                }
                else -> null
            }
        }

        _bannerItems.value = items
    }

    private fun isActiveNonDraft(txn: Transaction): Boolean {
        val isPendingOrProcessing = txn.status == TransactionStatus.PENDING ||
            txn.status == TransactionStatus.PROCESSING
        val isDraft = txn.progressStatus.equals("READY_TO_PAY", ignoreCase = true)
        return isPendingOrProcessing && !isDraft
    }

    fun minimizeTransaction(transactionRequestId: String) {
        dismissedIds.update { it - transactionRequestId }
        minimizedIds.update { it + transactionRequestId }
        trackedCompletionIds.update { it + transactionRequestId }
        if (viewedTransactionId.value == transactionRequestId) {
            viewedTransactionId.value = null
        }
        recomputeState(transactionRepository.getAllTransactions())
    }

    fun markViewed(transactionRequestId: String) {
        viewedTransactionId.value = transactionRequestId
        val txn = transactionRepository.getTransactionByRequestId(transactionRequestId)
        if (txn != null &&
            txn.status != TransactionStatus.PENDING &&
            txn.status != TransactionStatus.PROCESSING
        ) {
            trackedCompletionIds.update { it - transactionRequestId }
            minimizedIds.update { it - transactionRequestId }
        }
        recomputeState(transactionRepository.getAllTransactions())
    }

    fun clearViewed(transactionRequestId: String) {
        if (viewedTransactionId.value == transactionRequestId) {
            viewedTransactionId.value = null
            recomputeState(transactionRepository.getAllTransactions())
        }
    }

    fun dismissCompleted(transactionRequestId: String) {
        dismissedIds.update { it + transactionRequestId }
        trackedCompletionIds.update { it - transactionRequestId }
        minimizedIds.update { it - transactionRequestId }
        recomputeState(transactionRepository.getAllTransactions())
    }

    fun ensureCloudPolling(transactionRequestId: String) {
        val isCloudMode = try {
            ConnectionPreferences.getConnectionMode(context) == ConnectionPreferences.ConnectionMode.CLOUD
        } catch (_: Exception) {
            false
        }
        if (!isCloudMode) return

        val existing = pollingJobs[transactionRequestId]
        if (existing != null && existing.isActive) return

        val job = scope.launch {
            try {
                runCloudPolling(transactionRequestId)
            } finally {
                pollingJobs.remove(transactionRequestId)
            }
        }
        pollingJobs[transactionRequestId] = job
    }

    private suspend fun runCloudPolling(transactionRequestId: String) {
        var attempts = 0
        Log.d(TAG, "Cloud polling started for: $transactionRequestId")

        while (attempts < CLOUD_POLL_MAX_ATTEMPTS) {
            delay(CLOUD_POLL_INTERVAL_MS)
            attempts++

            val currentTxn = transactionRepository.getTransactionByRequestId(transactionRequestId)
            if (currentTxn == null ||
                currentTxn.status == TransactionStatus.SUCCESS ||
                currentTxn.status == TransactionStatus.FAILED
            ) {
                return
            }

            val service = paymentServiceProvider(currentTxn.terminalSn)
            val pollResult = try {
                suspendCancellableCoroutine<CloudPollResult> { continuation ->
                    val callback = object : PaymentCallback {
                        override fun onSuccess(result: PaymentResult) {
                            if (continuation.isActive) {
                                continuation.resume(CloudPollResult.Success(result))
                            }
                        }

                        override fun onFailure(code: String, message: String) {
                            if (continuation.isActive) {
                                continuation.resume(CloudPollResult.Failure(code, message))
                            }
                        }

                        override fun onProgress(status: String, message: String) = Unit
                    }
                    service.executeQuery(
                        transactionRequestId = transactionRequestId,
                        callback = callback
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Cloud polling error at attempt $attempts: ${e.message}")
                CloudPollResult.Error(e.message ?: "Unknown error")
            }

            when (pollResult) {
                is CloudPollResult.Success -> {
                    val result = pollResult.result
                    if (result.isTerminal()) {
                        val cardInfo = result.cardInfo?.let { sdkCard ->
                            CardInfo(
                                maskedPan = sdkCard.maskedPan,
                                cardNetworkType = sdkCard.cardNetworkType,
                                paymentMethodId = sdkCard.paymentMethodId,
                                subPaymentMethodId = sdkCard.subPaymentMethodId,
                                entryMode = sdkCard.entryMode,
                                authenticationMethod = sdkCard.authenticationMethod,
                                cardholderName = sdkCard.cardholderName,
                                expiryDate = sdkCard.expiryDate,
                                issuerBank = sdkCard.issuerBank,
                                cardBrand = sdkCard.cardBrand
                            )
                        }
                        transactionRepository.updateTransactionWithAmounts(
                            transactionRequestId = transactionRequestId,
                            status = mapCloudStatus(result.transactionStatus),
                            transactionId = result.transactionId,
                            authCode = result.authCode,
                            orderAmount = result.amount?.orderAmount,
                            totalAmount = result.amount?.transAmount,
                            tipAmount = result.amount?.tipAmount,
                            taxAmount = result.amount?.taxAmount,
                            cashbackAmount = result.amount?.cashbackAmount,
                            serviceFee = result.amount?.serviceFee,
                            completeTime = result.completeTime,
                            cardInfo = cardInfo
                        )
                        Log.d(TAG, "Cloud polling completed for $transactionRequestId: ${result.transactionStatus}")
                        return
                    }
                }
                is CloudPollResult.Failure -> {
                    Log.w(TAG, "Cloud polling query failed at attempt $attempts: ${pollResult.code} - ${pollResult.message}")
                }
                is CloudPollResult.Error -> {
                    Log.w(TAG, "Cloud polling error at attempt $attempts: ${pollResult.message}")
                }
            }
        }

        Log.w(TAG, "Cloud polling timed out after $CLOUD_POLL_MAX_ATTEMPTS attempts for: $transactionRequestId")
    }

    private fun mapCloudStatus(status: String?): TransactionStatus {
        return when (status) {
            "S", "SUCCESS" -> TransactionStatus.SUCCESS
            "F", "FAILED" -> TransactionStatus.FAILED
            "C", "CANCELLED" -> TransactionStatus.FAILED
            "P", "PROCESSING" -> TransactionStatus.PROCESSING
            "I" -> TransactionStatus.PENDING
            else -> TransactionStatus.PENDING
        }
    }

    private sealed class CloudPollResult {
        data class Success(val result: PaymentResult) : CloudPollResult()
        data class Failure(val code: String, val message: String) : CloudPollResult()
        data class Error(val message: String) : CloudPollResult()
    }
}
