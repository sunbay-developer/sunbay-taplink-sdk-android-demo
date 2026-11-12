package com.sunmi.tapro.taplink.demo.ui.screens.list

import com.sunmi.tapro.taplink.demo.ui.screens.list.components.FilterType
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import com.sunmi.tapro.taplink.sdk.model.common.PaymentCategory

/**
 * Sealed class representing all possible user intents/actions on the Transaction List Screen
 * Following MVI pattern for unidirectional data flow
 */
sealed class TransactionListIntent {
    /**
     * Load transaction list
     */
    object LoadTransactions : TransactionListIntent()
    
    /**
     * Refresh transaction list
     */
    object RefreshTransactions : TransactionListIntent()
    
    /**
     * Select filter for transaction list
     */
    data class SelectFilter(val filter: FilterType) : TransactionListIntent()
    data class SelectMode(val mode: com.sunmi.tapro.taplink.demo.model.ConnectionMode?, val unknownOnly: Boolean = false) : TransactionListIntent()
    data class SelectCloudBatch(val batchNo: String?) : TransactionListIntent()
    
    /**
     * Navigate to transaction detail screen
     */
    data class NavigateToDetail(val transactionId: String) : TransactionListIntent()
    
    /**
     * Navigate back to main screen
     */
    object NavigateBack : TransactionListIntent()
    
    /**
     * Query transaction by request ID and/or transaction ID
     */
    data class QueryTransaction(
        val transactionId: String,
        val requestId: String
    ) : TransactionListIntent()
    
    /**
     * Show query transaction dialog
     */
    object ShowQueryDialog : TransactionListIntent()
    
    /**
     * Hide query transaction dialog
     */
    object HideQueryDialog : TransactionListIntent()

    /**
     * Dismiss full-detail query result dialog
     */
    object DismissQueryResultDialog : TransactionListIntent()
    
    /**
     * Perform batch close operation
     */
    data class BatchClose(val printReceipt: PrintReceipt) : TransactionListIntent()
    
    /**
     * Show batch close confirmation dialog
     */
    object ShowBatchCloseDialog : TransactionListIntent()
    
    /**
     * Hide batch close confirmation dialog
     */
    object HideBatchCloseDialog : TransactionListIntent()

    /**
     * Dismiss the batch close result dialog (shown after settlement finishes)
     */
    object DismissBatchCloseResult : TransactionListIntent()

    /**
     * Confirm uploading SAF Pending transactions before retrying batch close.
     */
    object ConfirmBatchCloseSafUpload : TransactionListIntent()

    /**
     * Cancel the SAF Pending upload and stop the current batch close.
     */
    object CancelBatchCloseSafUpload : TransactionListIntent()
    
    /**
     * Perform standalone refund operation
     */
    data class StandaloneRefund(
        val amount: String,
        val paymentCategory: PaymentCategory,
        val cardNetworkType: String?
    ) : TransactionListIntent()
    
    /**
     * Show standalone refund dialog
     */
    object ShowStandaloneRefundDialog : TransactionListIntent()
    
    /**
     * Hide standalone refund dialog
     */
    object HideStandaloneRefundDialog : TransactionListIntent()
    
    /**
     * Clear all transactions
     */
    object ClearAllTransactions : TransactionListIntent()
    
    /**
     * Show clear all transactions confirmation dialog
     */
    object ShowClearAllDialog : TransactionListIntent()
    
    /**
     * Hide clear all transactions confirmation dialog
     */
    object HideClearAllDialog : TransactionListIntent()
    
    /**
     * Dismiss error message
     */
    object DismissMessage : TransactionListIntent()
    
    /**
     * Clear navigation event after handling
     */
    object ClearNavigationEvent : TransactionListIntent()
}
