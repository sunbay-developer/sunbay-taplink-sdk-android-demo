package com.sunmi.tapro.taplink.demo.ui.screens.main

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.model.*
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.ui.components.*
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryOrderLine
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryOrderState
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.ui.utils.rememberScreenConfig
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.AmountFormatter
import java.math.BigDecimal

/**
 * MainScreen - Primary screen for the Taplink POS application
 * Optimized for portrait orientation devices
 * 
 * Layout structure (top to bottom):
 * - Top bar with connection status, settings, and transaction list buttons
 * - Message card for errors and notifications (when present)
 * - Product grid (2 columns, scrollable) - takes most space
 * - Order summary (compact, scrollable items) - shows current order
 * - Payment buttons (fixed at bottom) - SALE, AUTH, FORCED_AUTH
 * 
 * Features:
 * - Product selection grid for building orders
 * - Compact order summary with item management
 * - Payment buttons (SALE, AUTH, FORCED_AUTH)
 * - Connection status indicator
 * - Error/message display with MessageCard
 * - Additional amounts dialog
 * - Navigation to settings and transaction list
 * 
 * Follows MVI architecture pattern with MainViewModel
 * 
 * @param viewModel MainViewModel instance for state management
 * @param onNavigateToTransactionList Callback to navigate to transaction list
 * @param onNavigateToSettings Callback to navigate to settings
 * @param onNavigateToProgress Callback to navigate to transaction progress screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(
        factory = MainViewModelFactory(
            LocalContext.current.applicationContext as android.app.Application
        )
    ),
    onNavigateToTransactionList: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSaf: () -> Unit,
    onNavigateToProgress: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val screenConfig = rememberScreenConfig()
    val secondaryDisplayManager = DependencyProvider.secondaryDisplayManager

    // Reload settings (including secondaryDisplayAdEnabled) when returning from Settings screen.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.handleIntent(MainIntent.ReloadSettings)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    /**
     * Ensure secondary presentation is dismissed when MainScreen leaves composition.
     */
    DisposableEffect(secondaryDisplayManager) {
        onDispose {
            secondaryDisplayManager.release()
        }
    }

    /**
     * Build a customer-facing order snapshot for the secondary display.
     *
     * When the order contains items, the secondary display shows the order list
     * (name, quantity, unit price, subtotal, and total) alongside the ad carousel.
     */
    val secondaryOrderState = remember(state.orderItems, state.totalAmount) {
        buildSecondaryOrderState(state)
    }

    /**
     * Idle behavior for secondary display:
     * - Secondary display ads not enabled: release display, do nothing.
     * - App idle on main screen: show idle content (order list + ads when order exists).
     * - During payment initiation: dismiss display content for TaPro to take over.
     * - During tip selection: keep current secondary tip presentation alive.
     */
    LaunchedEffect(
        state.secondaryDisplayAdEnabled,
        state.secondaryDisplayRefreshTick,
        state.isAwaitingSecondaryTipSelection,
        state.isInitiatingPayment,
        secondaryOrderState
    ) {
        if (!state.secondaryDisplayAdEnabled) {
            secondaryDisplayManager.onPaymentStarted()
        } else if (state.isInitiatingPayment) {
            secondaryDisplayManager.onPaymentStarted()
        } else if (!state.isAwaitingSecondaryTipSelection) {
            secondaryDisplayManager.showIdle(secondaryOrderState)
        }
    }

    /**
     * When the terminal becomes connected, refresh the idle content once more.
     *
     * This keeps the secondary screen in the expected idle state after the warm-up
     * request sent by the connection flow.
     */
    LaunchedEffect(state.connectionStatus) {
        if (state.secondaryDisplayAdEnabled &&
            state.connectionStatus is ConnectionState.Connected &&
            !state.isInitiatingPayment &&
            !state.isAwaitingSecondaryTipSelection
        ) {
            Log.d("MainScreen", "Connection became connected, refreshing secondary idle content")
            secondaryDisplayManager.showIdle(secondaryOrderState)
        }
    }

    /**
     * Landscape pay-click: navigate to the transaction initiation screen.
     */
    val onPayClickLandscape = remember(state, secondaryDisplayManager) {
        {
            if (state.secondaryDisplayAdEnabled) {
                secondaryDisplayManager.onPaymentStarted()
            }
            viewModel.handleIntent(MainIntent.BeginCheckoutFlow)
        }
    }

    /**
     * Portrait pay-click: start payment directly.
     */
    val onPayClick = remember(state, secondaryDisplayManager) {
        {
            if (state.secondaryDisplayAdEnabled) {
                secondaryDisplayManager.onPaymentStarted()
            }
            viewModel.handleIntent(MainIntent.ProcessPayment)
        }
    }

    Scaffold(
        topBar = {
            ModernTopBar(
                connectionState = state.connectionStatus,
                safOfflineModeEnabled = state.safOfflineModeEnabled,
                onSettingsClick = { viewModel.handleIntent(MainIntent.NavigateToSettings) },
                onHistoryClick = { viewModel.handleIntent(MainIntent.NavigateToTransactionList) },
                onSafClick = onNavigateToSaf
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (screenConfig.isLandscape) {
                // Landscape: left 60% product grid, right 40% order summary + payment buttons
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                ) {
                    Box(modifier = Modifier.fillMaxHeight().weight(0.6f)) {
                        ProductGrid(
                            products = state.products,
                            onProductClick = { product ->
                                viewModel.handleIntent(MainIntent.AddProduct(product))
                            },
                            onAddProductClick = {
                                viewModel.handleIntent(MainIntent.ShowAddProductDialog)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(0.4f)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            EnhancedOrderSummary(
                                orderItems = state.orderItems,
                                subtotalAmount = state.getItemsSubtotal(),
                                totalAmount = state.totalAmount,
                                additionalAmounts = state.additionalAmounts,
                                isEditingSubtotal = state.isEditingSubtotal,
                                onRemoveItem = { item ->
                                    viewModel.handleIntent(MainIntent.RemoveOrderItem(item))
                                },
                                onAdditionalAmounts = {
                                    viewModel.handleIntent(MainIntent.ShowAdditionalAmountsDialog)
                                },
                                onStartEditingSubtotal = {
                                    viewModel.handleIntent(MainIntent.StartEditingSubtotal)
                                },
                                onStopEditingSubtotal = {
                                    viewModel.handleIntent(MainIntent.StopEditingSubtotal)
                                },
                                onAddCustomAmount = { amount ->
                                    viewModel.handleIntent(MainIntent.AddCustomAmount(amount))
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Button(
                            onClick = rememberDebouncedClick(onClick = onPayClickLandscape),
                            enabled = state.canProcessPayment && !state.isAwaitingSecondaryTipSelection,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Pay ${AmountFormatter.format(state.totalAmount)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                // Portrait: unchanged layout (column with grid, summary, buttons)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        ProductGrid(
                            products = state.products,
                            onProductClick = { product ->
                                viewModel.handleIntent(MainIntent.AddProduct(product))
                            },
                            onAddProductClick = {
                                viewModel.handleIntent(MainIntent.ShowAddProductDialog)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    EnhancedOrderSummary(
                        orderItems = state.orderItems,
                        subtotalAmount = state.getItemsSubtotal(),
                        totalAmount = state.totalAmount,
                        additionalAmounts = state.additionalAmounts,
                        isEditingSubtotal = state.isEditingSubtotal,
                        onRemoveItem = { item ->
                            viewModel.handleIntent(MainIntent.RemoveOrderItem(item))
                        },
                        onAdditionalAmounts = {
                            viewModel.handleIntent(MainIntent.ShowAdditionalAmountsDialog)
                        },
                        onStartEditingSubtotal = {
                            viewModel.handleIntent(MainIntent.StartEditingSubtotal)
                        },
                        onStopEditingSubtotal = {
                            viewModel.handleIntent(MainIntent.StopEditingSubtotal)
                        },
                        onAddCustomAmount = { amount ->
                            viewModel.handleIntent(MainIntent.AddCustomAmount(amount))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    com.sunmi.tapro.taplink.demo.ui.components.TerminalSelection(
                        enabled = !state.isInitiatingPayment && !state.isAwaitingSecondaryTipSelection
                    )
                    ModernPaymentButton(
                        enabled = state.canProcessPayment && !state.isAwaitingSecondaryTipSelection,
                        isLoading = state.isInitiatingPayment,
                        selectedOption = state.selectedPaymentOption,
                        onPay = onPayClick,
                        onSelectOption = { option -> viewModel.handleIntent(MainIntent.SelectPaymentOption(option)) }
                    )
                }
            }

            // Message card overlay - floats on top
            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { viewModel.handleIntent(MainIntent.DismissMessage) },
                    onAction = { action ->
                        when (action) {
                            MessageAction.RETRY -> viewModel.handleIntent(MainIntent.RetryConnection)
                            MessageAction.SETTINGS -> onNavigateToSettings()
                            else -> {}
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }

            state.offlineAcceptancePrompt?.let { prompt ->
                AlertDialog(
                    onDismissRequest = { viewModel.handleIntent(MainIntent.RejectOfflineAcceptance) },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Column {
                                Text(
                                    text = "Offline Transaction Acceptance",
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Text(
                                    text = "Merchant decision required",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Store-and-Forward (SAF) allows the terminal to store this eligible " +
                                    "payment for later submission when online authorization is unavailable."
                            )
                            Text("Reference: ${prompt.info.referenceOrderId}")
                            Text("Transaction request ID: ${prompt.info.transactionRequestId}")
                            Text(
                                "Amount: ${AmountFormatter.format(prompt.info.amount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Decision time: ${prompt.info.timeoutSeconds} seconds remaining")
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Important risk notice",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = "Accepting stores the transaction as pending; it is not " +
                                            "issuer authorization or a guarantee of payment. The issuer " +
                                            "may decline it after upload, and the merchant bears the " +
                                            "associated risk.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                onClick = rememberDebouncedClick {
                                    viewModel.handleIntent(MainIntent.RejectOfflineAcceptance)
                                },
                            ) {
                                Text("Decline")
                            }
                            Button(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                onClick = rememberDebouncedClick {
                                    viewModel.handleIntent(MainIntent.AcceptOfflineAcceptance)
                                },
                            ) {
                                Text(
                                    text = "Accept Offline",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                )
            }
        }

    }
    
    // Additional amounts dialog
    if (state.showAdditionalAmountsDialog) {
        AdditionalAmountsDialog(
            onDismiss = { viewModel.handleIntent(MainIntent.HideAdditionalAmountsDialog) },
            onConfirm = { amounts ->
                viewModel.handleIntent(MainIntent.SetAdditionalAmounts(amounts))
            }
        )
    }
    
    // Add product dialog
    if (state.showAddProductDialog) {
        AddProductDialog(
            onDismiss = { viewModel.handleIntent(MainIntent.HideAddProductDialog) },
            onConfirm = { name, price ->
                viewModel.handleIntent(MainIntent.SaveNewProduct(name, price))
            }
        )
    }
    
    // Handle navigation effects
    LaunchedEffect(state.navigationEvent) {
        state.navigationEvent?.let { event ->
            when (event) {
                is NavigationEvent.ToTransactionList -> onNavigateToTransactionList()
                is NavigationEvent.ToSettings -> onNavigateToSettings()
                is NavigationEvent.ToProgress -> onNavigateToProgress(event.transactionId)
            }
            viewModel.handleIntent(MainIntent.ClearNavigationEvent)
        }
    }
}

/**
 * Build a secondary-screen order snapshot from the current main state.
 *
 * Business rule:
 * - When the order has no items, returns null so the secondary display shows full-screen ads.
 * - When the order has items, returns a line-item list (name/qty/unit price/subtotal)
 *   plus total item count and total amount.
 *
 * The total amount uses the items subtotal (getItemsSubtotal) to stay consistent
 * with the tip selection amount.
 */
private fun buildSecondaryOrderState(state: MainState): SecondaryOrderState? {
    if (!state.hasItems()) {
        return null
    }
    val lines = state.orderItems.map { item ->
        SecondaryOrderLine(
            name = item.product.name,
            quantity = item.quantity,
            unitPrice = item.product.price,
            subtotal = item.calculateSubtotal()
        )
    }
    return SecondaryOrderState(
        lines = lines,
        totalAmount = state.getItemsSubtotal(),
        totalItemCount = state.getTotalItemCount(),
        currency = "USD"
    )
}

/**
 * ModernTopBar - Enhanced top bar with gradient background and modern styling
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModernTopBar(
    connectionState: ConnectionState,
    safOfflineModeEnabled: Boolean?,
    onSettingsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSafClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp),
        color = MaterialTheme.colorScheme.primary
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Title
                Text(
                    text = "TapLink POS",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                // Connection status
                ConnectionStatusIndicator(connectionState = connectionState)
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = rememberDebouncedClick(onClick = onSafClick),
                    colors = IconButtonDefaults.iconButtonColors(
                        // Keep the button surface unchanged; the SAF state is
                        // communicated by the icon tint itself.
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        tint = if (safOfflineModeEnabled == true) {
                            Color(0xFF4CAF50)
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        contentDescription = if (safOfflineModeEnabled == true) {
                            "SAF management enabled"
                        } else {
                            "SAF management"
                        }
                    )
                }

                // Settings button
                IconButton(
                    onClick = rememberDebouncedClick(onClick = onSettingsClick),
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings"
                    )
                }
                
                // History button
                IconButton(
                    onClick = rememberDebouncedClick(onClick = onHistoryClick),
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = "Transaction History"
                    )
                }
            }
        }
    }
}

/**
 * EnhancedOrderSummary - Modern order summary with improved styling
 */
@Composable
internal fun EnhancedOrderSummary(
    orderItems: List<OrderItem>,
    subtotalAmount: BigDecimal,
    totalAmount: BigDecimal,
    additionalAmounts: Map<String, BigDecimal>,
    isEditingSubtotal: Boolean,
    onRemoveItem: (OrderItem) -> Unit,
    onAdditionalAmounts: () -> Unit,
    onStartEditingSubtotal: () -> Unit,
    onStopEditingSubtotal: () -> Unit,
    onAddCustomAmount: (BigDecimal) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        OrderSummary(
            orderItems = orderItems,
            subtotalAmount = subtotalAmount,
            totalAmount = totalAmount,
            additionalAmounts = additionalAmounts,
            onRemoveItem = onRemoveItem,
            onAdditionalAmounts = onAdditionalAmounts,
            isEditingSubtotal = isEditingSubtotal,
            onStartEditingSubtotal = onStartEditingSubtotal,
            onStopEditingSubtotal = onStopEditingSubtotal,
            onAddCustomAmount = onAddCustomAmount,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * ModernPaymentButton - Single Pay button with dropdown to select payment option.
 * Options are grouped by Card / EBT / QR.
 * In App-to-App Headless mode, QR is hidden and EBT keeps only SNAP/BENEFIT.
 * Default: Card - Sale.
 */
@Composable
private fun ModernPaymentButton(
    enabled: Boolean,
    isLoading: Boolean,
    selectedOption: PaymentOption,
    onPay: () -> Unit,
    onSelectOption: (PaymentOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val groupedOptions = PaymentOption.entries
        .groupBy { it.group }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box {
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Main Pay button
                Button(
                    onClick = rememberDebouncedClick(onClick = onPay),
                    enabled = enabled && !isLoading,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .shadow(if (enabled && !isLoading) 4.dp else 0.dp, RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Initiating...",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = selectedOption.label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                }

                // Dropdown toggle
                Button(
                    onClick = { expanded = true },
                    enabled = enabled,
                    modifier = Modifier
                        .height(56.dp)
                        .shadow(if (enabled) 4.dp else 0.dp, RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select payment option"
                    )
                }
            }

            // Dropdown menu with grouped options
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                var isFirstGroup = true
                groupedOptions.forEach { (group, options) ->
                    if (!isFirstGroup) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                    isFirstGroup = false

                    // Group header
                    Text(
                        text = group,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    options.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option == selectedOption) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = rememberDebouncedClick {
                                onSelectOption(option)
                                expanded = false
                            },
                            leadingIcon = if (option == selectedOption) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
fun MainScreenPreview() {
    TaplinkTheme {
        MainScreen(
            onNavigateToTransactionList = {},
            onNavigateToSettings = {},
            onNavigateToSaf = {},
            onNavigateToProgress = {}
        )
    }
}
