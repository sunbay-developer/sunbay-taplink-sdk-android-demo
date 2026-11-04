package com.sunmi.tapro.taplink.saf.ui.screens.saf

import com.sunmi.tapro.taplink.demo.service.SafConfig
import com.sunmi.tapro.taplink.demo.service.SafPendingPage
import com.sunmi.tapro.taplink.demo.service.SafTransactionsPage
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadTask
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.TerminalOnlineStatusInfo
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord

enum class SafOperation {
    SAVE_CONFIG,
    SET_UPLOAD_MODE,
    QUERY_TRANSACTIONS,
    UPLOAD_TRANSACTION,
    VOID_PENDING,
    START_UPLOAD_ALL,
    QUERY_UPLOAD_TASK,
    BATCH_CLOSE,
}

data class SafState(
    val offlineModeEnabled: Boolean = false,
    val showEnableAuthorizationDialog: Boolean = false,
    val terminalOnlineStatus: TerminalOnlineStatusInfo? = null,
    val safConfig: SafConfig? = null,
    val uploadMode: SafUploadModeOption = SafUploadModeOption.AUTO,
    val pendingPage: SafPendingPage? = null,
    val pendingPageNo: Int = 1,
    val transactionsPage: SafTransactionsPage? = null,
    val selectedStatuses: Set<SafStatusOption> = emptySet(),
    val uploadTask: SafUploadTask? = null,
    val lastUpload: SafUploadSummary? = null,
    val restaurantOrders: Map<String, RestaurantOrderRecord> = emptyMap(),
    val isLoading: Boolean = false,
    val activeOperation: SafOperation? = null,
    val isRegistered: Boolean = false,
    val message: Message? = null
)
