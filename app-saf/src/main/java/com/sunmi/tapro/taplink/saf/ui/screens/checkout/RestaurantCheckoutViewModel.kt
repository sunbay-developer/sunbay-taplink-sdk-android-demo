package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.BatchCloseInfo
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceDecision
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceInfo
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.HeadlessProgressEvent
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.OperationGeneration
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.SafPendingPage
import com.sunmi.tapro.taplink.demo.service.SafPendingSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadTask
import com.sunmi.tapro.taplink.demo.service.SafUploadTaskStatusOption
import com.sunmi.tapro.taplink.demo.service.networkStatusFor
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.util.SignatureConfigBuilder
import com.sunmi.tapro.taplink.demo.util.TipConfigBuilder
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.MessageType
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.TransactionStatus
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCatalog
import com.sunmi.tapro.taplink.saf.repository.RestaurantMenuPreferences
import com.sunmi.tapro.taplink.saf.repository.RestaurantOrderRepository
import com.sunmi.tapro.taplink.saf.repository.TransactionRepository
import com.sunmi.tapro.taplink.saf.service.SafResultCoordinator
import com.sunmi.tapro.taplink.saf.util.ErrorHandler
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter
import com.sunmi.tapro.taplink.sdk.model.common.PaymentCategory
import com.sunmi.tapro.taplink.sdk.model.common.TipConfig
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class RestaurantCheckoutViewModel(
    application: Application,
    private val paymentService: PaymentService = SafDependencies.paymentService,
    private val orderRepository: RestaurantOrderRepository =
        SafDependencies.restaurantOrderRepository,
    private val transactionRepository: TransactionRepository =
        SafDependencies.transactionRepository,
    private val safResultCoordinator: SafResultCoordinator =
        SafDependencies.safResultCoordinator,
) : AndroidViewModel(application) {
    private data class PendingBatchCloseRecovery(
        val transactionRequestId: String,
        val printReceipt: PrintReceipt,
        val service: PaymentService,
        val token: OperationGeneration.Token,
        val terminalSn: String?,
    )

    private val menuPreferences = RestaurantMenuPreferences(application)
    private val _state = MutableStateFlow(RestaurantCheckoutState(
        menuItems = defaultRestaurantMenu + menuPreferences.load(),
    ))
    val state: StateFlow<RestaurantCheckoutState> = _state.asStateFlow()
    private val paymentGeneration = AtomicInteger(0)
    private var activePaymentService: PaymentService? = null
    private val batchCloseGeneration = OperationGeneration(isSessionAvailable = {
        DependencyProvider.connectionManager.connectionState.value is ConnectionState.Connected
    }) {
        DependencyProvider.connectionManager.connectionGeneration
    }
    private val safPendingLoadGeneration = AtomicInteger(0)
    private val terminalStateGeneration = AtomicInteger(0)
    private var pendingBatchCloseRecovery: PendingBatchCloseRecovery? = null
    private var activeBatchCloseRecovery: PendingBatchCloseRecovery? = null
    private var acceptanceDecision: OfflineAcceptanceDecision? = null
    private var acceptanceHandled: AtomicBoolean? = null
    private var acceptanceJob: Job? = null

    init {
        viewModelScope.launch {
            DependencyProvider.connectionManager.connectionState.collect { connectionState ->
                _state.update { it.copy(connectionState = connectionState) }
                activeBatchCloseRecovery?.let { isCurrentBatchRecovery(it, connectionState) }
                if (connectionState is ConnectionState.Connected) {
                    refreshTerminalState()
                } else {
                    _state.update {
                        it.copy(
                            networkStatus = "UNKNOWN",
                            terminalOfflineModeEnabled = null,
                            isLoadingTerminalState = false,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            orderRepository.orders.collect { orders ->
                _state.update { it.copy(recentOrders = orders) }
            }
        }
    }

    fun handleIntent(intent: RestaurantCheckoutIntent) {
        when (intent) {
            RestaurantCheckoutIntent.ShowAddProduct ->
                _state.update { if (it.isPaying) it else it.copy(showAddProductDialog = true) }
            RestaurantCheckoutIntent.HideAddProduct ->
                _state.update { it.copy(showAddProductDialog = false) }
            is RestaurantCheckoutIntent.AddProduct -> addProduct(intent.name, intent.price)
            is RestaurantCheckoutIntent.ChangeQuantity ->
                changeQuantity(intent.itemId, intent.delta)
            is RestaurantCheckoutIntent.RemoveItem ->
                _state.update {
                    it.copy(quantities = it.quantities - intent.itemId)
                }
            is RestaurantCheckoutIntent.SetCategory ->
                _state.update { it.copy(selectedCategory = intent.value) }
            is RestaurantCheckoutIntent.SetSearchQuery ->
                _state.update { it.copy(searchQuery = intent.value.take(MAX_SEARCH_LENGTH)) }
            is RestaurantCheckoutIntent.SetTaxInput ->
                _state.update { it.copy(taxInput = intent.value.take(MAX_AMOUNT_LENGTH)) }
            is RestaurantCheckoutIntent.SetSaleMode ->
                _state.update { it.copy(saleMode = intent.value) }
            RestaurantCheckoutIntent.RefreshTerminalState -> refreshTerminalState(force = true)
            RestaurantCheckoutIntent.SubmitPayment -> submitPayment()
            RestaurantCheckoutIntent.RequestAbort -> {
                if (_state.value.paymentProgress?.canAbort == true) {
                    _state.update { it.copy(showAbortConfirmation = true) }
                }
            }
            RestaurantCheckoutIntent.ConfirmAbort -> abortPayment()
            RestaurantCheckoutIntent.DismissAbort -> _state.update { it.copy(showAbortConfirmation = false) }
            RestaurantCheckoutIntent.ShowQueryDialog -> _state.update { it.copy(showQueryDialog = true) }
            RestaurantCheckoutIntent.HideQueryDialog -> _state.update { it.copy(showQueryDialog = false) }
            is RestaurantCheckoutIntent.QueryTransaction -> queryTransaction(intent.transactionId, intent.requestId)
            RestaurantCheckoutIntent.DismissQueryResultDialog -> _state.update { it.copy(queriedPaymentResult = null) }
            RestaurantCheckoutIntent.QueryActivePayment -> queryActivePayment()
            is RestaurantCheckoutIntent.BatchClose -> batchClose(intent.printReceipt)
            RestaurantCheckoutIntent.LoadSafPendingTransactions -> loadSafPendingTransactions()
            RestaurantCheckoutIntent.ClearRecentTransactions -> clearRecentTransactions()
            RestaurantCheckoutIntent.ConfirmBatchCloseSafUpload -> confirmBatchCloseSafUpload()
            RestaurantCheckoutIntent.CancelBatchCloseSafUpload -> cancelBatchCloseSafUpload()
            RestaurantCheckoutIntent.DismissBatchCloseResult -> _state.update {
                it.copy(
                    showBatchCloseResultDialog = false,
                    batchCloseResult = null,
                    batchCloseBatchNo = null,
                    batchCloseResponse = null,
                    batchCloseError = null,
                    batchCloseProgressMessage = null,
                )
            }
            RestaurantCheckoutIntent.AcceptOffline -> completeOfflineAcceptance(true)
            RestaurantCheckoutIntent.RejectOffline -> completeOfflineAcceptance(false)
            RestaurantCheckoutIntent.DismissMessage ->
                _state.update { it.copy(message = null) }
            RestaurantCheckoutIntent.NavigationHandled ->
                _state.update {
                    it.copy(
                        quantities = emptyMap(),
                        taxInput = "0.00",
                        progressMessage = null,
                        navigationRequestId = null,
                    )
                }
        }
    }

    private fun addProduct(name: String, price: BigDecimal) {
        val current = _state.value
        if (current.isPaying || !current.showAddProductDialog) return
        val item = RestaurantMenuCatalog.create("custom-${UUID.randomUUID()}", name, price,
            current.selectedCategory) ?: return
        val items = current.menuItems + item
        menuPreferences.save(items)
        _state.update { it.copy(menuItems = items, selectedCategory = item.category,
            searchQuery = "", showAddProductDialog = false) }
    }

    private fun changeQuantity(itemId: String, delta: Int) {
        _state.update { current ->
            val quantity = ((current.quantities[itemId] ?: 0) + delta).coerceIn(0, 20)
            current.copy(
                quantities = if (quantity == 0) {
                    current.quantities - itemId
                } else {
                    current.quantities + (itemId to quantity)
                }
            )
        }
    }

    private fun refreshTerminalState(force: Boolean = false) {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        val generation = terminalStateGeneration.incrementAndGet()
        _state.update { it.copy(isLoadingTerminalState = true) }
        safResultCoordinator.feature.refresh(
            DependencyProvider.connectionManager.connectionGeneration to _state.value.connectionState,
            force = force,
            callback = object : SafCallback<Boolean> {
                override fun onSuccess(result: Boolean) {
                    viewModelScope.launch {
                        if (terminalStateGeneration.get() != generation) return@launch
                        _state.update {
                            it.copy(
                                terminalOfflineModeEnabled = result,
                                networkStatus = if (result) it.networkStatus else "UNKNOWN",
                            )
                        }
                        if (result) {
                            loadTerminalNetworkStatus(generation)
                        } else {
                            _state.update { it.copy(isLoadingTerminalState = false) }
                        }
                    }
                }

                override fun onFailure(error: SafOperationError) {
                    viewModelScope.launch {
                        if (terminalStateGeneration.get() == generation) {
                            _state.update { it.copy(isLoadingTerminalState = false) }
                        }
                    }
                }
            },
        )
    }

    private fun loadTerminalNetworkStatus(generation: Int) {
        val terminalSn = paymentService.getDefaultTerminalSn()
        paymentService.getConnectedTerminals({ terminals ->
            viewModelScope.launch {
                if (terminalStateGeneration.get() == generation) {
                    _state.update { it.copy(
                        networkStatus = terminals.networkStatusFor(terminalSn),
                        isLoadingTerminalState = false,
                    ) }
                }
            }
        }, { _, _ ->
            viewModelScope.launch {
                if (terminalStateGeneration.get() == generation) {
                    _state.update { it.copy(networkStatus = "UNKNOWN", isLoadingTerminalState = false) }
                }
            }
        })
    }

    private fun submitPayment(validateOfflineMode: Boolean = true) {
        val current = _state.value
        if (current.isPaying) return
        if (current.connectionState !is ConnectionState.Connected) {
            showMessage(MessageType.ERROR, "Terminal unavailable", "Connect a terminal before taking payment.")
            return
        }
        val taxCents = current.taxCents
        if (taxCents == null) {
            showMessage(MessageType.ERROR, "Tax amount", "Enter a valid non-negative USD amount with up to two decimals.")
            return
        }
        if (current.subtotalCents <= 0L) {
            showMessage(MessageType.WARNING, "Empty check", "Add at least one menu item before taking payment.")
            return
        }
        if (current.saleMode == com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode.OFFLINE_ONLY &&
            validateOfflineMode
        ) {
            validateOfflineModeAndSubmit()
            return
        }
        if (current.saleMode == com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode.OFFLINE_ONLY &&
            current.terminalOfflineModeEnabled != true
        ) {
            showMessage(
                MessageType.WARNING,
                "Offline SAF unavailable",
                "Enable SAF mode before starting an offline-only sale.",
            )
            return
        }
        val signatureConfig = try {
            SignatureConfigBuilder.buildFromPreferences(getApplication())
        } catch (error: IllegalArgumentException) {
            showMessage(
                MessageType.ERROR,
                "Signature configuration",
                error.message ?: "The saved signature configuration is invalid.",
            )
            return
        }

        val requestId = newRequestId()
        val referenceOrderId = newReferenceOrderId()
        val now = System.currentTimeMillis()
        val selectedLines = current.menuItems.mapNotNull { item ->
            val quantity = current.quantities[item.id] ?: 0
            if (quantity > 0) "$quantity x ${item.name}" else null
        }
        val terminalSn = paymentService.getConnectedDeviceId()
        orderRepository.create(
            RestaurantOrderRecord(
                referenceOrderId = referenceOrderId,
                transactionRequestId = requestId,
                tableName = current.tableName.trim(),
                diningMode = current.diningMode,
                lineSummary = selectedLines.joinToString(),
                subtotalCents = current.subtotalCents,
                taxCents = taxCents,
                estimatedTotalCents = current.subtotalCents + taxCents,
                saleMode = current.saleMode,
                status = RestaurantPaymentStatus.PROCESSING,
                createdAt = now,
                updatedAt = now,
                terminalSn = terminalSn,
            )
        )

        val generation = paymentGeneration.incrementAndGet()
        val service = paymentService.forTerminal(terminalSn)
        activePaymentService = service
        _state.update {
            it.copy(
                isPaying = true,
                progressMessage = "Starting payment on terminal",
                paymentProgress = RestaurantPaymentProgress(requestId, referenceOrderId,
                    current.subtotalCents + taxCents, terminalSn),
                showAbortConfirmation = false,
                message = null,
            )
        }
        val tipConfig = TipConfigBuilder.buildFromPreferences(getApplication())
            ?: TipConfig(useHostConfig = true)
        try {
            service.executeSaleWithSaf(
                referenceOrderId = referenceOrderId,
                transactionRequestId = requestId,
                amount = RestaurantAmount.centsToDollars(current.subtotalCents),
                currency = CURRENCY,
                description = "${current.diningMode.name}: ${current.tableName.trim()}",
                paymentCategory = PaymentCategory.CARD,
                taxAmount = RestaurantAmount.centsToDollars(taxCents)
                    .takeIf { taxCents > 0L },
                tipConfig = tipConfig,
                signatureConfig = signatureConfig,
                safMode = current.saleMode.safMode,
                onOfflineAcceptanceRequired = { info, decision ->
                    viewModelScope.launch {
                        if (paymentGeneration.get() == generation) {
                            showOfflineAcceptance(info, decision)
                        } else {
                            decision.reject()
                        }
                    }
                },
                callback = paymentCallback(generation, requestId),
            )
        } catch (error: Exception) {
            TLog.LogE(TAG, "Unable to submit restaurant SALE", error)
            paymentGeneration.incrementAndGet()
            activePaymentService = null
            orderRepository.markCommunicationUnknown(
                requestId,
                LOCAL_REQUEST_ERROR,
                error.message ?: "Unable to submit payment request",
            )
            _state.update {
                it.copy(
                    isPaying = false,
                    paymentProgress = null,
                    showAbortConfirmation = false,
                    progressMessage = null,
                    navigationRequestId = requestId,
                )
            }
        }
    }

    private fun validateOfflineModeAndSubmit() {
        val generation = terminalStateGeneration.incrementAndGet()
        _state.update { it.copy(isLoadingTerminalState = true, message = null) }
        safResultCoordinator.feature.refresh(
            DependencyProvider.connectionManager.connectionGeneration to _state.value.connectionState,
            force = true,
            callback = object : SafCallback<Boolean> {
                override fun onSuccess(result: Boolean) {
                    viewModelScope.launch {
                        if (terminalStateGeneration.get() != generation) return@launch
                        _state.update {
                            it.copy(
                                terminalOfflineModeEnabled = result,
                                isLoadingTerminalState = false,
                            )
                        }
                        if (result) {
                            submitPayment(validateOfflineMode = false)
                        } else {
                            showMessage(
                                MessageType.WARNING,
                                "Offline SAF unavailable",
                                "Enable SAF mode before starting an offline-only sale.",
                            )
                        }
                    }
                }

                override fun onFailure(error: SafOperationError) {
                    viewModelScope.launch {
                        if (terminalStateGeneration.get() != generation) return@launch
                        _state.update { it.copy(isLoadingTerminalState = false) }
                        showMessage(
                            MessageType.ERROR,
                            "Unable to verify SAF mode",
                            error.message,
                        )
                    }
                }
            },
        )
    }

    private fun paymentCallback(generation: Int, requestId: String) =
        object : PaymentCallback {
            override fun onProgress(status: String, message: String) {
                viewModelScope.launch {
                    if (paymentGeneration.get() == generation) {
                        _state.update {
                            it.copy(
                                progressMessage = message.ifBlank { status },
                                paymentProgress = it.paymentProgress?.onProgress(status),
                            )
                        }
                    }
                }
            }

            override fun onHeadlessProgress(event: HeadlessProgressEvent) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation ||
                        event.transactionRequestId?.let { it != requestId } == true
                    ) return@launch
                    _state.update {
                        it.copy(
                            progressMessage = event.eventMessage,
                            paymentProgress = it.paymentProgress?.onHeadlessProgress(event),
                            showAbortConfirmation = it.showAbortConfirmation && event.cancelable,
                        )
                    }
                }
            }

            override fun onSuccess(result: PaymentResult) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation) return@launch
                    if (result.isProcessing() && result.safStatus == null) {
                        _state.update { it.copy(paymentProgress = it.paymentProgress?.copy(
                            stage = PaymentStage.PROCESSING, terminalCancelable = false,
                            canQueryResult = true, isQuerying = false,
                        )) }
                        return@launch
                    }
                    paymentGeneration.incrementAndGet()
                    activePaymentService = null
                    clearOfflineAcceptance()
                    orderRepository.applyPaymentResult(requestId, result)
                    _state.update {
                        it.copy(
                            isPaying = false,
                            paymentProgress = null,
                            showAbortConfirmation = false,
                            progressMessage = null,
                            navigationRequestId = requestId,
                        )
                    }
                }
            }

            override fun onFailure(code: String, message: String) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation) return@launch
                    paymentGeneration.incrementAndGet()
                    activePaymentService = null
                    clearOfflineAcceptance()
                    orderRepository.markCommunicationUnknown(requestId, code, message)
                    _state.update {
                        it.copy(
                            isPaying = false,
                            paymentProgress = null,
                            showAbortConfirmation = false,
                            progressMessage = null,
                            navigationRequestId = requestId,
                        )
                    }
                }
            }
        }

    private fun abortPayment() {
        val progress = _state.value.paymentProgress ?: return
        _state.update { it.copy(showAbortConfirmation = false) }
        if (!progress.canAbort || !_state.value.isPaying) return
        val service = activePaymentService ?: return
        val generation = paymentGeneration.get()
        _state.update { it.copy(paymentProgress = progress.requestAbort()) }
        val callback = object : PaymentCallback {
            override fun onSuccess(result: PaymentResult) {
                val accepted = result.code == "100" && !result.isFailed()
                complete(accepted, if (accepted) "Cancellation requested. Waiting for the payment result."
                    else result.message)
            }

            override fun onFailure(code: String, message: String) {
                complete(false, "Cancellation was not confirmed ($code). $message")
            }

            private fun complete(accepted: Boolean, message: String) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation || !_state.value.isPaying) return@launch
                    _state.update { it.copy(paymentProgress = it.paymentProgress?.abortResponse(accepted, message)) }
                }
            }
        }
        try {
            service.executeAbort(null, progress.transactionRequestId, "Cashier requested cancellation", callback)
        } catch (error: Exception) {
            TLog.LogE(TAG, "Unable to submit payment abort", error)
            callback.onFailure(LOCAL_REQUEST_ERROR, error.message ?: "Unable to send cancellation")
        }
    }

    private fun queryActivePayment() {
        val progress = _state.value.paymentProgress ?: return
        if (!progress.canQueryResult || progress.isQuerying) return
        val service = activePaymentService ?: return
        val generation = paymentGeneration.get()
        _state.update { it.copy(paymentProgress = progress.copy(isQuerying = true, notice = null)) }
        val callback = object : PaymentCallback {
            override fun onSuccess(result: PaymentResult) {
                paymentCallback(generation, progress.transactionRequestId).onSuccess(result)
            }
            override fun onFailure(code: String, message: String) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation) return@launch
                    _state.update { it.copy(paymentProgress = it.paymentProgress?.copy(
                        isQuerying = false, notice = "Result query failed ($code). $message",
                    )) }
                }
            }
        }
        try {
            service.executeQuery(progress.transactionRequestId, callback)
        } catch (error: Exception) {
            TLog.LogE(TAG, "Unable to query active payment", error)
            callback.onFailure(LOCAL_REQUEST_ERROR, error.message ?: "Unable to query transaction")
        }
    }

    private fun queryTransaction(transactionId: String, requestId: String) {
        val service = activePaymentService
        if (service == null) {
            _state.update {
                it.copy(
                    message = Message(
                        type = com.sunmi.tapro.taplink.saf.model.MessageType.ERROR,
                        title = "Query Failed",
                        content = "Not connected to payment service",
                        actions = listOf(com.sunmi.tapro.taplink.saf.model.MessageAction.DISMISS)
                    )
                )
            }
            return
        }

        val normalizedTransactionId = transactionId.trim()
        val normalizedRequestId = requestId.trim()
        if (normalizedTransactionId.isEmpty() && normalizedRequestId.isEmpty()) return

        _state.update { it.copy(isQuerying = true, showQueryDialog = false) }

        val callback = object : com.sunmi.tapro.taplink.demo.service.PaymentCallback {
            override fun onSuccess(result: com.sunmi.tapro.taplink.demo.service.PaymentResult) {
                viewModelScope.launch {
                    val reqId = result.transactionRequestId ?: normalizedRequestId
                    if (reqId.isNotBlank()) {
                        orderRepository.applyPaymentResult(reqId, result)
                    }
                    _state.update {
                        it.copy(
                            isQuerying = false,
                            queriedPaymentResult = result,
                            message = null
                        )
                    }
                }
            }

            override fun onFailure(code: String, message: String) {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            isQuerying = false,
                            message = Message(
                                type = com.sunmi.tapro.taplink.saf.model.MessageType.ERROR,
                                title = "Query Failed",
                                content = "$code: $message",
                                actions = listOf(com.sunmi.tapro.taplink.saf.model.MessageAction.DISMISS)
                            )
                        )
                    }
                }
            }
        }

        try {
            if (normalizedRequestId.isNotEmpty()) {
                service.executeQueryWithIds(
                    transactionRequestId = normalizedRequestId,
                    transactionId = normalizedTransactionId.takeIf { it.isNotEmpty() },
                    callback = callback
                )
            } else {
                service.executeQueryByTransactionId(
                    transactionId = normalizedTransactionId,
                    callback = callback
                )
            }
        } catch (e: Exception) {
            callback.onFailure("QUERY_ERROR", e.message ?: "Failed to execute query")
        }
    }

    private fun showOfflineAcceptance(
        info: OfflineAcceptanceInfo,
        decision: OfflineAcceptanceDecision,
    ) {
        clearOfflineAcceptance()
        acceptanceDecision = decision
        acceptanceHandled = AtomicBoolean(false)
        _state.update {
            it.copy(
                offlineAcceptancePrompt = OfflineAcceptancePrompt(
                    transactionRequestId = info.transactionRequestId,
                    referenceOrderId = info.referenceOrderId,
                    amountCents = info.amount.toLong(),
                    remainingSeconds = info.timeoutSeconds.coerceAtLeast(0),
                ),
                progressMessage = "Terminal requests offline acceptance",
                paymentProgress = it.paymentProgress?.copy(
                    stage = PaymentStage.OFFLINE_ACCEPTANCE, amountCents = info.amount.toLong(),
                    amountIncludesTip = true,
                    terminalCancelable = false,
                ),
            )
        }
        acceptanceJob = viewModelScope.launch {
            repeat(info.timeoutSeconds.coerceAtLeast(0)) {
                delay(1_000)
                _state.update { state ->
                    state.copy(
                        offlineAcceptancePrompt = state.offlineAcceptancePrompt?.copy(
                            remainingSeconds =
                                (state.offlineAcceptancePrompt.remainingSeconds - 1).coerceAtLeast(0)
                        )
                    )
                }
            }
            completeOfflineAcceptance(false)
        }
    }

    private fun completeOfflineAcceptance(accept: Boolean) {
        val handled = acceptanceHandled ?: return
        if (!handled.compareAndSet(false, true)) return
        acceptanceJob?.cancel()
        if (accept) acceptanceDecision?.accept() else acceptanceDecision?.reject()
        acceptanceDecision = null
        acceptanceHandled = null
        _state.update { it.copy(offlineAcceptancePrompt = null) }
    }

    private fun clearOfflineAcceptance() {
        acceptanceJob?.cancel()
        acceptanceJob = null
        acceptanceDecision = null
        acceptanceHandled = null
        _state.update { it.copy(offlineAcceptancePrompt = null) }
    }

    private fun showMessage(type: MessageType, title: String, content: String) {
        _state.update {
            it.copy(
                message = Message(type, title, content, listOf(MessageAction.DISMISS))
            )
        }
    }

    private fun batchClose(printReceipt: PrintReceipt) {
        val current = _state.value
        if (current.isBatchClosing || current.showBatchCloseResultDialog ||
            current.isPaying || current.isLoadingSafPending
        ) return
        if (current.connectionState !is ConnectionState.Connected) {
            showMessage(
                MessageType.ERROR,
                "Terminal unavailable",
                "Connect a terminal before closing the batch.",
            )
            return
        }

        val transactionRequestId = UUID.randomUUID().toString().replace("-", "")
        val terminalSn = paymentService.getConnectedDeviceId()
        val request = PendingBatchCloseRecovery(
            transactionRequestId,
            printReceipt,
            paymentService.forTerminal(terminalSn),
            batchCloseGeneration.next(),
            terminalSn,
        )
        pendingBatchCloseRecovery = null
        transactionRepository.updateTransactionWithAmounts(
            transactionRequestId = transactionRequestId,
            status = TransactionStatus.PROCESSING,
        )
        _state.update {
            it.copy(
                isBatchClosing = true,
                showBatchCloseResultDialog = true,
                batchCloseResult = null,
                batchCloseBatchNo = null,
                batchCloseResponse = RestaurantBatchCloseResponse(transactionRequestId, terminalSn),
                batchCloseError = null,
                batchCloseProgressMessage = null,
                showBatchCloseSafPendingDialog = false,
                batchCloseSafPendingMessage = null,
                message = null,
            )
        }
        executeBatchClose(request, automaticRecoveryAttempted = false)
    }

    private fun executeBatchClose(
        request: PendingBatchCloseRecovery,
        automaticRecoveryAttempted: Boolean,
    ) {
        activeBatchCloseRecovery = null
        val transactionRequestId = request.transactionRequestId
        try {
            request.service.executeBatchClose(
                transactionRequestId = transactionRequestId,
                description = "Batch Close",
                printReceipt = request.printReceipt,
                callback = object : PaymentCallback {
                    override fun onSuccess(result: PaymentResult) {
                        if (!batchCloseGeneration.owns(request.token)) return
                        _state.update { it.copy(batchCloseResponse = it.batchCloseResponse?.received(result)) }
                        when {
                            result.isFailed() -> finishBatchCloseFailure(
                                transactionRequestId,
                                result.transactionResultCode ?: result.code,
                                result.message ?: "Batch close failed",
                            )
                            result.isProcessing() -> {
                                batchCloseGeneration.invalidate()
                                transactionRepository.updateTransactionWithAmounts(
                                    transactionRequestId = transactionRequestId,
                                    status = TransactionStatus.PROCESSING,
                                    transactionId = result.transactionId,
                                )
                                _state.update {
                                    it.copy(
                                        isBatchClosing = false,
                                        batchCloseProgressMessage =
                                            result.message ?: "Batch close is processing.",
                                    )
                                }
                            }
                            result.isSuccess() -> {
                                batchCloseGeneration.invalidate()
                                orderRepository.recordBatchClose()
                                transactionRepository.updateTransactionWithAmounts(
                                    transactionRequestId = transactionRequestId,
                                    status = TransactionStatus.SUCCESS,
                                    transactionId = result.transactionId,
                                    batchNo = result.batchNo,
                                    totalAmount = result.batchCloseInfo?.totalAmount,
                                )
                                _state.update {
                                    it.copy(
                                        isBatchClosing = false,
                                        showBatchCloseResultDialog = true,
                                        batchCloseResult = result.batchCloseInfo,
                                        batchCloseBatchNo = result.batchNo?.toString(),
                                        batchCloseError = null,
                                        batchCloseProgressMessage = null,
                                    )
                                }
                            }
                            else -> finishBatchCloseFailure(
                                transactionRequestId,
                                result.transactionResultCode ?: result.code,
                                result.message ?: "Unknown batch close result.",
                            )
                        }
                    }

                    override fun onFailure(code: String, message: String) {
                        if (batchCloseGeneration.owns(request.token)) {
                            recordBatchCloseErrorResponse(code, message)
                            finishBatchCloseFailure(transactionRequestId, code, message)
                        }
                    }

                    override fun onSafPendingBlocked(
                        code: String,
                        message: String,
                        summary: SafPendingSummary?,
                        canRetryWithSameId: Boolean,
                    ) {
                        if (!batchCloseGeneration.owns(request.token)) return
                        recordBatchCloseErrorResponse(code, message, summary)
                        if (code != "317" || !canRetryWithSameId || automaticRecoveryAttempted) {
                            val reason = when {
                                code != "317" -> "$code - $message"
                                !canRetryWithSameId ->
                                    "Pending SAF transactions block batch close, but retry with the same request ID is unavailable."
                                else ->
                                    "Pending SAF transactions still block batch close after upload."
                            }
                            finishBatchCloseFailure(transactionRequestId, code, reason)
                            return
                        }

                        val pendingDetails = summary?.let {
                            "${it.pendingCount} pending transaction(s) totaling " +
                                "${SafAmountFormatter.centsToUsdCurrency(it.totalAmount)}. " +
                                "${it.receiveUnknownCount} transaction(s) have unknown reception status. " +
                                "Upload now and retry this batch close?"
                        } ?: "Pending SAF transactions must be uploaded before batch close can continue. " +
                            "Upload now and retry this batch close?"
                        if (!isCurrentBatchRecovery(request)) return
                        pendingBatchCloseRecovery = request.copy(token = batchCloseGeneration.next())
                        activeBatchCloseRecovery = pendingBatchCloseRecovery
                        _state.update {
                            it.copy(
                                isBatchClosing = true,
                                showBatchCloseResultDialog = false,
                                showBatchCloseSafPendingDialog = true,
                                batchCloseSafPendingMessage = pendingDetails,
                                batchCloseError = null,
                                batchCloseProgressMessage = null,
                            )
                        }
                    }

                    override fun onProgress(status: String, message: String) {
                        if (batchCloseGeneration.owns(request.token)) {
                            _state.update {
                                it.copy(
                                    batchCloseProgressMessage =
                                        message.ifBlank { status },
                                )
                            }
                        }
                    }
                },
            )
        } catch (error: Exception) {
            if (batchCloseGeneration.owns(request.token)) {
                TLog.LogE(TAG, "Unable to submit batch close", error)
                finishBatchCloseFailure(
                    transactionRequestId,
                    "LOCAL_REQUEST_ERROR",
                    error.message ?: "Unable to submit batch close.",
                )
            }
        }
    }

    private fun confirmBatchCloseSafUpload() {
        val recovery = pendingBatchCloseRecovery ?: return
        if (!isCurrentBatchRecovery(recovery)) return
        pendingBatchCloseRecovery = null
        _state.update {
            it.copy(
                showBatchCloseSafPendingDialog = false,
                batchCloseSafPendingMessage = null,
                showBatchCloseResultDialog = true,
                batchCloseProgressMessage = "Uploading SAF pending transactions before retrying batch close.",
            )
        }
        transactionRepository.updateTransactionWithAmounts(
            transactionRequestId = recovery.transactionRequestId,
            status = TransactionStatus.PROCESSING,
        )
        startSafUploadForBatchClose(recovery)
    }

    private fun cancelBatchCloseSafUpload() {
        val recovery = pendingBatchCloseRecovery ?: return
        if (!isCurrentBatchRecovery(recovery)) return
        pendingBatchCloseRecovery = null
        finishBatchCloseFailure(
            recovery.transactionRequestId,
            "317",
            "Tapro blocked batch close with 317. SAF upload was not started.",
        )
    }

    private fun startSafUploadForBatchClose(recovery: PendingBatchCloseRecovery) {
        if (!isCurrentBatchRecovery(recovery)) return
        val operationId = UUID.randomUUID().toString()
        try {
            recovery.service.startSafUploadAll(
                operationId,
                object : SafCallback<SafUploadTask> {
                    override fun onSuccess(result: SafUploadTask) {
                        if (!isCurrentBatchRecovery(recovery)) return
                        cacheUploadTaskResults(result)
                        handleBatchCloseUploadTask(recovery, result, pollAttempt = 0)
                    }

                    override fun onFailure(error: SafOperationError) {
                        if (!isCurrentBatchRecovery(recovery)) return
                        finishBatchCloseFailure(
                            recovery.transactionRequestId,
                            error.code,
                            "Unable to upload pending SAF transactions: ${error.message}",
                        )
                    }
                },
            )
        } catch (error: Exception) {
            TLog.LogE(TAG, "Unable to start SAF upload for batch close", error)
            if (!isCurrentBatchRecovery(recovery)) return
            finishBatchCloseFailure(
                recovery.transactionRequestId,
                "SAF_UPLOAD_ERROR",
                error.message ?: "Unable to start SAF upload.",
            )
        }
    }

    private fun handleBatchCloseUploadTask(
        recovery: PendingBatchCloseRecovery,
        task: SafUploadTask,
        pollAttempt: Int,
    ) {
        if (!isCurrentBatchRecovery(recovery)) return
        when (task.status) {
            SafUploadTaskStatusOption.RUNNING -> {
                if (pollAttempt >= SAF_UPLOAD_MAX_POLL_ATTEMPTS) {
                    finishBatchCloseFailure(
                        recovery.transactionRequestId,
                        "SAF_UPLOAD_TIMEOUT",
                        "Timed out waiting for pending SAF transactions to upload.",
                    )
                    return
                }
                _state.update {
                    it.copy(
                        isBatchClosing = true,
                        batchCloseProgressMessage =
                            "Uploading SAF pending transactions: ${task.finalCount}/${task.totalCount} processed.",
                    )
                }
                viewModelScope.launch {
                    delay(SAF_UPLOAD_POLL_INTERVAL_MS)
                    if (!isCurrentBatchRecovery(recovery)) return@launch
                    val taskId = task.uploadTaskId.takeIf(String::isNotBlank)
                    try {
                        recovery.service.getSafUploadTask(
                            uploadTaskId = taskId,
                            operationId = task.operationId.takeIf { taskId == null },
                            callback = object : SafCallback<SafUploadTask> {
                                override fun onSuccess(result: SafUploadTask) {
                                    if (!isCurrentBatchRecovery(recovery)) return
                                    cacheUploadTaskResults(result)
                                    handleBatchCloseUploadTask(recovery, result, pollAttempt + 1)
                                }

                                override fun onFailure(error: SafOperationError) {
                                    if (!isCurrentBatchRecovery(recovery)) return
                                    finishBatchCloseFailure(
                                        recovery.transactionRequestId,
                                        error.code,
                                        "Unable to query the SAF upload task: ${error.message}",
                                    )
                                }
                            },
                        )
                    } catch (error: Exception) {
                        TLog.LogE(TAG, "Unable to query SAF upload task", error)
                        if (!isCurrentBatchRecovery(recovery)) return@launch
                        finishBatchCloseFailure(
                            recovery.transactionRequestId,
                            "SAF_UPLOAD_QUERY_ERROR",
                            error.message ?: "Unable to query the SAF upload task.",
                        )
                    }
                }
            }
            SafUploadTaskStatusOption.COMPLETED -> {
                if (task.pendingCount != 0 || task.errors.size != 0) {
                    finishBatchCloseFailure(
                        recovery.transactionRequestId,
                        "317",
                        "SAF upload completed with ${task.pendingCount} pending and " +
                            "${task.errors.size} operation error(s); batch close was not retried.",
                    )
                    return
                }
                _state.update {
                    it.copy(
                        isBatchClosing = true,
                        batchCloseProgressMessage =
                            "SAF upload completed. Retrying batch close with the same request ID.",
                    )
                }
                executeBatchClose(
                    recovery.copy(token = batchCloseGeneration.next()),
                    automaticRecoveryAttempted = true,
                )
            }
            SafUploadTaskStatusOption.COMPLETED_WITH_PENDING ->
                finishBatchCloseFailure(
                    recovery.transactionRequestId,
                    "317",
                    "SAF upload finished with ${task.pendingCount} pending and " +
                        "${task.errors.size} operation error(s); batch close was not retried.",
                )
        }
    }

    private fun isCurrentBatchRecovery(
        recovery: PendingBatchCloseRecovery,
        connectionState: ConnectionState = DependencyProvider.connectionManager.connectionState.value,
    ): Boolean {
        if (!batchCloseGeneration.owns(recovery.token)) return false
        if (isOriginalBatchTerminalConnected(recovery.terminalSn, connectionState) &&
            batchCloseGeneration.isCurrent(recovery.token)
        ) return true
        finishBatchCloseFailure(
            recovery.transactionRequestId,
            "CONNECTION_CHANGED",
            "The terminal connection changed. Upload monitoring and automatic batch retry stopped. " +
                "Reconnect the original terminal and check its SAF results.",
        )
        return false
    }

    private fun recordBatchCloseErrorResponse(
        code: String,
        message: String,
        summary: SafPendingSummary? = null,
    ) {
        _state.update {
            it.copy(batchCloseResponse = it.batchCloseResponse?.rejected(code, message, summary))
        }
    }

    private fun cacheUploadTaskResults(task: SafUploadTask) {
        transactionRepository.cachePendingTransactions(task.items)
        orderRepository.applySafResults(task.items)
    }

    private fun finishBatchCloseFailure(
        transactionRequestId: String,
        code: String,
        message: String,
    ) {
        batchCloseGeneration.invalidate()
        TLog.LogE(TAG, "Batch close failed: requestId=$transactionRequestId, code=$code, $message")
        pendingBatchCloseRecovery = null
        activeBatchCloseRecovery = null
        transactionRepository.updateTransactionWithAmounts(
            transactionRequestId = transactionRequestId,
            status = TransactionStatus.FAILED,
            errorCode = code,
            errorMessage = message,
        )
        _state.update {
            it.copy(
                isBatchClosing = false,
                showBatchCloseResultDialog = true,
                showBatchCloseSafPendingDialog = false,
                batchCloseSafPendingMessage = null,
                batchCloseResult = null,
                batchCloseError = message,
                batchCloseProgressMessage = null,
            )
        }
    }

    private fun loadSafPendingTransactions() {
        val current = _state.value
        if (current.isLoadingSafPending || current.isBatchClosing ||
            current.showBatchCloseResultDialog || current.isPaying
        ) return
        if (current.connectionState !is ConnectionState.Connected) {
            showMessage(
                MessageType.ERROR,
                "Terminal unavailable",
                "Connect a terminal before loading SAF pending transactions.",
            )
            return
        }
        if (current.terminalOfflineModeEnabled != true) {
            showMessage(
                MessageType.WARNING,
                "SAF mode is disabled",
                "Enable SAF mode before loading pending SAF transactions.",
            )
            return
        }
        val generation = safPendingLoadGeneration.incrementAndGet()
        _state.update { it.copy(isLoadingSafPending = true, message = null) }
        loadSafPendingPage(generation, pageNo = 1, accumulated = emptyList())
    }

    private fun loadSafPendingPage(
        generation: Int,
        pageNo: Int,
        accumulated: List<SafUploadSummary>,
    ) {
        try {
            paymentService.listSafPending(
                pageNo = pageNo,
                pageSize = SAF_PENDING_PAGE_SIZE,
                callback = object : SafCallback<SafPendingPage> {
                    override fun onSuccess(result: SafPendingPage) {
                        if (safPendingLoadGeneration.get() != generation) return
                        if (result.pageNo != pageNo ||
                            result.pageSize < 1 ||
                            result.totalCount < 0
                        ) {
                            _state.update {
                                it.copy(
                                    isLoadingSafPending = false,
                                    message = ErrorHandler.handlePaymentError(
                                        "SAF_SYNC_RESPONSE_ERROR",
                                        "The SAF pending list returned invalid paging information.",
                                    ),
                                )
                            }
                            return
                        }
                        val items = accumulated + result.items
                        val hasNextPage =
                            result.pageNo.toLong() * result.pageSize < result.totalCount.toLong()
                        if (hasNextPage) {
                            loadSafPendingPage(generation, result.pageNo + 1, items)
                            return
                        }

                        if (items.isEmpty()) {
                            _state.update {
                                it.copy(
                                    isLoadingSafPending = false,
                                    message = Message(
                                        type = MessageType.INFO,
                                        title = "No SAF pending transactions",
                                        content = "No remote SAF transactions were found. Local transactions were kept.",
                                        actions = listOf(MessageAction.DISMISS),
                                    ),
                                )
                            }
                            return
                        }

                        transactionRepository.cachePendingTransactions(items)
                        orderRepository.applySafResults(items)
                        _state.update {
                            it.copy(
                                isLoadingSafPending = false,
                                message = Message(
                                    type = MessageType.SUCCESS,
                                    title = "SAF transactions updated",
                                    content = "Loaded ${items.size} SAF pending transaction(s).",
                                    actions = listOf(MessageAction.DISMISS),
                                ),
                            )
                        }
                    }

                    override fun onFailure(error: SafOperationError) {
                        if (safPendingLoadGeneration.get() != generation) return
                        _state.update {
                            it.copy(
                                isLoadingSafPending = false,
                                message = ErrorHandler.handlePaymentError(
                                    error.code,
                                    error.message,
                                ),
                            )
                        }
                    }
                },
            )
        } catch (error: Exception) {
            if (safPendingLoadGeneration.get() == generation) {
                TLog.LogE(TAG, "Unable to load SAF pending transactions", error)
                _state.update {
                    it.copy(
                        isLoadingSafPending = false,
                        message = ErrorHandler.handlePaymentError(
                            "SAF_SYNC_ERROR",
                            error.message ?: "Unable to load SAF pending transactions.",
                        ),
                    )
                }
            }
        }
    }

    private fun clearRecentTransactions() {
        val current = _state.value
        if (current.isPaying || current.isBatchClosing || current.showBatchCloseResultDialog ||
            current.isLoadingSafPending
        ) return
        orderRepository.clearAll()
        transactionRepository.clearAllTransactions()
        _state.update {
            it.copy(
                message = Message(
                    type = MessageType.SUCCESS,
                    title = "Recent checks cleared",
                    content = "Local transaction data was cleared. Terminal transactions are unchanged.",
                    actions = listOf(MessageAction.DISMISS),
                ),
            )
        }
    }

    private fun newRequestId(): String =
        "SAF${UUID.randomUUID().toString().replace("-", "").take(25)}"

    private fun newReferenceOrderId(): String =
        "ORDER${System.currentTimeMillis().toString().takeLast(12)}"

    override fun onCleared() {
        paymentGeneration.incrementAndGet()
        activePaymentService = null
        batchCloseGeneration.close()
        pendingBatchCloseRecovery = null
        activeBatchCloseRecovery = null
        completeOfflineAcceptance(false)
        super.onCleared()
    }

    private companion object {
        const val CURRENCY = "USD"
        const val MAX_AMOUNT_LENGTH = 12
        const val MAX_SEARCH_LENGTH = 40
        const val SAF_UPLOAD_POLL_INTERVAL_MS = 1_000L
        const val SAF_UPLOAD_MAX_POLL_ATTEMPTS = 120
        const val SAF_PENDING_PAGE_SIZE = 100
        const val LOCAL_REQUEST_ERROR = "LOCAL_REQUEST_ERROR"
        const val TAG = "RestaurantCheckout"
    }
}
