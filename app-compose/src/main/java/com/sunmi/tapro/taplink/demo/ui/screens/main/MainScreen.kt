package com.sunmi.tapro.taplink.demo.ui.screens.main

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.*
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.ui.components.*
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryOrderLine
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryOrderState
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.ui.utils.rememberScreenConfig
import com.sunmi.tapro.taplink.demo.util.AmountFormatter

/**
 * MainScreen - Primary screen for the Taplink POS application
 * Adapts the catalog and order panes to available width and height.
 *
 * Layout structure:
 * - Responsive brand/navigation bar with connection and SAF state
 * - Adaptive product catalog with in-order quantity feedback
 * - Independently scrollable order details and additional amounts
 * - Persistent total and payment controls
 * - Message and confirmation overlays
 *
 * Portrait and landscape keep their existing payment intents and terminal selection flow.
 * Product, order, settings, history and SAF actions continue through the existing MVI layer.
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
     * - During payment initiation: dismiss display content for Tapro to take over.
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
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            CheckoutWorkspace(
                state = state,
                landscapeCheckout = screenConfig.isLandscape,
                onIntent = viewModel::handleIntent,
                onPay = onPayClick,
                onPayLandscape = onPayClickLandscape,
                terminalSelection = {
                    TerminalSelection(enabled = !state.isInitiatingPayment && !state.isAwaitingSecondaryTipSelection)
                }
            )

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
                            Text(
                                text = "Accept offline payment?",
                                style = MaterialTheme.typography.headlineSmall,
                            )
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
            },
            surchargeRateMode = state.surchargeRateMode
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

/** Responsive header keeps connection state readable on narrow POS screens. */
@Composable
internal fun ModernTopBar(
    connectionState: ConnectionState,
    safOfflineModeEnabled: Boolean?,
    onSettingsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSafClick: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.brandSurface) {
        BoxWithConstraints(Modifier.fillMaxWidth().statusBarsPadding()) {
            val compact = maxWidth < 560.dp
            val markSize = if (maxWidth < 360.dp) 32.dp else 40.dp
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaplinkMark(Modifier.size(markSize))
                    Text("TapLink", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.brandEmphasis,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!compact) ConnectionStatusIndicator(connectionState)
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(onClick = rememberDebouncedClick(onClick = onSafClick)) {
                            Icon(Icons.Default.CloudUpload,
                                contentDescription = if (safOfflineModeEnabled == true) "SAF management enabled" else "SAF management",
                                tint = if (safOfflineModeEnabled == true) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = rememberDebouncedClick(onClick = onHistoryClick)) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Transaction History")
                        }
                        IconButton(onClick = rememberDebouncedClick(onClick = onSettingsClick)) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                }
                if (compact) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        ConnectionStatusIndicator(connectionState)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** Pure checkout layout, shared by the running screen and device-free previews. */
@Composable
internal fun CheckoutWorkspace(
    state: MainState,
    landscapeCheckout: Boolean,
    onIntent: (MainIntent) -> Unit,
    onPay: () -> Unit,
    onPayLandscape: () -> Unit,
    terminalSelection: @Composable () -> Unit = {}
) {
    val quantities = remember(state.orderItems) {
        state.orderItems.groupBy { it.product.id }.mapValues { (_, items) -> items.sumOf { it.quantity } }
    }
    val summary: @Composable (Modifier) -> Unit = { modifier ->
        OrderSummary(
            orderItems = state.orderItems,
            subtotalAmount = state.getItemsSubtotal(),
            totalAmount = state.totalAmount,
            additionalAmounts = state.additionalAmounts,
            isEditingSubtotal = state.isEditingSubtotal,
            onRemoveItem = { onIntent(MainIntent.RemoveOrderItem(it)) },
            onAdditionalAmounts = { onIntent(MainIntent.ShowAdditionalAmountsDialog) },
            onStartEditingSubtotal = { onIntent(MainIntent.StartEditingSubtotal) },
            onStopEditingSubtotal = { onIntent(MainIntent.StopEditingSubtotal) },
            onAddCustomAmount = { onIntent(MainIntent.AddCustomAmount(it)) },
            modifier = modifier,
            showTotal = false
        )
    }
    val payment: @Composable () -> Unit = {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(AmountFormatter.format(state.totalAmount),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.brandEmphasis)
        }
        if (landscapeCheckout) {
            Button(
                onClick = rememberDebouncedClick(onClick = onPayLandscape),
                enabled = state.canProcessPayment && !state.isAwaitingSecondaryTipSelection,
                modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Continue to payment", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        } else {
            Box(Modifier.padding(horizontal = 16.dp)) { terminalSelection() }
            ModernPaymentButton(
                enabled = state.canProcessPayment && !state.isAwaitingSecondaryTipSelection,
                isLoading = state.isInitiatingPayment,
                selectedOption = state.selectedPaymentOption,
                onPay = onPay,
                onSelectOption = { onIntent(MainIntent.SelectPaymentOption(it)) }
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val orderMaxHeight = if (maxHeight < 600.dp) (maxHeight * .28f).coerceAtMost(140.dp) else maxHeight * .42f
        val orderPaneWidth = (maxWidth * .38f).coerceIn(if (maxWidth < 720.dp) 280.dp else 320.dp, 440.dp)
        if (maxWidth >= 720.dp || (maxWidth >= 560.dp && maxHeight < 480.dp)) {
            Row(Modifier.fillMaxSize()) {
                ProductGrid(state.products, { onIntent(MainIntent.AddProduct(it)) },
                    { onIntent(MainIntent.ShowAddProductDialog) }, Modifier.weight(1f), quantities)
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(Modifier.width(orderPaneWidth).fillMaxHeight(),
                    color = MaterialTheme.colorScheme.brandSurface) {
                    Column {
                        Box(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                            summary(Modifier.fillMaxWidth())
                        }
                        payment()
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                ProductGrid(state.products, { onIntent(MainIntent.AddProduct(it)) },
                    { onIntent(MainIntent.ShowAddProductDialog) }, Modifier.weight(1f), quantities)
                Surface(color = MaterialTheme.colorScheme.brandSurface) {
                    Column {
                        Box(Modifier.heightIn(max = orderMaxHeight).verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp)) {
                            summary(Modifier.fillMaxWidth())
                        }
                        payment()
                    }
                }
            }
        }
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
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
                        .heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Initiating...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = selectedOption.label,
                            maxLines = 2,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                }

                VerticalDivider(Modifier.height(56.dp), color = MaterialTheme.colorScheme.surface)
                // Dropdown toggle
                Button(
                    onClick = { expanded = true },
                    enabled = enabled,
                    modifier = Modifier
                        .heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select payment option"
                    )
                }
            }

            // Dropdown menu with grouped options
            PaymentOptionMenu(
                expanded = expanded,
                selectedOption = selectedOption,
                onDismiss = { expanded = false },
                onSelect = onSelectOption,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Preview(name = "Checkout · phone", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(name = "Checkout · tablet", showBackground = true, widthDp = 1024, heightDp = 720)
@Preview(name = "Checkout · dark", showBackground = true, widthDp = 360, heightDp = 800,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Checkout · large text", showBackground = true, widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Composable
fun MainScreenPreview() {
    val products = listOf(
        Product("coffee", "Flat white", java.math.BigDecimal("4.50")),
        Product("matcha", "Iced matcha", java.math.BigDecimal("5.50")),
        Product("pastry", "Butter croissant", java.math.BigDecimal("3.75")),
        Product("cookie", "Almond cookie", java.math.BigDecimal("2.50"))
    )
    val state = MainState(products = products, orderItems = listOf(OrderItem(products[0], 2)),
        totalAmount = java.math.BigDecimal("9.00"))
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    TaplinkTheme {
        Scaffold(topBar = { ModernTopBar(state.connectionStatus, false, {}, {}, {}) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                CheckoutWorkspace(state, landscape, {}, {}, {})
            }
        }
    }
}
