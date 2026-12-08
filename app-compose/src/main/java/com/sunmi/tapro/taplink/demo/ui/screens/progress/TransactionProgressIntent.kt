package com.sunmi.tapro.taplink.demo.ui.screens.progress

import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import java.math.BigDecimal

/**
 * Sealed class representing all possible user intents/actions on the Transaction Progress Screen
 * Following MVI pattern for unidirectional data flow
 */
sealed class TransactionProgressIntent {
    /**
     * Load and observe transaction by ID
     */
    data class LoadTransaction(val transactionId: String) : TransactionProgressIntent()
    
    /**
     * Retry failed transaction
     */
    object RetryTransaction : TransactionProgressIntent()
    
    /**
     * Abort/cancel an ongoing transaction
     */
    object AbortTransaction : TransactionProgressIntent()
    
    /**
     * Navigate back to main screen
     */
    object NavigateBack : TransactionProgressIntent()

    /**
     * Minimize ongoing transaction to the top bar and return to main screen
     */
    object MinimizeTransaction : TransactionProgressIntent()
    
    /**
     * Navigate to transaction detail screen
     */
    object NavigateToDetail : TransactionProgressIntent()
    
    /**
     * Dismiss error message
     */
    object DismissMessage : TransactionProgressIntent()
    
    /**
     * Clear navigation event after handling
     */
    object ClearNavigationEvent : TransactionProgressIntent()
    
    /**
     * Query transaction status from payment terminal
     */
    object QueryTransaction : TransactionProgressIntent()

    /**
     * Switch current Headless transaction to manual card entry.
     */
    object SwitchToManualEntry : TransactionProgressIntent()

    /** The progress screen is visible and can answer a Debit surcharge removal prompt. */
    data class SurchargeRemovalPresenter(val attached: Boolean) : TransactionProgressIntent()

    /** Answer the Debit surcharge removal prompt: remove the surcharge, or cancel the sale. */
    data class AnswerSurchargeRemoval(val removeSurcharge: Boolean) : TransactionProgressIntent()

    /**
     * Select payment option before starting SDK request.
     */
    data class SelectPaymentOption(val option: PaymentOption) : TransactionProgressIntent()

    /**
     * Select SAF routing mode before starting a SALE request.
     */
    data class SelectSafMode(val mode: SafModeOption) : TransactionProgressIntent()

    /**
     * Answer SAF offline acceptance confirmation prompt.
     */
    data class AnswerOfflineAcceptance(val accept: Boolean) : TransactionProgressIntent()

    /**
     * Start SDK payment request with selected option (single non-split payment only).
     */
    object StartSelectedPayment : TransactionProgressIntent()

    /**
     * Toggle split mode for partial payment.
     */
    object ToggleSplitMode : TransactionProgressIntent()

    /**
     * Update split line count (+/-).
     */
    data class UpdateSplitCount(val count: Int) : TransactionProgressIntent()

    /**
     * Update the payment option for a specific split line.
     */
    data class UpdateSplitLinePaymentOption(val index: Int, val option: PaymentOption) : TransactionProgressIntent()

    /**
     * Update the amount input for a specific split line.
     */
    data class UpdateSplitLineAmount(val index: Int, val input: String) : TransactionProgressIntent()

    /**
     * Start payment for a specific split line.
     */
    data class StartSplitLinePayment(val index: Int) : TransactionProgressIntent()

    /**
     * Cancel the current order from READY_TO_PAY state, abort SDK session,
     * and navigate back to main so the user can continue editing the order.
     */
    object CancelOrder : TransactionProgressIntent()

    object StartSecondaryMemberInput : TransactionProgressIntent()

    object CancelSecondaryMemberInput : TransactionProgressIntent()

    data class ApplySecondaryMemberInput(val memberInput: String) : TransactionProgressIntent()

    object StartSecondaryTipSelection : TransactionProgressIntent()

    object CancelSecondaryTipSelection : TransactionProgressIntent()

    data class ApplySecondaryTip(val tipAmount: BigDecimal) : TransactionProgressIntent()
}
