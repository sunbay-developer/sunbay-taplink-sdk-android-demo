package com.sunmi.tapro.taplink.demo.ui.screens.main

import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.model.OrderItem
import com.sunmi.tapro.taplink.demo.model.Product
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceDecision
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceInfo
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import java.math.BigDecimal

/**
 * Main Screen State
 * 
 * Immutable data class representing the complete UI state of the Main Screen.
 * Following MVI pattern for predictable state management.
 * 
 * All state changes create a new instance (copy) to ensure immutability.
 */
data class MainState(
    // Product catalog
    val products: List<Product> = emptyList(),
    
    // Current order
    val orderItems: List<OrderItem> = emptyList(),
    
    // Amount calculations
    val totalAmount: BigDecimal = BigDecimal.ZERO,
    // Displayed additional amounts (includes auto-injected tax when tax config is enabled)
    val additionalAmounts: Map<String, BigDecimal> = emptyMap(),
    // Manual additional amounts set by the user via the dialog (source of truth, no auto-tax)
    val manualAdditionalAmounts: Map<String, BigDecimal> = emptyMap(),
    
    // Connection status
    val connectionStatus: ConnectionState = ConnectionState.Disconnected,
    val connectedTerminals: List<DemoTerminal> = emptyList(),
    val selectedTerminalSn: String? = null,
    
    // Payment option selection (Card-Sale, Card-Auth, EBT-SNAP, etc.)
    val selectedPaymentOption: PaymentOption = PaymentOption.CARD_SALE,
    val selectedSafMode: SafModeOption = SafModeOption.DEFAULT,
    val safOfflineModeEnabled: Boolean? = null,
    
    // UI control flags
    val canProcessPayment: Boolean = true,
    val showAdditionalAmountsDialog: Boolean = false,
    val showAddProductDialog: Boolean = false,
    val isEditingSubtotal: Boolean = false,
    val isLoading: Boolean = false,
    val isInitiatingPayment: Boolean = false,
    val isAwaitingSecondaryTipSelection: Boolean = false,
    val secondaryDisplayAdEnabled: Boolean = false,
    /** Incremented on each ON_RESUME to force the secondary-display LaunchedEffect to re-run. */
    val secondaryDisplayRefreshTick: Int = 0,
    
    // Message display (errors, warnings, info, success)
    val message: Message? = null,
    val offlineAcceptancePrompt: OfflineAcceptancePrompt? = null,
    /** Sale surcharge rate mode is on; the Additional Amounts dialog disables surcharge entry. */
    val surchargeRateMode: Boolean = false,
    
    // Navigation events (one-time events)
    val navigationEvent: NavigationEvent? = null
) {
    /**
     * Check if order has items
     */
    fun hasItems(): Boolean = orderItems.isNotEmpty()
    
    /**
     * Check if order has additional amounts
     */
    fun hasAdditionalAmounts(): Boolean = additionalAmounts.isNotEmpty()
    
    /**
     * Check if connected
     */
    fun isConnected(): Boolean = connectionStatus is ConnectionState.Connected
    
    /**
     * Get total item count
     */
    fun getTotalItemCount(): Int = orderItems.sumOf { it.quantity }
    
    /**
     * Get items subtotal (without additional amounts)
     */
    fun getItemsSubtotal(): BigDecimal {
        return orderItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.calculateSubtotal()) }
    }

    /**
     * Whether the 3 SAF configuration options should be shown on the MainScreen checkout area.
     */
    fun isSafSelectorVisible(landscapeCheckout: Boolean = false): Boolean =
        safOfflineModeEnabled == true &&
            (landscapeCheckout || selectedPaymentOption.transactionType == PaymentOption.TransactionType.SALE)

    /**
     * Effective SAF mode to send for SALE transactions.
     */
    fun effectiveSafMode(): SafModeOption =
        if (safOfflineModeEnabled == true) selectedSafMode else SafModeOption.DEFAULT

    data class OfflineAcceptancePrompt(
        val info: OfflineAcceptanceInfo,
        val decision: OfflineAcceptanceDecision
    )
}
