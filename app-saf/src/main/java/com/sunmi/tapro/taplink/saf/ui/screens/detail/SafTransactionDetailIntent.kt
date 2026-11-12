package com.sunmi.tapro.taplink.saf.ui.screens.detail

sealed class SafTransactionDetailIntent {
    data object Query : SafTransactionDetailIntent()
    data object Upload : SafTransactionDetailIntent()
    data object Void : SafTransactionDetailIntent()
    data class Refund(val amount: String) : SafTransactionDetailIntent()
    data object DismissMessage : SafTransactionDetailIntent()
    data object DismissQueryResultDialog : SafTransactionDetailIntent()
}
