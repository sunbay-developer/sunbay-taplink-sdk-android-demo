package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceDecision
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceInfo
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.TerminalOnlineStatusInfo
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.util.SignatureConfigBuilder
import com.sunmi.tapro.taplink.demo.util.TipConfigBuilder
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.MessageType
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.repository.RestaurantOrderRepository
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount
import com.sunmi.tapro.taplink.sdk.model.common.PaymentCategory
import com.sunmi.tapro.taplink.sdk.model.common.TipConfig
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
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(RestaurantCheckoutState())
    val state: StateFlow<RestaurantCheckoutState> = _state.asStateFlow()
    private val paymentGeneration = AtomicInteger(0)
    private val terminalStateGeneration = AtomicInteger(0)
    private var acceptanceDecision: OfflineAcceptanceDecision? = null
    private var acceptanceHandled: AtomicBoolean? = null
    private var acceptanceJob: Job? = null

    init {
        viewModelScope.launch {
            DependencyProvider.connectionManager.connectionState.collect { connectionState ->
                _state.update { it.copy(connectionState = connectionState) }
                if (connectionState is ConnectionState.Connected) {
                    refreshTerminalState()
                } else {
                    _state.update {
                        it.copy(
                            terminalOnlineStatus = null,
                            terminalOfflineModeEnabled = null,
                            isLoadingTerminalState = false,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            orderRepository.orders.collect { orders ->
                _state.update { it.copy(recentOrders = orders.take(8)) }
            }
        }
    }

    fun handleIntent(intent: RestaurantCheckoutIntent) {
        when (intent) {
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
            RestaurantCheckoutIntent.RefreshTerminalState -> refreshTerminalState()
            RestaurantCheckoutIntent.SubmitPayment -> submitPayment()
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

    private fun refreshTerminalState() {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        val generation = terminalStateGeneration.incrementAndGet()
        val remaining = AtomicInteger(2)
        fun complete() {
            if (terminalStateGeneration.get() == generation &&
                remaining.decrementAndGet() == 0
            ) {
                _state.update { it.copy(isLoadingTerminalState = false) }
            }
        }
        _state.update { it.copy(isLoadingTerminalState = true) }
        paymentService.getOfflineMode(object : SafCallback<Boolean> {
            override fun onSuccess(result: Boolean) {
                viewModelScope.launch {
                    if (terminalStateGeneration.get() == generation) {
                        _state.update { it.copy(terminalOfflineModeEnabled = result) }
                    }
                    complete()
                }
            }

            override fun onFailure(error: SafOperationError) {
                viewModelScope.launch { complete() }
            }
        })
        paymentService.getTerminalOnlineStatus(object : SafCallback<TerminalOnlineStatusInfo> {
            override fun onSuccess(result: TerminalOnlineStatusInfo) {
                viewModelScope.launch {
                    if (terminalStateGeneration.get() == generation) {
                        _state.update { it.copy(terminalOnlineStatus = result) }
                    }
                    complete()
                }
            }

            override fun onFailure(error: SafOperationError) {
                viewModelScope.launch { complete() }
            }
        })
    }

    private fun submitPayment() {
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
            current.terminalOfflineModeEnabled != true
        ) {
            showMessage(
                MessageType.WARNING,
                "Offline SAF unavailable",
                "Enable terminal offline mode in SAF Queue before starting an offline-only sale.",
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
            )
        )

        val generation = paymentGeneration.incrementAndGet()
        _state.update {
            it.copy(
                isPaying = true,
                progressMessage = "Starting payment on terminal",
                message = null,
            )
        }
        val tipConfig = TipConfigBuilder.buildFromPreferences(getApplication())
            ?: TipConfig(useHostConfig = true)
        try {
            paymentService.executeSaleWithSaf(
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
            orderRepository.markCommunicationUnknown(
                requestId,
                LOCAL_REQUEST_ERROR,
                error.message ?: "Unable to submit payment request",
            )
            _state.update {
                it.copy(
                    isPaying = false,
                    progressMessage = null,
                    navigationRequestId = requestId,
                )
            }
        }
    }

    private fun paymentCallback(generation: Int, requestId: String) =
        object : PaymentCallback {
            override fun onProgress(status: String, message: String) {
                viewModelScope.launch {
                    if (paymentGeneration.get() == generation) {
                        _state.update {
                            it.copy(progressMessage = message.ifBlank { status })
                        }
                    }
                }
            }

            override fun onSuccess(result: PaymentResult) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation) return@launch
                    clearOfflineAcceptance()
                    orderRepository.applyPaymentResult(requestId, result)
                    _state.update {
                        it.copy(
                            isPaying = false,
                            progressMessage = null,
                            navigationRequestId = requestId,
                        )
                    }
                }
            }

            override fun onFailure(code: String, message: String) {
                viewModelScope.launch {
                    if (paymentGeneration.get() != generation) return@launch
                    clearOfflineAcceptance()
                    orderRepository.markCommunicationUnknown(requestId, code, message)
                    _state.update {
                        it.copy(
                            isPaying = false,
                            progressMessage = null,
                            navigationRequestId = requestId,
                        )
                    }
                }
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

    private fun newRequestId(): String =
        "SAF${UUID.randomUUID().toString().replace("-", "").take(25)}"

    private fun newReferenceOrderId(): String =
        "ORDER${System.currentTimeMillis().toString().takeLast(12)}"

    override fun onCleared() {
        completeOfflineAcceptance(false)
        super.onCleared()
    }

    private companion object {
        const val CURRENCY = "USD"
        const val MAX_AMOUNT_LENGTH = 12
        const val MAX_SEARCH_LENGTH = 40
        const val LOCAL_REQUEST_ERROR = "LOCAL_REQUEST_ERROR"
        const val TAG = "RestaurantCheckout"
    }
}
