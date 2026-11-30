package com.sunmi.tapro.taplink.demo.model

import java.math.BigDecimal

/**
 * Order Group
 * 
 * Groups multiple transactions by the same order ID (referenceOrderId).
 * Represents a complete order that may contain multiple transaction types
 * (e.g., SALE, REFUND, VOID, TIP_ADJUST, etc.)
 * 
 * @property orderId The reference order ID that groups transactions together
 * @property transactions List of all transactions for this order (sorted by timestamp descending)
 * @property primaryTransaction The primary transaction (usually SALE or AUTH), used for display
 * @property totalAmount The net total amount for all transactions in this order
 * @property latestTimestamp The timestamp of the most recent transaction
 */
data class OrderGroup(
    val orderId: String,
    val transactions: List<Transaction>,
    val primaryTransaction: Transaction,
    val totalAmount: BigDecimal,
    val latestTimestamp: Long,
    val orderNumber: Int = 1
) {
    /**
     * Get order number for display (short format)
     * Starts from 1 and increments sequentially.
     */
    fun getOrderNumber(): String {
        return orderNumber.toString()
    }
    
    /**
     * Check if order has any successful transactions
     */
    fun hasSuccessfulTransaction(): Boolean {
        return transactions.any { it.isSuccess() }
    }
    
    /**
     * Check if order has any failed transactions
     */
    fun hasFailedTransaction(): Boolean {
        return transactions.any { it.isFailed() }
    }
    
    /** True when every non-VOID transaction in the order has been voided. */
    fun isVoided(): Boolean {
        val originals = transactions.filter { it.type != TransactionType.VOID }
        return originals.isNotEmpty() && originals.all { it.isVoided() }
    }

    /**
     * Get overall order status based on transactions.
     *
     * Logic:
     * - Any PROCESSING → PROCESSING
     * - Any PENDING → PENDING
     * - Check the latest transaction in the series:
     *   - If the latest is FAILED and no SUCCESS after it → FAILED
     *   - If there is any SUCCESS after a FAILED → SUCCESS
     * - Any SUCCESS → SUCCESS
     * - Fallback → status of the most recent transaction
     */
    fun getOrderStatus(): TransactionStatus {
        return when {
            transactions.any { it.status == TransactionStatus.PROCESSING } -> TransactionStatus.PROCESSING
            transactions.any { it.status == TransactionStatus.PENDING } -> TransactionStatus.PENDING
            else -> {
                // Transactions are sorted by timestamp descending (newest first).
                // Only mark as FAILED when the most recent transaction in the series is FAILED
                // and there is no successful transaction after (newer than) the last failure.
                val sorted = transactions.sortedByDescending { it.timestamp }
                val latestFailedIndex = sorted.indexOfFirst { it.status == TransactionStatus.FAILED }
                val latestSettledIndex = sorted.indexOfFirst { it.isSettledOrAccepted() }

                when {
                    // No failures at all, but has settled/accepted transaction
                    latestFailedIndex == -1 && latestSettledIndex != -1 -> sorted[latestSettledIndex].status
                    // Has failure, and the latest settled/accepted is newer than the latest failure
                    latestFailedIndex != -1 && latestSettledIndex != -1 && latestSettledIndex < latestFailedIndex ->
                        sorted[latestSettledIndex].status
                    // Has failure, and no settled/accepted is newer than the latest failure → FAILED
                    latestFailedIndex != -1 && (latestSettledIndex == -1 || latestSettledIndex > latestFailedIndex) ->
                        TransactionStatus.FAILED
                    // Fallback
                    else -> sorted.firstOrNull()?.status ?: TransactionStatus.PENDING
                }
            }
        }
    }
    
    /**
     * Get transactions grouped by type for display
     */
    fun getTransactionsByType(): Map<TransactionType, List<Transaction>> {
        return transactions.groupBy { it.type }
    }
    
    /**
     * Check if order can be refunded
     */
    fun canRefund(): Boolean {
        return primaryTransaction.canRefund()
    }
    
    /**
     * Check if order can be voided
     */
    fun canVoid(): Boolean {
        return transactions.any { it.canVoid() }
    }
}

/**
 * Group transactions by order ID
 * 
 * @param transactions List of transactions to group
 * @return List of OrderGroup sorted by latest timestamp descending
 */
