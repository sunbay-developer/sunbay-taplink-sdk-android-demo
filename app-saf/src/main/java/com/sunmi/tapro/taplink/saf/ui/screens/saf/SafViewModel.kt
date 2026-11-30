package com.sunmi.tapro.taplink.saf.ui.screens.saf

import com.sunmi.tapro.taplink.demo.service.networkStatusFor
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafConfig
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.SafPendingPage
import com.sunmi.tapro.taplink.demo.service.SafResultEventType
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadTaskHistory
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.MessageType
import com.sunmi.tapro.taplink.saf.model.resolveSafTransactionStatus
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.repository.TransactionRepository
import com.sunmi.tapro.taplink.saf.repository.RestaurantOrderRepository
import com.sunmi.tapro.taplink.saf.service.SafResultCoordinator
import com.sunmi.tapro.taplink.saf.util.ErrorHandler
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class SafViewModel(
    application: Application,
    private val paymentService: PaymentService = SafDependencies.paymentService,
    private val transactionRepository: TransactionRepository = SafDependencies.transactionRepository,
    private val restaurantOrderRepository: RestaurantOrderRepository =
        SafDependencies.restaurantOrderRepository,
    private val safResultCoordinator: SafResultCoordinator =
        SafDependencies.safResultCoordinator,
) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(SafState())
    val state: StateFlow<SafState> = _state.asStateFlow()
    private val refreshGeneration = AtomicInteger(0)
    private val pendingGeneration = AtomicInteger(0)
    private val paymentGeneration = AtomicInteger(0)

    init {
        SafUploadTaskHistory.init(application)
        viewModelScope.launch {
            SafUploadTaskHistory.taskIds.collect { ids ->
                _state.update { it.copy(uploadTaskIds = ids) }
            }
        }
        viewModelScope.launch {
            restaurantOrderRepository.orders.collect { orders ->
                _state.update {
                    it.copy(restaurantOrders = orders.associateBy { order ->
                        order.transactionRequestId
                    })
                }
            }
        }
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
        refresh()
    }

    fun handleIntent(intent: SafIntent) {
        when (intent) {
            SafIntent.Refresh -> refresh()
            is SafIntent.SetOfflineMode -> setOfflineMode(intent.enabled)
            SafIntent.ConfirmEnableOfflineMode -> confirmEnableOfflineMode()
            SafIntent.CancelEnableOfflineMode ->
                _state.update { it.copy(showEnableAuthorizationDialog = false) }
            is SafIntent.SaveConfig -> saveConfig(intent)
            is SafIntent.SetUploadMode -> setUploadMode(intent.modeName)
            is SafIntent.ToggleStatus -> toggleStatus(intent.status)
            SafIntent.QueryTransactions -> queryTransactions()
            SafIntent.BatchClose -> batchClose()
            SafIntent.PreviousPendingPage -> loadPendingPage(_state.value.pendingPageNo - 1)
            SafIntent.NextPendingPage -> loadPendingPage(_state.value.pendingPageNo + 1)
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
                    _state.update { it.copy(offlineModeEnabled = enabled, isRegistered = enabled) }
                    if (enabled) refreshSafData(generation)
                    else _state.update { it.copy(isLoading = false, isRegistered = false) }
                },
                onFailure = { error ->
                    if (refreshGeneration.get() == generation) {
                        _state.update { it.copy(offlineModeEnabled = false, isRegistered = false) }
                        showError(error)
                    }
                },
            )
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
        paymentService.listSafPending(_state.value.pendingPageNo, PAGE_SIZE, refreshCallback(generation, completeRequest) { value ->
            transactionRepository.cachePendingTransactions(value.items)
            _state.update { it.copy(pendingPage = value, pendingPageNo = value.pageNo) }
        })
    }

    private fun loadPendingPage(pageNo: Int) {
        if (pageNo < 1) return
        val generation = pendingGeneration.incrementAndGet()
        _state.update { it.copy(isLoading = true) }
        paymentService.listSafPending(
            pageNo,
            PAGE_SIZE,
            callback(
                onSuccess = { value ->
                    if (pendingGeneration.get() == generation) {
                        transactionRepository.cachePendingTransactions(value.items)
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
            ),
        )
    }

    private fun setOfflineMode(enabled: Boolean) {
        if (enabled) {
            _state.update { it.copy(showEnableAuthorizationDialog = true) }
            return
        }
        applyOfflineMode(false)
    }

    private fun confirmEnableOfflineMode() {
        _state.update { it.copy(showEnableAuthorizationDialog = false) }
        applyOfflineMode(true)
    }

    private fun applyOfflineMode(enabled: Boolean) {
        val manager = DependencyProvider.connectionManager
        val session = manager.connectionGeneration to manager.connectionState.value
        _state.update { it.copy(isLoading = true) }
        paymentService.setOfflineMode(enabled, callback { value ->
            if (session != (manager.connectionGeneration to manager.connectionState.value)) return@callback
            refreshGeneration.incrementAndGet()
            safResultCoordinator.feature.updateEnabled(value)
            _state.update {
                it.copy(
                    offlineModeEnabled = value,
                    isRegistered = value,
                    isLoading = false,
                    message = successMessage(
                        if (value) "SAF mode enabled" else "SAF mode disabled"
                    )
                )
            }
            if (value) refresh()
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
        _state.update { it.copy(activeOperation = SafOperation.SAVE_CONFIG) }
        paymentService.saveSafConfig(
            SafConfig(single, cumulative, count),
            callback { value ->
                _state.update {
                    it.copy(
                        safConfig = value,
                        activeOperation = null,
                        message = successMessage("SAF configuration saved"),
                    )
                }
            }
        )
    }

    private fun setUploadMode(modeName: String) {
        val mode = runCatching { SafUploadModeOption.valueOf(modeName) }.getOrNull() ?: return
        _state.update { it.copy(activeOperation = SafOperation.SET_UPLOAD_MODE) }
        paymentService.setSafUploadMode(mode, callback { value ->
            _state.update {
                it.copy(
                    uploadMode = value,
                    activeOperation = null,
                    message = successMessage("SAF upload mode updated"),
                )
            }
        })
    }

    private fun toggleStatus(status: String) {
        _state.update {
            it.copy(
                selectedTransactionStatus = if (status == it.selectedTransactionStatus) null else status
            )
        }
    }

    private fun queryTransactions() {
        _state.update { it.copy(activeOperation = SafOperation.QUERY_TRANSACTIONS) }
        paymentService.listSafTransactions(
            pageNo = 1,
            pageSize = 20,
            fromTime = null,
            toTime = null,
            transactionStatus = _state.value.selectedTransactionStatus,
            callback = callback { value ->
                transactionRepository.cachePendingTransactions(value.items)
                restaurantOrderRepository.applySafResults(value.items)
                _state.update {
                    it.copy(transactionsPage = value, activeOperation = null)
                }
            }
        )
    }

    private fun uploadOne(transactionRequestId: String) {
        _state.update { it.copy(activeOperation = SafOperation.UPLOAD_TRANSACTION) }
        paymentService.uploadSafTransaction(transactionRequestId, callback { value ->
            transactionRepository.upsertPendingTransaction(value)
            restaurantOrderRepository.applySafResult(value)
            _state.update {
                it.copy(
                    lastUpload = value,
                    activeOperation = null,
                    message = infoMessage("Upload result", value.transactionStatus ?: "Query required"),
                ).withHistoryUpdated(listOf(value))
            }
        })
    }

    private fun voidPending(transactionRequestId: String) {
        _state.update { it.copy(activeOperation = SafOperation.VOID_PENDING) }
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
                    val localVoidConfirmed = result.safStatus == SafStatusOption.VOIDED
                    if (localVoidConfirmed) {
                        transactionRepository.markVoided(transactionRequestId)
                        restaurantOrderRepository.markStatus(
                            transactionRequestId,
                            RestaurantPaymentStatus.VOIDED,
                            "Pending SAF transaction voided before upload",
                            safStatus = SafStatusOption.VOIDED,
                        )
                    }
                    _state.update {
                        it.copy(
                            pendingPage = if (localVoidConfirmed) it.pendingPage?.withoutVoided(transactionRequestId) else it.pendingPage,
                            activeOperation = null,
                            message = if (localVoidConfirmed) {
                                successMessage("Pending SAF transaction voided")
                            } else {
                                infoMessage(
                                    "SAF Void",
                                    "Void response received without an offline SAF status. Refreshing the host list."
                                )
                            },
                        ).let { next ->
                            if (localVoidConfirmed) next.withHistoryVoided(transactionRequestId) else next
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
        _state.update { it.copy(activeOperation = SafOperation.START_UPLOAD_ALL) }
        paymentService.startSafUploadAll(operationId, callback { value ->
            SafUploadTaskHistory.record(value.uploadTaskId)
            transactionRepository.cachePendingTransactions(value.items)
            restaurantOrderRepository.applySafResults(value.items)
            _state.update {
                it.copy(
                    uploadTask = value,
                    activeOperation = null,
                    message = successMessage("Upload task started"),
                ).withHistoryUpdated(value.items)
            }
        })
    }

    private fun queryTask(uploadTaskId: String?, operationId: String?) {
        // The SDK's SafUploadTaskQuery requires exactly one of uploadTaskId or operationId;
        // supplying both throws IllegalArgumentException. Normalize by preferring the task ID.
        val resolvedTaskId = uploadTaskId?.trim()?.takeIf(String::isNotBlank)
        val resolvedOperationId = operationId?.trim()?.takeIf(String::isNotBlank)
        val queryTaskId = resolvedTaskId
        val queryOperationId = if (resolvedTaskId == null) resolvedOperationId else null

        if (queryTaskId == null && queryOperationId == null) {
            _state.update {
                it.copy(
                    message = infoMessage(
                        "SAF",
                        "Enter an upload task ID or an operation ID to query the task"
                    )
                )
            }
            return
        }

        _state.update { it.copy(activeOperation = SafOperation.QUERY_UPLOAD_TASK) }
        paymentService.getSafUploadTask(queryTaskId, queryOperationId, callback { value ->
            SafUploadTaskHistory.record(value.uploadTaskId)
            transactionRepository.cachePendingTransactions(value.items)
            restaurantOrderRepository.applySafResults(value.items)
            _state.update { it.copy(uploadTask = value, activeOperation = null).withHistoryUpdated(value.items) }
        })
    }

    private fun batchClose() {
        val generation = paymentGeneration.incrementAndGet()
        _state.update {
            it.copy(activeOperation = SafOperation.BATCH_CLOSE, message = null)
        }
        paymentService.executeBatchClose(
            transactionRequestId = UUID.randomUUID().toString().replace("-", ""),
            description = "SAF demo batch close",
            callback = object : PaymentCallback {
                override fun onSuccess(result: PaymentResult) {
                    if (paymentGeneration.get() != generation) return
                    val outcome = when {
                        result.isSuccess() -> "Batch closed successfully"
                        result.isProcessing() -> "Batch close is processing"
                        result.isCancelled() -> "Batch close was cancelled"
                        else -> "Batch close failed"
                    }
                    val summary = result.batchCloseInfo?.let {
                        "\nClosed transactions: ${it.totalCount}"
                    }.orEmpty()
                    _state.update {
                        it.copy(
                            activeOperation = null,
                            message = Message(
                                type = when {
                                    result.isSuccess() -> MessageType.SUCCESS
                                    result.isProcessing() -> MessageType.INFO
                                    result.isCancelled() -> MessageType.WARNING
                                    else -> MessageType.ERROR
                                },
                                title = "Batch Close",
                                content = "$outcome$summary\n${result.code}: ${result.message}",
                                actions = listOf(MessageAction.DISMISS),
                            ),
                        )
                    }
                }

                override fun onFailure(code: String, message: String) {
                    if (paymentGeneration.get() != generation) return
                    showError(SafOperationError(code = code, message = message))
                }

                override fun onSafPendingBlocked(
                    code: String,
                    message: String,
                    summary: com.sunmi.tapro.taplink.demo.service.SafPendingSummary?,
                    canRetryWithSameId: Boolean,
                ) {
                    if (paymentGeneration.get() != generation) return
                    showError(
                        SafOperationError(
                            code = code,
                            message = message,
                            canRetryWithSameId = canRetryWithSameId,
                            safPendingBlocked = true,
                            safPendingSummary = summary,
                        )
                    )
                }
            },
        )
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
                activeOperation = null,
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
