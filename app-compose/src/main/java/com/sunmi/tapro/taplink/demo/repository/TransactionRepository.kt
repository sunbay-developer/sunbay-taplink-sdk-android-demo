package com.sunmi.tapro.taplink.demo.repository

import android.content.Context
import android.content.SharedPreferences
import com.fasterxml.jackson.core.type.TypeReference
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.BatchCloseInfo
import com.sunmi.tapro.taplink.demo.model.OrderItem
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.resolveSafResultStatus
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.TransactionRecovery
import com.sunmi.tapro.taplink.demo.service.cloud.CloudOrderSummary
import com.sunmi.tapro.taplink.demo.service.HeadlessProgressEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal

/**
 * Transaction Repository (Singleton)
 * 
 * Responsible for managing CRUD operations for transaction records, using SharedPreferences for persistence
 * 
 * Features:
 * - Add new transaction records
 * - Update transaction records
 * - Delete transaction records
 * - Query transaction records (by ID, order number, type, etc.)
 * - Get all transaction records
 * - Reactive updates via StateFlow
 * 
 * Note:
 * - Uses SharedPreferences for persistent storage
 * - Data persists across app restarts
 * - Provides StateFlow for reactive UI updates
 */
class TransactionRepository private constructor(context: Context) {
    
    companion object {
        private const val TAG = "TransactionRepository"
        private const val PREFS_NAME = "transaction_repository"
        private const val KEY_TRANSACTIONS = "transactions"
        private const val KEY_ORDER_ITEMS = "order_items"

        /** 金额最小单位(cents)转「元」时的小数位（cents → dollars 即左移 2 位）。 */
        private const val CENTS_DECIMAL_PLACES = 2
        
        @Volatile
        private var instance: TransactionRepository? = null
        
        fun getInstance(context: Context): TransactionRepository {
            return instance ?: synchronized(this) {
                instance ?: TransactionRepository(context.applicationContext).also { instance = it }
            }
        }
        
        // Backward compatibility methods - delegate to singleton instance
        // These will be removed in Phase 11 when legacy code is deleted
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun addTransaction(transaction: Transaction): Boolean {
            return instance?.addTransaction(transaction) ?: false
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun updateTransaction(
            transactionRequestId: String,
            updater: (Transaction) -> Transaction
        ): Boolean {
            return instance?.updateTransaction(transactionRequestId, updater) ?: false
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun updateTransactionStatus(
            transactionRequestId: String,
            status: TransactionStatus,
            transactionId: String? = null,
            authCode: String? = null,
            errorCode: String? = null,
            errorMessage: String? = null
        ): Boolean {
            return instance?.updateTransactionStatus(
                transactionRequestId, status, transactionId, authCode, errorCode, errorMessage
            ) ?: false
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun updateTransactionWithAmounts(
            transactionRequestId: String,
            status: TransactionStatus,
            transactionId: String? = null,
            authCode: String? = null,
            errorCode: String? = null,
            errorMessage: String? = null,
            orderAmount: BigDecimal? = null,
            totalAmount: BigDecimal? = null,
            tipAmount: BigDecimal? = null,
            taxAmount: BigDecimal? = null,
            cashbackAmount: BigDecimal? = null,
            serviceFee: BigDecimal? = null,
            batchNo: Int? = null,
            batchCloseInfo: BatchCloseInfo? = null,
            completeTime: String? = null,
            cardInfo: com.sunmi.tapro.taplink.demo.model.CardInfo? = null,
            receiptJson: String? = null
        ): Boolean {
            return instance?.updateTransactionWithAmounts(
                transactionRequestId, status, transactionId, authCode, errorCode, errorMessage,
                orderAmount, totalAmount, tipAmount, taxAmount, cashbackAmount,
                serviceFee, batchNo, batchCloseInfo, completeTime, cardInfo,
                receiptJson = receiptJson
            ) ?: false
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun deleteTransaction(transactionRequestId: String): Boolean {
            return instance?.deleteTransaction(transactionRequestId) ?: false
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getTransactionByRequestId(transactionRequestId: String): Transaction? {
            return instance?.getTransactionByRequestId(transactionRequestId)
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getTransactionById(transactionId: String): Transaction? {
            return instance?.getTransactionById(transactionId)
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getTransactionsByOrderId(referenceOrderId: String): List<Transaction> {
            return instance?.getTransactionsByOrderId(referenceOrderId) ?: emptyList()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getTransactionsByType(type: TransactionType): List<Transaction> {
            return instance?.getTransactionsByType(type) ?: emptyList()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getTransactionsByStatus(status: TransactionStatus): List<Transaction> {
            return instance?.getTransactionsByStatus(status) ?: emptyList()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getAllTransactions(): List<Transaction> {
            return instance?.getAllTransactions() ?: emptyList()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getSuccessfulTransactions(): List<Transaction> {
            return instance?.getSuccessfulTransactions() ?: emptyList()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getFailedTransactions(): List<Transaction> {
            return instance?.getFailedTransactions() ?: emptyList()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun getTransactionCount(): Int {
            return instance?.getTransactionCount() ?: 0
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun clearAllTransactions() {
            instance?.clearAllTransactions()
        }
        
        @Deprecated("Use getInstance(context) instead", ReplaceWith("getInstance(context)"))
        fun isTransactionRequestIdExists(transactionRequestId: String): Boolean {
            return instance?.isTransactionRequestIdExists(transactionRequestId) ?: false
        }
    }
    
    private val sharedPreferences: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    private val objectMapper get() = DependencyProvider.objectMapper
    
    /**
     * Transaction records list (in-memory cache)
     * Using MutableList to store, sorted in reverse chronological order (newest first)
     */
    private val transactions = mutableListOf<Transaction>()
    
    /**
     * StateFlow for reactive transaction updates
     */
    private val _transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    val transactionsFlow: StateFlow<List<Transaction>> = _transactionsFlow.asStateFlow()
    
    /**
     * Order items by referenceOrderId (for POS order content display)
     */
    private val orderItemsByOrderId = mutableMapOf<String, List<OrderItem>>()

    init {
        loadTransactions()
        loadOrderItems()
    }

    /**
     * Load order items map from SharedPreferences
     */
    private fun loadOrderItems() {
        try {
            val json = sharedPreferences.getString(KEY_ORDER_ITEMS, null)
            if (json != null) {
                val typeRef = object : TypeReference<Map<String, List<OrderItem>>>() {}
                val loaded: Map<String, List<OrderItem>> = objectMapper.readValue(json, typeRef)
                orderItemsByOrderId.clear()
                orderItemsByOrderId.putAll(loaded)
            }
        } catch (e: Exception) {
            android.util.Log.e("TransactionRepository", "Failed to load order items", e)
        }
    }

    /**
     * Save order items map to SharedPreferences
     */
    private fun saveOrderItemsMap() {
        try {
            val json = objectMapper.writeValueAsString(orderItemsByOrderId)
            sharedPreferences.edit().putString(KEY_ORDER_ITEMS, json).apply()
        } catch (e: Exception) {
            android.util.Log.e("TransactionRepository", "Failed to save order items", e)
        }
    }
    
    /**
     * Save transactions to SharedPreferences
     */
    private fun saveTransactions() {
        try {
            val json = objectMapper.writeValueAsString(transactions)
            sharedPreferences.edit().putString(KEY_TRANSACTIONS, json).apply()
            _transactionsFlow.value = transactions.toList()
        } catch (e: Exception) {
            // Log error but don't crash
            android.util.Log.e("TransactionRepository", "Failed to save transactions", e)
        }
    }
    
    /**
     * Load transactions from SharedPreferences
     */
    private fun loadTransactions() {
        try {
            val json = sharedPreferences.getString(KEY_TRANSACTIONS, null)
            if (json != null) {
                val typeRef = object : TypeReference<List<Transaction>>() {}
                val loadedTransactions: List<Transaction> = objectMapper.readValue(json, typeRef)
                transactions.clear()
                transactions.addAll(loadedTransactions)
                _transactionsFlow.value = transactions.toList()
            }
        } catch (e: Exception) {
            // Log error but don't crash, start with empty list
            android.util.Log.e("TransactionRepository", "Failed to load transactions", e)
            transactions.clear()
            _transactionsFlow.value = emptyList()
        }
    }
    
    /**
     * Add transaction record
     * 
     * @param transaction Transaction record to add
     * @return Returns true if added successfully, false if transactionRequestId already exists
     */
    @Synchronized
    fun addTransaction(transaction: Transaction): Boolean {
        // Check if transactionRequestId already exists
        if (transactions.any { it.transactionRequestId == transaction.transactionRequestId }) {
            return false
        }
        
        // Add to the beginning of the list (maintain reverse chronological order)
        val mode = transaction.connectionMode
            ?: (DependencyProvider.connectionManager.connectionState.value as? ConnectionState.Connected)?.mode
        val cloud = if (mode == ConnectionMode.CLOUD) DependencyProvider.cloudPaymentService else null
        transactions.add(0, transaction.copy(
            connectionMode = mode,
            cloudAppId = transaction.cloudAppId ?: cloud?.getAppId(),
            cloudMerchantId = transaction.cloudMerchantId ?: cloud?.getMerchantId()
        ))
        saveTransactions()
        return true
    }

    @Synchronized
    fun syncCloudTransactions(records: List<CloudOrderSummary>, appId: String, merchantId: String) {
        val merged = mergeCloudTransactions(transactions, records, appId, merchantId)
        transactions.clear()
        transactions.addAll(merged)
        saveTransactions()
    }
    
    /**
     * Update transaction record
     * 
     * @param transactionRequestId Transaction request ID to update
     * @param updater Update function that receives the old transaction and returns the new one
     * @return Returns true if update successful, false if record not found
     */
    @Synchronized
    fun updateTransaction(
        transactionRequestId: String,
        updater: (Transaction) -> Transaction
    ): Boolean {
        val index = transactions.indexOfFirst { it.transactionRequestId == transactionRequestId }
        if (index == -1) {
            return false
        }
        
        val oldTransaction = transactions[index]
        val newTransaction = updater(oldTransaction)
        transactions[index] = newTransaction
        FollowUpPropagation.apply(transactions, oldTransaction, newTransaction)
        saveTransactions()
        return true
    }

    /**
     * Update transaction status
     * 
     * @param transactionRequestId Transaction request ID
     * @param status New status
     * @param transactionId Nexus transaction serial number (optional)
     * @param authCode Authorization code (optional)
     * @param errorCode Error code (optional)
     * @param errorMessage Error message (optional)
     * @return Returns true if update successful, false if record not found
     */
    @Synchronized
    fun updateTransactionStatus(
        transactionRequestId: String,
        status: TransactionStatus,
        transactionId: String? = null,
        authCode: String? = null,
        errorCode: String? = null,
        errorMessage: String? = null
    ): Boolean {
        // The request may have reached the terminal: keep the record PROCESSING and confirm the
        // real outcome automatically instead of declaring failure.
        val current = getTransactionByRequestId(transactionRequestId)
        val unknownOutcome = status == TransactionStatus.FAILED &&
            errorCode in TransactionRecovery.UNKNOWN_OUTCOME_CODES &&
            current != null && current.type != TransactionType.QUERY &&
            current.status in setOf(TransactionStatus.PENDING, TransactionStatus.PROCESSING)
        val updated = updateTransaction(transactionRequestId) { transaction ->
            transaction.copy(
                status = if (unknownOutcome) TransactionStatus.PROCESSING else status,
                transactionId = transactionId ?: transaction.transactionId,
                authCode = authCode ?: transaction.authCode,
                errorCode = errorCode ?: transaction.errorCode,
                errorMessage = if (unknownOutcome) {
                    "Confirming outcome with the terminal: ${errorMessage ?: errorCode}"
                } else {
                    errorMessage ?: transaction.errorMessage
                }
            )
        }
        if (updated && unknownOutcome) TransactionRecovery.start(this, transactionRequestId)
        return updated
    }
    
    /**
     * Update transaction progress information
     * 
     * @param transactionRequestId Transaction request ID
     * @param progressStatus Progress status from onProgress callback
     * @param progressMessage Progress message from onProgress callback
     * @return Returns true if update successful, false if record not found
     */
    @Synchronized
    fun updateTransactionProgress(
        transactionRequestId: String,
        progressStatus: String,
        progressMessage: String,
        headlessProgressEvent: HeadlessProgressEvent? = null
    ): Boolean {
        return updateTransaction(transactionRequestId) { transaction ->
            // Preserve the structured Headless payload when available so crash
            // recovery and UI gating can reason about the exact engine state.
            val withProgress = transaction.copy(
                progressStatus = progressStatus,
                progressMessage = progressMessage,
                headlessProgressEvent = headlessProgressEvent
            )

            // Headless: when Tapro removes the surcharge from a debit-card transaction
            // it pushes the updated amount via this intermediate event. Refresh the
            // locally displayed amount so the progress/detail screens stay in sync.
            // The event amount is in the smallest currency unit (cents); convert to the
            // dollar unit used internally by the demo (mirrors lib_service toDollars).
            if (headlessProgressEvent?.isSurchargeRemoved == true) {
                val newTotalDollars = headlessProgressEvent.surchargeRemovedTotalAmountCents
                    ?.movePointLeft(CENTS_DECIMAL_PLACES)
                if (newTotalDollars != null) {
                    android.util.Log.i(
                        TAG,
                        "Surcharge removed: refresh amount, txnReqId=$transactionRequestId, " +
                            "newTotal=$newTotalDollars (was total=${transaction.totalAmount}, " +
                            "surcharge=${transaction.surchargeAmount})"
                    )
                    withProgress.copy(
                        surchargeAmount = BigDecimal.ZERO,
                        totalAmount = newTotalDollars
                    )
                } else {
                    android.util.Log.w(
                        TAG,
                        "Surcharge removed event missing/invalid totalAmount, txnReqId=$transactionRequestId, " +
                            "data=${headlessProgressEvent.data}"
                    )
                    withProgress
                }
            } else {
                withProgress
            }
        }
    }
    
    /**
     * Update transaction with complete amount information from SDK result
     * 
     * @param transactionRequestId Transaction request ID
     * @param status Transaction status
     * @param transactionId Nexus transaction serial number (optional)
     * @param authCode Authorization code (optional)
     * @param errorCode Error code (optional)
     * @param errorMessage Error message (optional)
     * @param orderAmount Order base amount from SDK (optional)
     * @param totalAmount Total transaction amount from SDK (optional)
     * @param tipAmount Tip amount from SDK (optional)
     * @param cashbackAmount Cashback amount from SDK (optional)
     * @param batchNo Batch number (optional, for BATCH_CLOSE)
     * @param batchCloseInfo Batch close information (optional, for BATCH_CLOSE)
     * @return Returns true if update successful, false if record not found
     */
    @Synchronized
    fun updateTransactionWithAmounts(
        transactionRequestId: String,
        status: TransactionStatus,
        transactionId: String? = null,
        authCode: String? = null,
        errorCode: String? = null,
        errorMessage: String? = null,
        orderAmount: BigDecimal? = null,
        totalAmount: BigDecimal? = null,
        tipAmount: BigDecimal? = null,
        taxAmount: BigDecimal? = null,
        cashbackAmount: BigDecimal? = null,
        serviceFee: BigDecimal? = null,
        batchNo: Int? = null,
        batchCloseInfo: BatchCloseInfo? = null,
        completeTime: String? = null,
        cardInfo: com.sunmi.tapro.taplink.demo.model.CardInfo? = null,
        transactionBatchStatus: String? = null,
        relatedTransactionStatus: String? = null,
        receiptJson: String? = null,
        offlineApproved: Boolean? = null,
        safStatus: com.sunmi.tapro.taplink.demo.service.SafStatusOption? = null,
        safDetail: String? = null
    ): Boolean {
        return updateTransaction(transactionRequestId) { transaction ->
            val hasSafOutcome = (transaction.offlineApproved || transaction.safStatus != null) &&
                transaction.status in setOf(TransactionStatus.SUCCESS, TransactionStatus.FAILED)
            if (hasSafOutcome && status in setOf(TransactionStatus.LOCALLY_ACCEPTED, TransactionStatus.PROCESSING)) {
                return@updateTransaction transaction
            }
            // A confirmed local SAF void is a successful VOID operation, not a failed one.
            val resolvedStatus = if (transaction.type == TransactionType.VOID &&
                safStatus == com.sunmi.tapro.taplink.demo.service.SafStatusOption.VOIDED
            ) TransactionStatus.SUCCESS else status
            transaction.copy(
                status = resolvedStatus,
                transactionId = transactionId ?: transaction.transactionId,
                authCode = authCode ?: transaction.authCode,
                errorCode = errorCode ?: transaction.errorCode,
                errorMessage = errorMessage ?: transaction.errorMessage,
                // For BatchClose transactions, keep original amount if SDK doesn't return amount info
                amount = if (orderAmount != null) orderAmount else transaction.amount,
                totalAmount = if (totalAmount != null) totalAmount else transaction.totalAmount,
                tipAmount = if (tipAmount != null) tipAmount else transaction.tipAmount,
                taxAmount = if (taxAmount != null) taxAmount else transaction.taxAmount,
                cashbackAmount = if (cashbackAmount != null) cashbackAmount else transaction.cashbackAmount,
                serviceFee = if (serviceFee != null) serviceFee else transaction.serviceFee,
                batchNo = batchNo ?: transaction.batchNo,
                batchCloseInfo = batchCloseInfo ?: transaction.batchCloseInfo,
                completeTime = completeTime ?: transaction.completeTime,
                cardInfo = cardInfo ?: transaction.cardInfo,
                transactionBatchStatus = transactionBatchStatus ?: transaction.transactionBatchStatus,
                relatedTransactionStatus = relatedTransactionStatus ?: transaction.relatedTransactionStatus,
                receiptJson = receiptJson ?: transaction.receiptJson,
                offlineApproved = offlineApproved ?: transaction.offlineApproved,
                safStatus = safStatus ?: transaction.safStatus,
                safDetail = safDetail ?: transaction.safDetail
            )
        }
    }
    
    /** Apply a confirmed upload result even when the asynchronous notification was missed. */
    fun applySafFinalResult(result: SafUploadSummary): Boolean {
        if (!result.isFinal) return false
        val status = resolveSafResultStatus(result) ?: return false
        return updateTransactionWithAmounts(
            transactionRequestId = result.transactionRequestId,
            status = status,
            transactionId = result.transactionId,
            authCode = result.authCode,
            errorCode = result.transactionResultCode,
            errorMessage = result.transactionResultMsg,
            orderAmount = (result.baseAmount ?: result.amount)?.movePointLeft(CENTS_DECIMAL_PLACES),
            totalAmount = result.totalAmount?.movePointLeft(CENTS_DECIMAL_PLACES),
            tipAmount = result.tipAmount?.movePointLeft(CENTS_DECIMAL_PLACES),
            batchNo = result.batchNo,
            completeTime = result.completeTime,
            offlineApproved = result.offlineApproved,
            safStatus = result.safStatus,
            safDetail = result.transactionResultMsg,
        )
    }

    /**
     * Delete transaction record
     * 
     * @param transactionRequestId Transaction request ID to delete
     * @return Returns true if deletion successful, false if record not found
     */
    @Synchronized
    fun deleteTransaction(transactionRequestId: String): Boolean {
        val index = transactions.indexOfFirst { it.transactionRequestId == transactionRequestId }
        if (index == -1) {
            return false
        }
        
        transactions.removeAt(index)
        saveTransactions()
        return true
    }
    
    /**
     * Query transaction by transaction request ID
     * 
     * @param transactionRequestId Transaction request ID to query
     * @return Found transaction record, or null if not found
     */
    @Synchronized
    fun getTransactionByRequestId(transactionRequestId: String): Transaction? {
        return transactions.find { it.transactionRequestId == transactionRequestId }
    }
    
    /**
     * Query transaction by Nexus transaction ID
     * 
     * @param transactionId Nexus transaction serial number
     * @return Found transaction record, or null if not found
     */
    @Synchronized
    fun getTransactionById(transactionId: String): Transaction? {
        return transactions.find { it.transactionId == transactionId }
    }
    
    /**
     * Query all transactions by order number
     * 
     * @param referenceOrderId Reference order ID
     * @return All transaction records for the order (reverse chronological order)
     */
    @Synchronized
    fun getTransactionsByOrderId(referenceOrderId: String): List<Transaction> {
        return transactions.filter { it.referenceOrderId == referenceOrderId }
    }
    
    /**
     * Query transactions by type
     * 
     * @param type Transaction type
     * @return All transactions of the type (reverse chronological order)
     */
    @Synchronized
    fun getTransactionsByType(type: TransactionType): List<Transaction> {
        return transactions.filter { it.type == type }
    }
    
    /**
     * Query transactions by status
     * 
     * @param status Transaction status
     * @return All transactions with the status (reverse chronological order)
     */
    @Synchronized
    fun getTransactionsByStatus(status: TransactionStatus): List<Transaction> {
        return transactions.filter { it.status == status }
    }
    
    /**
     * Get all transaction records
     * 
     * @return All transaction records (reverse chronological order)
     */
    @Synchronized
    fun getAllTransactions(): List<Transaction> {
        return transactions.toList()
    }
    
    /**
     * Get successful transaction records
     * 
     * @return All successful transaction records (reverse chronological order)
     */
    @Synchronized
    fun getSuccessfulTransactions(): List<Transaction> {
        return transactions.filter { it.status == TransactionStatus.SUCCESS }
    }
    
    /**
     * Get failed transaction records
     * 
     * @return All failed transaction records (reverse chronological order)
     */
    @Synchronized
    fun getFailedTransactions(): List<Transaction> {
        return transactions.filter { it.status == TransactionStatus.FAILED }
    }
    
    /**
     * Get transaction count
     * 
     * @return Total number of transaction records
     */
    @Synchronized
    fun getTransactionCount(): Int {
        return transactions.size
    }
    
    /**
     * Get 1-based sequential order number within its batch (resets after each batch close).
     */
    @Synchronized
    fun getOrderNumber(referenceOrderIdOrRequestId: String): Int {
        val batchCloseTimestamps = transactions
            .filter { it.type == TransactionType.BATCH_CLOSE && it.isSuccess() }
            .map { it.timestamp }
            .sorted()

        val grouped = transactions.groupBy { it.referenceOrderId ?: it.transactionRequestId }
        val targetTxs = grouped[referenceOrderIdOrRequestId] ?: return 1
        val targetFirstTime = targetTxs.minOf { it.timestamp }
        val targetBatchIndex = batchCloseTimestamps.count { targetFirstTime > it }

        val sameBatchOrders = grouped.entries
            .filter { (_, txs) ->
                val firstTime = txs.minOf { it.timestamp }
                batchCloseTimestamps.count { firstTime > it } == targetBatchIndex
            }
            .sortedBy { (_, txs) -> txs.minOf { it.timestamp } }

        val index = sameBatchOrders.indexOfFirst { it.key == referenceOrderIdOrRequestId }
        return if (index >= 0) index + 1 else 1
    }

    /**
     * Clear all transaction records
     */
    @Synchronized
    fun clearAllTransactions() {
        transactions.clear()
        saveTransactions()
    }
    
    /**
     * Check if transaction request ID exists (for idempotency check)
     * 
     * @param transactionRequestId Transaction request ID
     * @return True if exists, false otherwise
     */
    @Synchronized
    fun isTransactionRequestIdExists(transactionRequestId: String): Boolean {
        return transactions.any { it.transactionRequestId == transactionRequestId }
    }

    /**
     * Save order items for a given order (POS: persist what was ordered for receipt/detail)
     *
     * @param referenceOrderId Order ID (same as transaction.referenceOrderId)
     * @param items List of order items (product + quantity)
     */
    @Synchronized
    fun saveOrderItems(referenceOrderId: String, items: List<OrderItem>) {
        if (items.isEmpty()) return
        orderItemsByOrderId[referenceOrderId] = items
        saveOrderItemsMap()
    }

    /**
     * Get order items for a given order (for order detail screen)
     *
     * @param referenceOrderId Order ID
     * @return List of order items, or null if not found
     */
    @Synchronized
    fun getOrderItems(referenceOrderId: String): List<OrderItem>? {
        return orderItemsByOrderId[referenceOrderId]
    }
}