fun groupTransactionsByOrder(transactions: List<Transaction>): List<OrderGroup> {
    // Special handling for transactions without order ID (BATCH_CLOSE, standalone REFUND, etc.)
    // These are treated as individual orders
    
    val grouped = transactions.groupBy { transaction ->
        transaction.referenceOrderId ?: transaction.transactionRequestId
    }

    // Identify batch close timestamps so order IDs regenerate starting from 1 after each batch
    val batchCloseTimestamps = transactions
        .filter { it.type == TransactionType.BATCH_CLOSE && it.isSuccess() }
        .map { it.timestamp }
        .sorted()

    // Group orders into batches based on each order's earliest transaction creation time
    val ordersByBatch = grouped.entries.groupBy { (_, txs) ->
        val firstTime = txs.minOf { it.timestamp }
        batchCloseTimestamps.count { firstTime > it }
    }

    val orderNumberMap = mutableMapOf<String, Int>()
    ordersByBatch.values.forEach { batchGroupEntries ->
        // Sort orders in each batch chronologically starting from 1
        val sortedInBatch = batchGroupEntries.sortedBy { (_, txs) -> txs.minOf { it.timestamp } }
        sortedInBatch.forEachIndexed { index, entry ->
            orderNumberMap[entry.key] = index + 1
        }
    }
    
    return grouped.map { (orderId, orderTransactions) ->
        val orderNumber = orderNumberMap[orderId] ?: 1
        // Sort transactions by timestamp descending (newest first)
        val sortedTransactions = orderTransactions.sortedByDescending { it.timestamp }
        
        // Find primary transaction: use the most recent settled/accepted transaction
        // If all failed, fall back to the most recent transaction
        val primaryTransaction = sortedTransactions.firstOrNull { it.isSettledOrAccepted() }
            ?: sortedTransactions.first()
        
        // Determine order amount display logic:
        // 1. If has POST_AUTH -> show POST_AUTH amount (+ any uncaptured/split payments)
        // 2. Else if has AUTH -> show AUTH amount (+ INCREMENT_AUTH + any split SALE/FORCED_AUTH)
        // 3. Else if has SALE/FORCED_AUTH -> sum all settled split payments
        // 4. Other types fall back to primary transaction
        
        val postAuthTxs = sortedTransactions.filter {
            it.type == TransactionType.POST_AUTH && it.isSettledOrAccepted()
        }
        val authTxs = sortedTransactions.filter {
            it.type == TransactionType.AUTH && it.isSettledOrAccepted()
        }
        val saleTxs = sortedTransactions.filter {
            it.type == TransactionType.SALE && it.isSettledOrAccepted()
        }
        val forcedAuthTxs = sortedTransactions.filter {
            it.type == TransactionType.FORCED_AUTH && it.isSettledOrAccepted()
        }
        val incrementAuthSum = sortedTransactions
            .filter { it.type == TransactionType.INCREMENT_AUTH && it.isSettledOrAccepted() }
            .sumOf { it.getDisplayAmount() }
        val splitPaymentsTotal = saleTxs.sumOf { it.getDisplayAmount() }
            .add(forcedAuthTxs.sumOf { it.getDisplayAmount() })
        
        val (adjustedPrimaryTransaction, totalAmount) = when {
            // Priority 1: POST_AUTH
            postAuthTxs.isNotEmpty() -> {
                val capturedReqIds = postAuthTxs.mapNotNull { it.originalTransactionRequestId }.toSet()
                val capturedTxIds = postAuthTxs.mapNotNull { it.originalTransactionId }.toSet()
                val uncapturedAuths = if (
                    capturedReqIds.isEmpty() &&
                    capturedTxIds.isEmpty() &&
                    postAuthTxs.size == 1 &&
                    authTxs.size == 1
                ) {
                    emptyList()
                } else {
                    authTxs.filter {
                        it.transactionRequestId !in capturedReqIds &&
                            (it.transactionId == null || it.transactionId !in capturedTxIds)
                    }
                }
                val postAuthTotal = postAuthTxs.sumOf { it.getDisplayAmount() }
                    .add(uncapturedAuths.sumOf { it.getDisplayAmount() })
                    .add(splitPaymentsTotal)
                postAuthTxs.first() to postAuthTotal
            }
            // Priority 2: AUTH (with INCREMENT_AUTH cumulative and any split payments)
            authTxs.isNotEmpty() -> {
                val authTotal = authTxs.sumOf { it.getDisplayAmount() }
                    .add(incrementAuthSum)
                    .add(splitPaymentsTotal)
                if (authTxs.size == 1 && splitPaymentsTotal == BigDecimal.ZERO && incrementAuthSum > BigDecimal.ZERO) {
                    val primaryAuth = authTxs.first()
                    val adjustedAuth = primaryAuth.copy(
                        totalAmount = (primaryAuth.totalAmount ?: primaryAuth.amount).add(incrementAuthSum)
                    )
                    adjustedAuth to adjustedAuth.getDisplayAmount()
                } else {
                    authTxs.first() to authTotal
                }
            }
            // Priority 3: SALE / FORCED_AUTH (supports single or multiple split payments)
            saleTxs.isNotEmpty() || forcedAuthTxs.isNotEmpty() -> {
                val primary = saleTxs.firstOrNull() ?: forcedAuthTxs.first()
                primary to splitPaymentsTotal
            }
            // Fallback: use primary transaction (latest settled/accepted or most recent)
            else -> {
                primaryTransaction to primaryTransaction.getDisplayAmount()
            }
        }
        
        // Use latest transaction timestamp
        val latestTimestamp = sortedTransactions.maxOf { it.timestamp }
        
        OrderGroup(
            orderId = orderId,
            transactions = sortedTransactions,
            primaryTransaction = adjustedPrimaryTransaction,
            totalAmount = totalAmount,
            latestTimestamp = latestTimestamp,
            orderNumber = orderNumber
        )
    }.sortedByDescending { it.latestTimestamp }
}

private fun Transaction.isSettledOrAccepted(): Boolean =
    isSuccess() || status == TransactionStatus.LOCALLY_ACCEPTED
