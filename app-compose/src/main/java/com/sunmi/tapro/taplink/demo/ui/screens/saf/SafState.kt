package com.sunmi.tapro.taplink.demo.ui.screens.saf

import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.service.SafConfig
import com.sunmi.tapro.taplink.demo.service.SafPendingPage
import com.sunmi.tapro.taplink.demo.service.SafResultListener
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.service.SafTransactionsPage
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.service.SafUploadTask
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.TerminalOnlineStatusInfo

enum class SafHistoryRange {
    ALL_TIME,
    LAST_24_HOURS,
    LAST_7_DAYS,
}

data class SafState(
    val offlineModeEnabled: Boolean = false,
    val selectedSaleMode: SafModeOption = SafModeOption.DEFAULT,
    val terminalOnlineStatus: TerminalOnlineStatusInfo? = null,
    val safConfig: SafConfig? = null,
    val uploadMode: SafUploadModeOption = SafUploadModeOption.AUTO,
    val pendingPage: SafPendingPage? = null,
    val transactionsPage: SafTransactionsPage? = null,
    val selectedStatuses: Set<SafStatusOption> = emptySet(),
    val historyRange: SafHistoryRange = SafHistoryRange.ALL_TIME,
    val pendingPageNo: Int = 1,
    val historyPageNo: Int = 1,
    val uploadTask: SafUploadTask? = null,
    val lastUpload: SafUploadSummary? = null,
    val isLoading: Boolean = false,
    val isSavingConfig: Boolean = false,
    val isUploading: Boolean = false,
    val isVoiding: Boolean = false,
    val isRefreshingTask: Boolean = false,
    val isAutoPollingTask: Boolean = false,
    val message: Message? = null
)
