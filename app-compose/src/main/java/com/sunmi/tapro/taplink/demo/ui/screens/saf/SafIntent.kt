package com.sunmi.tapro.taplink.demo.ui.screens.saf

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafModeOption

sealed class SafIntent {
    data object Refresh : SafIntent()
    data class SetOfflineMode(val enabled: Boolean) : SafIntent()
    data class SelectSaleMode(val mode: SafModeOption) : SafIntent()
    data class SaveConfig(
        val singleTransactionLimit: String,
        val cumulativeAmountLimit: String,
        val cumulativeCountLimit: String
    ) : SafIntent()
    data class SetUploadMode(val modeName: String) : SafIntent()
    data class ToggleStatus(val status: SafStatusOption) : SafIntent()
    data class SetHistoryRange(val range: SafHistoryRange) : SafIntent()
    data object QueryTransactions : SafIntent()
    data object PreviousPendingPage : SafIntent()
    data object NextPendingPage : SafIntent()
    data object PreviousHistoryPage : SafIntent()
    data object NextHistoryPage : SafIntent()
    data class UploadOne(val transactionRequestId: String) : SafIntent()
    data class VoidPending(val transactionRequestId: String) : SafIntent()
    data class StartUploadAll(val operationId: String) : SafIntent()
    data class QueryTask(val uploadTaskId: String?, val operationId: String?) : SafIntent()
    data object DismissMessage : SafIntent()
}
