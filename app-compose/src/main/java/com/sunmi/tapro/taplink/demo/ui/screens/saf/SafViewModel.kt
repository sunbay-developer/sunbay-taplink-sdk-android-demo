package com.sunmi.tapro.taplink.demo.ui.screens.saf

import com.sunmi.tapro.taplink.demo.service.networkStatusFor
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.MessageType
import com.sunmi.tapro.taplink.demo.model.resolveSafTransactionStatus
import com.sunmi.tapro.taplink.demo.repository.TransactionRepository
import com.sunmi.tapro.taplink.demo.service.OperationGeneration
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafConfig
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.SafPendingPage
import com.sunmi.tapro.taplink.demo.service.SafResultCoordinator
import com.sunmi.tapro.taplink.demo.service.SafResultEventType
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadTask
import com.sunmi.tapro.taplink.demo.service.SafUploadTaskHistory
import com.sunmi.tapro.taplink.demo.util.ErrorHandler
import com.sunmi.tapro.taplink.demo.util.SafAmountFormatter
import com.sunmi.tapro.taplink.demo.util.SafPreferences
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
    private val safResultCoordinator: SafResultCoordinator = DependencyProvider.safResultCoordinator,
) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(
        SafState(selectedSaleMode = SafPreferences.getSaleMode(application))
    )
    val state: StateFlow<SafState> = _state.asStateFlow()
    private val refreshGeneration = AtomicInteger(0)
    private val pendingGeneration = AtomicInteger(0)
    private val historyGeneration = AtomicInteger(0)
    private val taskGeneration = OperationGeneration { DependencyProvider.connectionManager.connectionGeneration }
    private var taskPollingJob: Job? = null

    init {
        SafUploadTaskHistory.init(application)
        viewModelScope.launch {
            SafUploadTaskHistory.taskIds.collect { ids ->
                _state.update { it.copy(uploadTaskIds = ids) }
            }
        }
        observeSafResults()
        refresh()
    }

    private fun observeSafResults() {
        viewModelScope.launch {
            safResultCoordinator.latestEvent.collect { event ->
                event ?: return@collect
                val title = when (event.type) {
                    SafResultEventType.FINAL_RESULT -> "SAF Final Result"
                }
                _state.update {
                    it.copy(
                        lastUpload = event.result,
                        message = infoMessage(title, event.result.transactionRequestId),
                    ).withHistoryUpdated(listOf(event.result))
                }
                refresh()
            }
        }
    }

    override fun onCleared() {
        taskGeneration.close()
        refreshGeneration.incrementAndGet()
        pendingGeneration.incrementAndGet()
        historyGeneration.incrementAndGet()
        taskPollingJob?.cancel()
        super.onCleared()
    }

    fun handleIntent(intent: SafIntent) {
        when (intent) {
            SafIntent.Refresh -> refresh()
            is SafIntent.SetOfflineMode -> setOfflineMode(intent.enabled)
            is SafIntent.SelectSaleMode -> selectSaleMode(intent.mode)
            is SafIntent.SaveConfig -> saveConfig(intent)
            is SafIntent.SetUploadMode -> setUploadMode(intent.modeName)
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
        _state.update { it.copy(isLoading = true) }
        val manager = DependencyProvider.connectionManager
        safResultCoordinator.feature.refresh(
            manager.connectionGeneration to manager.connectionState.value,
            force = true,
            callback = callback(
                onSuccess = { enabled ->
                    if (refreshGeneration.get() != generation) return@callback
                    _state.update { it.copy(offlineModeEnabled = enabled) }
                    if (enabled) {
                        refreshSafData(generation)
                    } else {
                        taskPollingJob?.cancel()
                        taskGeneration.invalidate()
                        _state.update { it.copy(isLoading = false, isAutoPollingTask = false) }
                    }
                },
                onFailure = { error ->
                    if (refreshGeneration.get() == generation) {
                        taskPollingJob?.cancel()
                        taskGeneration.invalidate()
                        _state.update { it.copy(offlineModeEnabled = false, isAutoPollingTask = false) }
                        showError(error)
                    }
                },
            ),
        )
    }

    private fun refreshSafData(generation: Int) {
        val remaining = AtomicInteger(4)
        val completeRequest = {
            if (refreshGeneration.get() == generation && remaining.decrementAndGet() == 0) {
                _state.update { it.copy(isLoading = false) }
            }
        }
        val terminalSn = paymentService.getDefaultTerminalSn()
        paymentService.getConnectedTerminals({ terminals ->
            if (refreshGeneration.get() == generation) {
                _state.update { it.copy(networkStatus = terminals.networkStatusFor(terminalSn)) }
            }
            completeRequest()
        }, { _, _ ->
            if (refreshGeneration.get() == generation) {
                _state.update { it.copy(networkStatus = "UNKNOWN") }
            }
            completeRequest()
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
        val manager = DependencyProvider.connectionManager
        val session = manager.connectionGeneration to manager.connectionState.value
        _state.update { it.copy(isLoading = true) }
        paymentService.setOfflineMode(enabled, callback { value ->
            if (session != (manager.connectionGeneration to manager.connectionState.value)) return@callback
            refreshGeneration.incrementAndGet()
            safResultCoordinator.feature.updateEnabled(value)
            if (!value) {
                taskPollingJob?.cancel()
                taskGeneration.invalidate()
            }
            _state.update {
                it.copy(
                    offlineModeEnabled = value,
                    isLoading = false,
                    isAutoPollingTask = if (value) it.isAutoPollingTask else false,
                    message = successMessage("Offline mode updated")
                )
            }
            if (value) refresh()
        })
    }

    private fun selectSaleMode(mode: SafModeOption) {
        SafPreferences.setSaleMode(getApplication(), mode)
        _state.update { it.copy(selectedSaleMode = mode) }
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

    private fun toggleStatus(status: String) {
        _state.update {
            it.copy(
                selectedTransactionStatus = if (status == it.selectedTransactionStatus) null else status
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
            transactionStatus = _state.value.selectedTransactionStatus,
            callback = callback(
                onSuccess = { value ->
                    if (historyGeneration.get() == generation) {
                        value.items.forEach(transactionRepository::applySafFinalResult)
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
            transactionRepository.applySafFinalResult(value)
            _state.update { it.copy(lastUpload = value, isUploading = false, message = infoMessage("Upload result", value.transactionStatus ?: "Query required")).withHistoryUpdated(listOf(value)) }
            refresh()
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
                        transactionStatus = result.transactionStatus,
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
                            pendingPage = if (result.safStatus == SafStatusOption.VOIDED) {
                                it.pendingPage?.withoutVoided(transactionRequestId)
                            } else {
                                it.pendingPage
                            },
                            isVoiding = false,
                            message = if (result.safStatus == SafStatusOption.VOIDED) {
                                successMessage("Pending SAF transaction voided")
                            } else {
                                infoMessage(
                                    "SAF Void",
                                    "Void response received without an offline SAF status. Refreshing the host list."
                                )
                            },
                        ).let { next ->
                            if (result.safStatus == SafStatusOption.VOIDED) next.withHistoryVoided(transactionRequestId) else next
                        }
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
        val generation = beginTaskOperation()
        val service = paymentService.forTerminal(paymentService.getConnectedDeviceId())
        _state.update { it.copy(isUploading = true) }
        service.startSafUploadAll(operationId, taskCallback(generation, service))
    }

    private fun queryTask(uploadTaskId: String?, operationId: String?) {
        val generation = beginTaskOperation()
        val service = paymentService.forTerminal(paymentService.getConnectedDeviceId())
        _state.update { it.copy(isRefreshingTask = true) }
        service.getSafUploadTask(
            uploadTaskId,
            operationId.takeIf { uploadTaskId.isNullOrBlank() },
            taskCallback(generation, service),
        )
    }

    private fun beginTaskOperation(): OperationGeneration.Token {
        taskPollingJob?.cancel()
        _state.update { it.copy(isAutoPollingTask = false) }
        return taskGeneration.next()
    }

    private fun acceptsTaskCallback(generation: OperationGeneration.Token): Boolean {
        if (!taskGeneration.owns(generation)) return false
        if (taskGeneration.isCurrent(generation)) return true
        taskGeneration.invalidate()
        taskPollingJob?.cancel()
        _state.update {
            it.copy(
                isUploading = false, isRefreshingTask = false, isAutoPollingTask = false,
                message = infoMessage("Connection changed", "Reconnect to the original terminal and query the saved upload task."),
            )
        }
        return false
    }

    private fun taskCallback(
        generation: OperationGeneration.Token,
        service: PaymentService,
    ): SafCallback<SafUploadTask> = callback(
        onSuccess = { task ->
            if (acceptsTaskCallback(generation)) {
                SafUploadTaskHistory.record(task.uploadTaskId)
                task.items.forEach(transactionRepository::applySafFinalResult)
                _state.update {
                    it.copy(uploadTask = task, isUploading = false, isRefreshingTask = false)
                        .withHistoryUpdated(task.items)
                }
                scheduleTaskPolling(task, generation, service)
            }
        },
        onFailure = { error ->
            if (acceptsTaskCallback(generation)) {
                taskGeneration.invalidate()
                _state.update { it.copy(isAutoPollingTask = false) }
                showError(error)
            }
        },
    )

    private fun scheduleTaskPolling(
        task: SafUploadTask,
        generation: OperationGeneration.Token,
        service: PaymentService,
    ) {
        taskPollingJob?.cancel()
        if (task.status != com.sunmi.tapro.taplink.demo.service.SafUploadTaskStatusOption.RUNNING) {
            taskGeneration.invalidate()
            _state.update { it.copy(isAutoPollingTask = false) }
            return
        }
        _state.update { it.copy(isAutoPollingTask = true) }
        taskPollingJob = viewModelScope.launch {
            delay(TASK_POLL_INTERVAL_MS)
            if (!acceptsTaskCallback(generation)) return@launch
            val uploadTaskId = task.uploadTaskId.takeIf(String::isNotBlank)
            service.getSafUploadTask(
                uploadTaskId = uploadTaskId,
                operationId = task.operationId.takeIf { uploadTaskId == null },
                callback = taskCallback(generation, service),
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
                viewModelScope.launch {
                    onSuccess(result)
                    onComplete()
                }
            }

            override fun onFailure(error: SafOperationError) {
                viewModelScope.launch {
                    onFailure(error)
                    onComplete()
                }
            }
        }

    private fun showError(error: SafOperationError) {
        SafUploadTaskHistory.record(error.uploadTaskId)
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

/** Drops a locally voided record from the displayed pending page and adjusts its totals. */
private fun SafPendingPage.withoutVoided(transactionRequestId: String): SafPendingPage {
    val removed = items.firstOrNull { it.transactionRequestId == transactionRequestId } ?: return this
    val removedAmount = removed.totalAmount ?: removed.amount ?: java.math.BigDecimal.ZERO
    return copy(
        items = items - removed,
        totalCount = (totalCount - 1).coerceAtLeast(0),
        totalAmount = (totalAmount - removedAmount).max(java.math.BigDecimal.ZERO),
    )
}


/** Replaces matching rows of the displayed history page so it follows SDK results without a re-query. */
private fun SafState.withHistoryUpdated(updates: List<SafUploadSummary>): SafState {
    val page = transactionsPage ?: return this
    if (updates.isEmpty()) return this
    val byId = updates.associateBy { it.transactionRequestId }
    if (page.items.none { it.transactionRequestId in byId }) return this
    return copy(
        transactionsPage = page.copy(
            items = page.items.map { old ->
                val new = byId[old.transactionRequestId] ?: return@map old
                new.copy(
                    referenceOrderId = new.referenceOrderId ?: old.referenceOrderId,
                    transactionId = new.transactionId ?: old.transactionId,
                    baseAmount = new.baseAmount ?: old.baseAmount,
                    amount = new.amount ?: old.amount,
                    tipAmount = new.tipAmount ?: old.tipAmount,
                    totalAmount = new.totalAmount ?: old.totalAmount,
                    createTime = new.createTime ?: old.createTime,
                    maskedPan = new.maskedPan ?: old.maskedPan,
                )
            }
        )
    )
}

/** Marks a history row as locally voided. */
private fun SafState.withHistoryVoided(transactionRequestId: String): SafState {
    val old = transactionsPage?.items?.firstOrNull { it.transactionRequestId == transactionRequestId } ?: return this
    return withHistoryUpdated(listOf(old.copy(safStatus = SafStatusOption.VOIDED, transactionStatus = null)))
}
