package com.sunmi.tapro.taplink.demo.ui.screens.saf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.MessageType
import com.sunmi.tapro.taplink.demo.model.resolveSafTransactionStatus
import com.sunmi.tapro.taplink.demo.repository.TransactionRepository
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafConfig
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.SafResultListener
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadTask
import com.sunmi.tapro.taplink.demo.service.TerminalOnlineStatusInfo
import com.sunmi.tapro.taplink.demo.util.ErrorHandler
import com.sunmi.tapro.taplink.demo.util.SafAmountFormatter
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.concurrent.atomic.AtomicInteger

class SafViewModel(
    application: Application,
    private val paymentService: PaymentService = DependencyProvider.paymentService,
    private val transactionRepository: TransactionRepository = DependencyProvider.transactionRepository,
) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(SafState())
    val state: StateFlow<SafState> = _state.asStateFlow()
    private val refreshGeneration = AtomicInteger(0)
    private val pendingGeneration = AtomicInteger(0)
    private val historyGeneration = AtomicInteger(0)
    private val taskGeneration = AtomicInteger(0)
    private var taskPollingJob: Job? = null

    init {
        registerSafResultListener()
        refresh()
    }

    private fun registerSafResultListener() {
        paymentService.registerSafResultListener(object : SafResultListener {
            override fun onUploaded(result: SafUploadSummary) {
                syncTransactionStatus(result)
                _state.update { it.copy(lastUpload = result, message = infoMessage("SAF Uploaded", result.transactionRequestId)) }
                refresh()
            }

            override fun onFinalResult(result: SafUploadSummary) {
                syncTransactionStatus(result)
                _state.update { it.copy(lastUpload = result, message = infoMessage("SAF Final Result", result.transactionRequestId)) }
                refresh()
            }
        })
        _state.update { it.copy(isResultCallbackRegistered = true) }
    }

    private fun syncTransactionStatus(result: SafUploadSummary) {
        val transactionStatus = resolveSafTransactionStatus(
            offlineApproved = result.offlineApproved,
            safStatus = result.safStatus,
        ) ?: return
        transactionRepository.updateTransactionWithAmounts(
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
    }

    override fun onCleared() {
        taskPollingJob?.cancel()
        paymentService.removeSafResultListener()
        super.onCleared()
    }

    fun handleIntent(intent: SafIntent) {
        when (intent) {
            SafIntent.Refresh -> refresh()
            is SafIntent.SetOfflineMode -> setOfflineMode(intent.enabled)
            is SafIntent.SaveConfig -> saveConfig(intent)
            is SafIntent.SetUploadMode -> setUploadMode(intent.modeName)
            is SafIntent.SetResultCallbackRegistered ->
                setResultCallbackRegistered(intent.registered)
            is SafIntent.ToggleStatus -> toggleStatus(intent.status)
            is SafIntent.SetHistoryRange -> setHistoryRange(intent.range)
            SafIntent.QueryTransactions -> queryTransactions()
            SafIntent.PreviousPendingPage -> loadPendingPage(_state.value.pendingPageNo - 1)
            SafIntent.NextPendingPage -> loadPendingPage(_state.value.pendingPageNo + 1)
            SafIntent.PreviousHistoryPage -> queryTransactions(_state.value.historyPageNo - 1)
            SafIntent.NextHistoryPage -> queryTransactions(_state.value.historyPageNo + 1)
            is SafIntent.UploadOne -> uploadOne(intent.transactionRequestId)
            is SafIntent.VoidPending -> voidPending(intent.transactionRequestId)
            is SafIntent.StartUploadAll -> startUploadAll(intent.operationId)
            is SafIntent.QueryTask -> queryTask(intent.uploadTaskId, intent.operationId)
            SafIntent.DismissMessage -> _state.update { it.copy(message = null) }
        }
    }

    private fun refresh() {
        val generation = refreshGeneration.incrementAndGet()
        val remaining = AtomicInteger(5)
        val completeRequest = {
            if (refreshGeneration.get() == generation && remaining.decrementAndGet() == 0) {
                _state.update { it.copy(isLoading = false) }
            }
        }
        _state.update { it.copy(isLoading = true) }
        paymentService.getOfflineMode(refreshCallback(generation, completeRequest) { value ->
            _state.update { it.copy(offlineModeEnabled = value) }
        })
        paymentService.getTerminalOnlineStatus(refreshCallback(generation, completeRequest) { value ->
            _state.update { it.copy(terminalOnlineStatus = value) }
        })
        paymentService.getSafConfig(refreshCallback(generation, completeRequest) { value ->
            _state.update { it.copy(safConfig = value) }
        })
        paymentService.getSafUploadMode(refreshCallback(generation, completeRequest) { value ->
            _state.update { it.copy(uploadMode = value) }
        })
        paymentService.listSafPending(
            _state.value.pendingPageNo,
            PAGE_SIZE,
            refreshCallback(generation, completeRequest) { value ->
                _state.update { it.copy(pendingPage = value, pendingPageNo = value.pageNo) }
            }
        )
    }

    private fun setResultCallbackRegistered(registered: Boolean) {
        if (registered) {
            registerSafResultListener()
        } else {
            paymentService.removeSafResultListener()
            _state.update { it.copy(isResultCallbackRegistered = false) }
        }
    }

    private fun loadPendingPage(pageNo: Int) {
        if (pageNo < 1) return
        val generation = pendingGeneration.incrementAndGet()
        _state.update { it.copy(isLoading = true) }
        paymentService.listSafPending(pageNo, PAGE_SIZE, callback(
            onSuccess = { value ->
                if (pendingGeneration.get() == generation) {
                    _state.update {
                        it.copy(
                            pendingPage = value,
                            pendingPageNo = value.pageNo,
                            isLoading = false,
                        )
                    }
                }
            },
            onFailure = { error ->
                if (pendingGeneration.get() == generation) showError(error)
            },
        ))
    }

    private fun setHistoryRange(range: SafHistoryRange) {
        _state.update { it.copy(historyRange = range, historyPageNo = 1) }
    }

    private fun historyTimeRange(now: Long = System.currentTimeMillis()): Pair<Long?, Long?> =
        when (_state.value.historyRange) {
            SafHistoryRange.ALL_TIME -> null to null
            SafHistoryRange.LAST_24_HOURS -> now - 24 * 60 * 60 * 1000L to now
            SafHistoryRange.LAST_7_DAYS -> now - 7 * 24 * 60 * 60 * 1000L to now
        }

    private fun setOfflineMode(enabled: Boolean) {
        _state.update { it.copy(isLoading = true) }
        paymentService.setOfflineMode(enabled, callback { value ->
            _state.update {
                it.copy(
                    offlineModeEnabled = value,
                    isLoading = false,
                    message = successMessage("Offline mode updated")
                )
            }
        })
    }

    private fun saveConfig(intent: SafIntent.SaveConfig) {
        val single = parseAmount(intent.singleTransactionLimit)
        val cumulative = parseAmount(intent.cumulativeAmountLimit)
        val count = intent.cumulativeCountLimit.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        if (single == null && intent.singleTransactionLimit.isNotBlank() ||
            cumulative == null && intent.cumulativeAmountLimit.isNotBlank() ||
            intent.cumulativeCountLimit.isNotBlank() && count == null
        ) {
            _state.update {
                it.copy(
                    message = ErrorHandler.handleValidationError(
                        "SAF configuration",
                        "Use positive USD amounts with up to two decimals and a positive count."
                    )
                )
            }
            return
        }
        if (single != null && cumulative != null && cumulative < single) {
            _state.update {
                it.copy(
                    message = ErrorHandler.handleValidationError(
                        "Cumulative amount limit",
                        "Must not be lower than the single-transaction limit."
                    )
                )
            }
            return
        }
        _state.update { it.copy(isSavingConfig = true) }
        paymentService.saveSafConfig(
            SafConfig(single, cumulative, count),
            callback { value ->
                _state.update { it.copy(safConfig = value, isSavingConfig = false, message = successMessage("SAF configuration saved")) }
            }
        )
    }

    private fun setUploadMode(modeName: String) {
        val mode = runCatching { SafUploadModeOption.valueOf(modeName) }.getOrNull() ?: return
        paymentService.setSafUploadMode(mode, callback { value ->
            _state.update { it.copy(uploadMode = value, message = successMessage("SAF upload mode updated")) }
        })
    }

    private fun toggleStatus(status: SafStatusOption) {
        _state.update {
            it.copy(
                selectedStatuses = if (status in it.selectedStatuses) {
                    it.selectedStatuses - status
                } else {
                    it.selectedStatuses + status
                }
            )
        }
    }

    private fun queryTransactions(pageNo: Int = 1) {
        if (pageNo < 1) return
        val generation = historyGeneration.incrementAndGet()
        val (fromTime, toTime) = historyTimeRange()
        paymentService.listSafTransactions(
            pageNo = pageNo,
            pageSize = PAGE_SIZE,
            fromTime = fromTime,
            toTime = toTime,
            statuses = _state.value.selectedStatuses.toList(),
            callback = callback(
                onSuccess = { value ->
                    if (historyGeneration.get() == generation) {
                        _state.update {
                            it.copy(transactionsPage = value, historyPageNo = value.pageNo)
                        }
                    }
                },
                onFailure = { error ->
                    if (historyGeneration.get() == generation) showError(error)
                },
            )
        )
    }

    private fun uploadOne(transactionRequestId: String) {
        _state.update { it.copy(isUploading = true) }
        paymentService.uploadSafTransaction(transactionRequestId, callback { value ->
            _state.update { it.copy(lastUpload = value, isUploading = false, message = successMessage("Upload request accepted")) }
        })
    }

    private fun voidPending(transactionRequestId: String) {
        _state.update { it.copy(isVoiding = true) }
        paymentService.voidPendingSafTransaction(
            originalTransactionRequestId = transactionRequestId,
            callback = object : PaymentCallback {
                override fun onSuccess(result: PaymentResult) {
                    val status = resolveSafTransactionStatus(
                        offlineApproved = result.offlineApproved,
                        safStatus = result.safStatus,
                    )
                    if (status != null) {
                        transactionRepository.updateTransactionWithAmounts(
                            transactionRequestId = transactionRequestId,
                            status = status,
                            transactionId = result.transactionId ?: result.originalTransactionId,
                            errorCode = result.transactionResultCode,
                            errorMessage = result.transactionResultMsg,
                            offlineApproved = result.offlineApproved,
                            safStatus = result.safStatus,
                            safDetail = result.safDetail,
                        )
                    }
                    _state.update {
                        it.copy(
                            isVoiding = false,
                            message = if (status != null) {
                                successMessage("Pending SAF transaction voided")
                            } else {
                                infoMessage(
                                    "SAF Void",
                                    "Void response received without an offline SAF status. Refreshing the host list."
                                )
                            },
                        )
                    }
                    refresh()
                }

                override fun onFailure(code: String, message: String) {
                    showError(SafOperationError(code = code, message = message))
                }
            }
        )
    }

    private fun startUploadAll(operationId: String) {
        if (operationId.isBlank()) {
            _state.update {
                it.copy(
                    message = ErrorHandler.handleValidationError(
                        "Operation ID",
                        "Enter a globally unique operation ID."
                    )
                )
            }
            return
        }
        _state.update { it.copy(isUploading = true) }
        paymentService.startSafUploadAll(operationId, callback { value ->
            _state.update { it.copy(uploadTask = value, isUploading = false, message = successMessage("Upload task started")) }
            scheduleTaskPolling(value)
        })
    }

    private fun queryTask(uploadTaskId: String?, operationId: String?) {
        _state.update { it.copy(isRefreshingTask = true) }
        paymentService.getSafUploadTask(uploadTaskId, operationId, callback { value ->
            _state.update { it.copy(uploadTask = value, isRefreshingTask = false) }
            scheduleTaskPolling(value)
        })
    }

    private fun scheduleTaskPolling(task: SafUploadTask) {
        taskPollingJob?.cancel()
        if (task.status != com.sunmi.tapro.taplink.demo.service.SafUploadTaskStatusOption.RUNNING) {
            _state.update { it.copy(isAutoPollingTask = false) }
            return
        }
        val generation = taskGeneration.incrementAndGet()
        _state.update { it.copy(isAutoPollingTask = true) }
        taskPollingJob = viewModelScope.launch {
            delay(TASK_POLL_INTERVAL_MS)
            if (taskGeneration.get() != generation) return@launch
            paymentService.getSafUploadTask(
                uploadTaskId = task.uploadTaskId,
                operationId = task.operationId,
                callback = callback(
                    onSuccess = { updatedTask ->
                        if (taskGeneration.get() == generation) {
                            _state.update { it.copy(uploadTask = updatedTask) }
                            scheduleTaskPolling(updatedTask)
                        }
                    },
                    onFailure = { error ->
                        if (taskGeneration.get() == generation) {
                            _state.update { it.copy(isAutoPollingTask = false) }
                            showError(error)
                        }
                    },
                ),
            )
        }
    }

    private fun parseAmount(value: String): BigDecimal? = SafAmountFormatter.usdToCents(value)

    private fun <T> refreshCallback(
        generation: Int,
        onComplete: () -> Unit,
        onSuccess: (T) -> Unit
    ): SafCallback<T> = callback(
        onSuccess = { result ->
            if (refreshGeneration.get() == generation) {
                onSuccess(result)
            }
        },
        onFailure = { error ->
            if (refreshGeneration.get() == generation) {
                showError(error)
            }
        },
        onComplete = onComplete
    )

    private fun <T> callback(
        onFailure: (SafOperationError) -> Unit = ::showError,
        onComplete: () -> Unit = {},
        onSuccess: (T) -> Unit
    ): SafCallback<T> =
        object : SafCallback<T> {
            override fun onSuccess(result: T) {
                onSuccess(result)
                onComplete()
            }

            override fun onFailure(error: SafOperationError) {
                onFailure(error)
                onComplete()
            }
        }

    private fun showError(error: SafOperationError) {
        _state.update {
            it.copy(
                isLoading = false,
                isSavingConfig = false,
                isUploading = false,
                isVoiding = false,
                isRefreshingTask = false,
                message = safErrorMessage(error)
            )
        }
    }

    private fun safErrorMessage(error: SafOperationError): Message {
        val category = ErrorHandler.classifyError(error.code, error.message)
        val pendingBlocked = error.safPendingBlocked || error.code == "317"
        val retryable = error.code != "306" && !pendingBlocked && (
            error.canRetryWithSameId ||
                error.transactionRequestId == null && ErrorHandler.isRetryable(error.code, category)
            )
        val base = ErrorHandler.handlePaymentError(error.code, error.message)
        val details = buildList {
            error.suggestion?.takeIf(String::isNotBlank)?.let { add("Suggestion: $it") }
            error.safPendingSummary?.let {
                add("Pending transactions: ${it.pendingCount}")
                add("Pending amount: ${SafAmountFormatter.centsToUsdCurrency(it.totalAmount)}")
                add("Unknown reception status: ${it.receiveUnknownCount}")
            }
            error.operationId?.takeIf(String::isNotBlank)?.let { add("Operation ID: $it") }
            error.uploadTaskId?.takeIf(String::isNotBlank)?.let { add("Upload task ID: $it") }
            error.referenceOrderId?.takeIf(String::isNotBlank)?.let { add("Reference order ID: $it") }
            error.transactionId?.takeIf(String::isNotBlank)?.let { add("Transaction ID: $it") }
            error.transactionRequestId?.takeIf(String::isNotBlank)?.let {
                add("Transaction request ID: $it")
            }
            error.traceId?.takeIf(String::isNotBlank)?.let { add("Trace ID: $it") }
        }
        return base.copy(
            title = if (pendingBlocked) "Pending SAF Transactions" else base.title,
            content = buildString {
                append(base.content)
                if (details.isNotEmpty()) {
                    append("\n\n")
                    append(details.joinToString("\n"))
                }
            },
            actions = if (retryable) {
                listOf(MessageAction.RETRY, MessageAction.DISMISS)
            } else {
                listOf(MessageAction.DISMISS)
            }
        )
    }

    private fun infoMessage(title: String, content: String) =
        Message(MessageType.INFO, title, content, listOf(MessageAction.DISMISS))

    private fun successMessage(content: String) =
        Message(MessageType.SUCCESS, "SAF", content, listOf(MessageAction.DISMISS))

    private companion object {
        const val PAGE_SIZE = 20
        const val TASK_POLL_INTERVAL_MS = 1_000L
    }
}
