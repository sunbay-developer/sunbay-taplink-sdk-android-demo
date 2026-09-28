package com.sunmi.tapro.taplink.saf.ui.screens.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.SafPendingSummary
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.MessageType
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.toSafUploadSummary
import com.sunmi.tapro.taplink.saf.model.resolvedTransactionAmount
import com.sunmi.tapro.taplink.saf.repository.TransactionRepository
import com.sunmi.tapro.taplink.saf.repository.RestaurantOrderRepository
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

class SafTransactionDetailViewModel(
    application: Application,
    private val transactionRequestId: String,
    private val paymentService: PaymentService = SafDependencies.paymentService,
    private val transactionRepository: TransactionRepository = SafDependencies.transactionRepository,
    private val restaurantOrderRepository: RestaurantOrderRepository =
        SafDependencies.restaurantOrderRepository,
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(
        SafTransactionDetailState(
            transaction = transactionRepository.getSafTransaction(transactionRequestId),
            restaurantOrder = restaurantOrderRepository.get(transactionRequestId),
        )
    )
    val state: StateFlow<SafTransactionDetailState> = _state.asStateFlow()
    private val operationGeneration = AtomicInteger(0)

    init {
        viewModelScope.launch {
            restaurantOrderRepository.orders.collect { orders ->
                _state.update { current ->
                    current.copy(
                        restaurantOrder = orders.firstOrNull {
                            it.transactionRequestId == transactionRequestId
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            transactionRepository.safTransactions.collect { transactions ->
                _state.update {
                    it.copy(transaction = transactions[transactionRequestId])
                }
            }
        }
        if (_state.value.transaction == null &&
            (_state.value.restaurantOrder?.offlineApproved == true ||
                _state.value.restaurantOrder?.safStatus != null)
        ) {
            reloadFromPending()
        }
    }

    fun handleIntent(intent: SafTransactionDetailIntent) {
        when (intent) {
            SafTransactionDetailIntent.Query -> query()
            SafTransactionDetailIntent.Upload -> upload()
            SafTransactionDetailIntent.Void -> void()
            is SafTransactionDetailIntent.Refund -> refund(intent.amount)
            SafTransactionDetailIntent.DismissMessage ->
                _state.update { it.copy(message = null) }
        }
    }

    private fun reloadFromPending() {
        beginSafOperation(SafDetailOperation.QUERY) { generation ->
            loadPendingPage(generation, 1)
        }
    }

    private fun loadPendingPage(generation: Int, pageNo: Int) {
        paymentService.listSafPending(
            pageNo = pageNo,
            pageSize = PAGE_SIZE,
            callback = safCallback(generation) { page ->
                transactionRepository.cachePendingTransactions(page.items)
                val transaction = page.items.firstOrNull {
                    it.transactionRequestId == transactionRequestId
                }
                val hasNextPage = page.pageNo * page.pageSize < page.totalCount
                if (transaction == null && hasNextPage) {
                    loadPendingPage(generation, page.pageNo + 1)
                } else {
                    _state.update {
                        it.copy(
                            transaction = transaction,
                            activeOperation = null,
                            message = if (transaction == null) {
                                Message(
                                    MessageType.ERROR,
                                    "Transaction not found",
                                    "The transaction is no longer present in the SAF pending list.",
                                    listOf(MessageAction.DISMISS),
                                )
                            } else {
                                null
                            },
                        )
                    }
                }
            },
        )
    }

    private fun query() {
        beginPaymentOperation(SafDetailOperation.QUERY) { callback ->
            paymentService.executeQuery(transactionRequestId, callback)
        }
    }

    private fun upload() {
        val transaction = requireTransaction() ?: return
        if (transaction.safStatus != SafStatusOption.PENDING) {
            showValidation("Upload", "Only pending SAF transactions can be uploaded.")
            return
        }
        beginSafOperation(SafDetailOperation.UPLOAD) { generation ->
            paymentService.uploadSafTransaction(
                transaction.transactionRequestId,
                safCallback(generation) { result ->
                    transactionRepository.upsertPendingTransaction(result)
                    restaurantOrderRepository.applySafResult(result)
                    _state.update {
                        it.copy(
                            transaction = result,
                            activeOperation = null,
                            message = successMessage("SAF upload request accepted."),
                        )
                    }
                },
            )
        }
    }

    private fun void() {
        val current = _state.value
        val transaction = current.transaction
        val order = current.restaurantOrder
        val safStatus = transaction?.safStatus ?: order?.safStatus
        if (safStatus == SafStatusOption.PENDING) {
            beginPaymentOperation(SafDetailOperation.VOID) { callback ->
                paymentService.voidPendingSafTransaction(
                    originalTransactionRequestId = transactionRequestId,
                    callback = callback,
                )
            }
            return
        }
        val isApprovedOnlineTransaction =
            safStatus == null && order?.status == RestaurantPaymentStatus.APPROVED
        if (safStatus != SafStatusOption.APPROVED && !isApprovedOnlineTransaction) {
            showValidation("Void", "Only approved transactions or pending SAF transactions can be voided.")
            return
        }
        val originalTransactionId = transaction?.transactionId
            ?: current.latestPaymentResult?.transactionId
            ?: order?.transactionId
        beginPaymentOperation(SafDetailOperation.VOID) { callback ->
            paymentService.executeVoid(
                referenceOrderId = transaction?.referenceOrderId
                    ?: order?.referenceOrderId.orEmpty(),
                transactionRequestId = newRequestId(),
                originalTransactionId = originalTransactionId.orEmpty(),
                originalTransactionRequestId = transactionRequestId,
                description = if (safStatus == null) {
                    "Void restaurant transaction"
                } else {
                    "Void SAF transaction"
                },
                reason = "Merchant request",
                callback = callback,
            )
        }
    }

    private fun refund(amountInput: String) {
        val current = _state.value
        val transaction = current.transaction
        val order = current.restaurantOrder
        val safStatus = transaction?.safStatus ?: order?.safStatus
        val isApprovedOnlineTransaction =
            safStatus == null && order?.status == RestaurantPaymentStatus.APPROVED
        if (safStatus != SafStatusOption.APPROVED && !isApprovedOnlineTransaction) {
            showValidation("Refund", "Only approved transactions can be refunded.")
            return
        }
        val amountCents = SafAmountFormatter.usdToCents(amountInput)
        if (amountCents == null) {
            showValidation("Refund amount", "Enter a positive amount with up to two decimals.")
            return
        }
        val refundableAmount = transaction?.resolvedTransactionAmount()
            ?: order?.finalTotalCents?.let(BigDecimal::valueOf)
            ?: order?.estimatedTotalCents?.let(BigDecimal::valueOf)
        if (refundableAmount != null && amountCents > refundableAmount) {
            showValidation("Refund amount", "The refund cannot exceed the transaction total.")
            return
        }
        val originalTransactionId = transaction?.transactionId
            ?: current.latestPaymentResult?.transactionId
            ?: order?.transactionId
        val currency = current.latestPaymentResult?.amount?.priceCurrency
            ?.takeIf(String::isNotBlank)
            ?: DEFAULT_CURRENCY
        beginPaymentOperation(SafDetailOperation.REFUND) { callback ->
            paymentService.executeRefund(
                referenceOrderId = transaction?.referenceOrderId
                    ?: order?.referenceOrderId.orEmpty(),
                transactionRequestId = newRequestId(),
                originalTransactionId = originalTransactionId.orEmpty(),
                originalTransactionRequestId = transactionRequestId,
                amount = amountCents.movePointLeft(2),
                currency = currency,
                description = if (safStatus == null) {
                    "Refund restaurant transaction"
                } else {
                    "Refund SAF transaction"
                },
                reason = "Customer request",
                callback = callback,
            )
        }
    }

    private fun beginPaymentOperation(
        operation: SafDetailOperation,
        block: (PaymentCallback) -> Unit,
    ) {
        val generation = operationGeneration.incrementAndGet()
        _state.update { it.copy(activeOperation = operation, message = null) }
        block(object : PaymentCallback {
            override fun onSuccess(result: PaymentResult) {
                if (operationGeneration.get() != generation) return
                applyPaymentResult(operation, result)
            }

            override fun onFailure(code: String, message: String) {
                if (operationGeneration.get() != generation) return
                showError(SafOperationError(code, message))
            }

            override fun onSafPendingBlocked(
                code: String,
                message: String,
                summary: SafPendingSummary?,
                canRetryWithSameId: Boolean,
            ) {
                if (operationGeneration.get() != generation) return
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
        })
    }

    private fun applyPaymentResult(operation: SafDetailOperation, result: PaymentResult) {
        val transaction = _state.value.transaction
        if (operation == SafDetailOperation.VOID &&
            transaction?.safStatus == SafStatusOption.PENDING
        ) {
            transactionRepository.removePendingTransaction(transaction.transactionRequestId)
        }
        when {
            operation == SafDetailOperation.QUERY -> {
                restaurantOrderRepository.applyPaymentResult(transactionRequestId, result)
                result.toSafUploadSummary(
                    fallback = transaction,
                    restaurantOrder = restaurantOrderRepository.get(transactionRequestId),
                )?.let { summary ->
                    transactionRepository.upsertPendingTransaction(summary)
                    _state.update { it.copy(transaction = summary) }
                }
            }
            operation == SafDetailOperation.VOID && result.isSuccess() ->
                restaurantOrderRepository.markStatus(
                    transactionRequestId,
                    RestaurantPaymentStatus.VOIDED,
                    "Transaction voided",
                )
        }
        val outcome = when {
            result.isSuccess() -> "approved"
            result.isProcessing() -> "processing"
            result.isCancelled() -> "cancelled"
            else -> "failed"
        }
        _state.update {
            it.copy(
                latestPaymentResult = result,
                activeOperation = null,
                message = Message(
                    type = when {
                        result.isSuccess() -> MessageType.SUCCESS
                        result.isProcessing() -> MessageType.INFO
                        result.isCancelled() -> MessageType.WARNING
                        else -> MessageType.ERROR
                    },
                    title = operation.displayName,
                    content = "Operation result: $outcome\n${result.code}: ${result.message}",
                    actions = listOf(MessageAction.DISMISS),
                ),
            )
        }
    }

    private fun beginSafOperation(
        operation: SafDetailOperation,
        block: (Int) -> Unit,
    ) {
        val generation = operationGeneration.incrementAndGet()
        _state.update { it.copy(activeOperation = operation, message = null) }
        block(generation)
    }

    private fun <T> safCallback(
        generation: Int,
        onSuccess: (T) -> Unit,
    ): SafCallback<T> = object : SafCallback<T> {
        override fun onSuccess(result: T) {
            if (operationGeneration.get() == generation) onSuccess(result)
        }

        override fun onFailure(error: SafOperationError) {
            if (operationGeneration.get() == generation) showError(error)
        }
    }

    private fun requireTransaction(): SafUploadSummary? =
        _state.value.transaction.also {
            if (it == null) {
                showValidation("Transaction", "The selected SAF transaction is unavailable.")
            }
        }

    private fun showValidation(field: String, reason: String) {
        _state.update {
            it.copy(
                activeOperation = null,
                message = ErrorHandler.handleValidationError(field, reason),
            )
        }
    }

    private fun showError(error: SafOperationError) {
        val pendingDetails = error.safPendingSummary?.let {
            "\nPending: ${it.pendingCount}, amount: " +
                SafAmountFormatter.centsToUsdCurrency(it.totalAmount)
        }.orEmpty()
        _state.update {
            it.copy(
                activeOperation = null,
                message = ErrorHandler.handlePaymentError(error.code, error.message).copy(
                    content = error.message + pendingDetails
                ),
            )
        }
    }

    private fun successMessage(content: String) = Message(
        MessageType.SUCCESS,
        "SAF",
        content,
        listOf(MessageAction.DISMISS),
    )

    private fun newRequestId(): String = UUID.randomUUID().toString().replace("-", "")

    private val SafDetailOperation.displayName: String
        get() = name.lowercase().replaceFirstChar(Char::uppercase)

    private companion object {
        const val PAGE_SIZE = 20
        const val DEFAULT_CURRENCY = "USD"
    }
}
