package com.sunmi.tapro.taplink.demo.ui.screens.progress

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.demo.ui.components.PaymentProgressPresentation
import com.sunmi.tapro.taplink.demo.ui.components.PaymentStage
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.OrderItem
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.ui.components.PaymentOptionMenu
import com.sunmi.tapro.taplink.demo.ui.components.OfflineAcceptanceDialog
import com.sunmi.tapro.taplink.demo.ui.components.SafModeCompactDropdown
import com.sunmi.tapro.taplink.demo.ui.components.MessageCard
import com.sunmi.tapro.taplink.demo.ui.components.CardReadAnimation
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import com.sunmi.tapro.taplink.demo.ui.screens.progress.table.TransactionProgressTableScreen
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryOrderLine
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryOrderState
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.ui.utils.rememberScreenConfig
import com.sunmi.tapro.taplink.demo.util.AmountFormatter
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.sdk.model.common.PaymentCategory
import java.math.BigDecimal
import kotlinx.coroutines.launch

/**
 * Transaction Progress Screen
 * 
 * Displays real-time transaction progress with status indicators.
 * Shows transaction type, amount, and current status (pending, success, failed).
 * Provides navigation options based on transaction outcome.
 * 
 * Following MVI pattern:
 * - Observes state from ViewModel
 * - Sends intents for user actions
 * - Handles navigation events
 * 
 * @param transactionId Transaction ID to observe
 * @param onNavigateBack Callback to navigate back to main screen
 * @param onNavigateToDetail Callback to navigate to transaction detail screen
 * @param viewModel ViewModel instance (injected via DependencyProvider)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionProgressScreen(
    transactionId: String,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    viewModel: TransactionProgressViewModel = viewModel(
        factory = TransactionProgressViewModelFactory(
            transactionRepository = DependencyProvider.transactionRepository,
            paymentService = DependencyProvider.paymentService
        )
    )
) {
    val state by viewModel.state.collectAsState()
    val surchargeRemovalPrompt by viewModel.surchargeRemovalPrompt.collectAsState()
    val offlineAcceptancePrompt by viewModel.offlineAcceptancePrompt.collectAsState()
    DisposableEffect(viewModel) {
        viewModel.handleIntent(TransactionProgressIntent.SurchargeRemovalPresenter(attached = true))
        onDispose { viewModel.handleIntent(TransactionProgressIntent.SurchargeRemovalPresenter(attached = false)) }
    }
    androidx.activity.compose.BackHandler {
        when {
            state.canNavigateBack -> viewModel.handleIntent(TransactionProgressIntent.NavigateBack)
            state.isPending() -> viewModel.handleIntent(TransactionProgressIntent.MinimizeTransaction)
        }
    }
    val connectionState by DependencyProvider.connectionManager.connectionState.collectAsState()
    var showManualEntryInputs by rememberSaveable(transactionId) { mutableStateOf(false) }
    val secondaryScreenScope = rememberCoroutineScope()

    // Registered LAN sessions recover through the SDK. The saved endpoint may now identify another terminal.
    var showReconnectDialog by remember { mutableStateOf(false) }
    val isConnectionDown = connectionState is ConnectionState.Disconnected ||
        connectionState is ConnectionState.Error
    LaunchedEffect(isConnectionDown, state.isPending(), state.transaction?.terminalSn) {
        showReconnectDialog = state.transaction != null && state.transaction?.terminalSn == null &&
            isConnectionDown && state.isPending()
    }

    // Load transaction on first composition
    LaunchedEffect(transactionId) {
        viewModel.handleIntent(TransactionProgressIntent.LoadTransaction(transactionId))
    }

    DisposableEffect(transactionId) {
        onDispose {
            DependencyProvider.activeTransactionCoordinator.clearViewed(transactionId)
        }
    }

    // Secondary display: manage customer-facing content during payment lifecycle.
    val context = LocalContext.current
    val secondaryDisplayManager = DependencyProvider.secondaryDisplayManager
    val isSecondaryEnabled = ConnectionPreferences.isSecondaryDisplayAdEnabled(context)
    val isSubScreenConnected =
        (connectionState as? ConnectionState.Connected)?.mode == ConnectionMode.SUB_SCREEN

    // Cleanup is handled by SecondaryDisplayManager's lifecycle; no dismiss needed here.
    DisposableEffect(secondaryDisplayManager) {
        onDispose {
            // SecondaryDisplayManager handles its own lifecycle cleanup
        }
    }

    // Transition secondary display between payment phases:
    // - Payment in progress → dismiss content (Tapro takes over the display)
    // - Payment completed (ready for selection or result shown) → restore idle/ads
    LaunchedEffect(state.isReadyForPaymentSelection(), state.isLoading, state.orderItems) {
        if (!isSecondaryEnabled || state.isLoading) return@LaunchedEffect
        if (state.isReadyForPaymentSelection()) {
            // Payment completed or ready to select — restore idle/ads on secondary display
            secondaryDisplayManager.onPaymentCompleted()
        } else {
            // Payment is in progress — dismiss so Tapro can use the display
            secondaryDisplayManager.onPaymentStarted()
        }
    }

    // Handle navigation events
    LaunchedEffect(state.navigationEvent) {
        state.navigationEvent?.let { event ->
            when (event) {
                is TransactionProgressNavigationEvent.ToMain -> {
                    onNavigateBack()
                }
                is TransactionProgressNavigationEvent.ToDetail -> {
                    onNavigateToDetail(event.transactionId)
                }
            }
            viewModel.handleIntent(TransactionProgressIntent.ClearNavigationEvent)
        }
    }
    
    Scaffold(
        topBar = {
            val terminalSn = state.transaction?.terminalSn?.takeIf { it.isNotBlank() }
            val topBarTitle = if (terminalSn != null) "Settle · $terminalSn" else "Settle"
            TopAppBar(
                title = { Text(topBarTitle) },
                navigationIcon = {
                    when {
                        state.canNavigateBack -> {
                            IconButton(
                                onClick = rememberDebouncedClick { viewModel.handleIntent(TransactionProgressIntent.NavigateBack) }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                        state.isPending() -> {
                            IconButton(
                                onClick = rememberDebouncedClick { viewModel.handleIntent(TransactionProgressIntent.MinimizeTransaction) }
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Minimize")
                            }
                        }
                    }
                },
                actions = {
                    if (state.isPending()) {
                        TextButton(
                            onClick = rememberDebouncedClick {
                                viewModel.handleIntent(TransactionProgressIntent.MinimizeTransaction)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Minimize")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.brandSurface,
                    titleContentColor = MaterialTheme.colorScheme.brandEmphasis
                )
            )
        }
    ) { padding ->
        val screenConfig = rememberScreenConfig()
        val isHeadlessWaitingCard = state.headlessProgressEvent?.eventCode
            ?.equals("WAITING_CARD", ignoreCase = true) == true
        val isAppToAppMode = try {
            val context = DependencyProvider.requireContext()
            ConnectionPreferences.getConnectionMode(context) == ConnectionPreferences.ConnectionMode.APP_TO_APP
        } catch (e: Exception) {
            false
        }
        val canSwitchToManualEntry = isAppToAppMode && state.isPending() &&
            (isHeadlessWaitingCard || state.progressStatus.equals("WAITING_CARD", ignoreCase = true))
        val waitingManualEntry = state.headlessProgressEvent?.eventCode
            ?.equals("WAITING_MANUAL_ENTRY", ignoreCase = true) == true ||
            state.progressStatus.equals("WAITING_MANUAL_ENTRY", ignoreCase = true)
        val showInlineManualEntry = state.isPending() && (showManualEntryInputs || waitingManualEntry)

        LaunchedEffect(state.isComplete()) {
            if (state.isComplete()) {
                showManualEntryInputs = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (screenConfig.isLandscape || state.isReadyForPaymentSelection() || state.isSplitMode) {
                TransactionProgressTableScreen(
                    state = state,
                    showMemberInputButton = isSubScreenConnected,
                    showTipSelectionButton =
                        isSubScreenConnected &&
                            com.sunmi.tapro.taplink.demo.util.TipConfigBuilder
                                .buildFromPreferences(context) == null &&
                            !state.hasPaidSplitLine() &&
                            (state.orderTransaction ?: state.transaction)?.tipAmount == null,
                    canSwitchToManualEntry = canSwitchToManualEntry,
                    showInlineManualEntry = showInlineManualEntry,
                    onAbort = { viewModel.handleIntent(TransactionProgressIntent.AbortTransaction) },
                    onSwitchToManualEntry = {
                        showManualEntryInputs = true
                        viewModel.handleIntent(TransactionProgressIntent.SwitchToManualEntry)
                    },
                    onRetry = { viewModel.handleIntent(TransactionProgressIntent.RetryTransaction) },
                    onQuery = { viewModel.handleIntent(TransactionProgressIntent.QueryTransaction) },
                    onSelectPaymentOption = { option ->
                        viewModel.handleIntent(TransactionProgressIntent.SelectPaymentOption(option))
                    },
                    onSelectSafMode = { mode ->
                        viewModel.handleIntent(TransactionProgressIntent.SelectSafMode(mode))
                    },
                    onStartPayment = {
                        viewModel.handleIntent(TransactionProgressIntent.StartSelectedPayment)
                    },
                    onToggleSplit = {
                        viewModel.handleIntent(TransactionProgressIntent.ToggleSplitMode)
                    },
                    onSplitCountChange = { count ->
                        viewModel.handleIntent(TransactionProgressIntent.UpdateSplitCount(count))
                    },
                    onSplitLinePaymentOptionChange = { index, option ->
                        viewModel.handleIntent(TransactionProgressIntent.UpdateSplitLinePaymentOption(index, option))
                    },
                    onSplitLineAmountChange = { index, input ->
                        viewModel.handleIntent(TransactionProgressIntent.UpdateSplitLineAmount(index, input))
                    },
                    onStartSplitLinePayment = { index ->
                        viewModel.handleIntent(TransactionProgressIntent.StartSplitLinePayment(index))
                    },
                    onMemberInput = {
                        viewModel.handleIntent(TransactionProgressIntent.StartSecondaryMemberInput)
                        secondaryScreenScope.launch {
                            val shown = secondaryDisplayManager.showMemberInput(
                                onConfirmed = { memberInput ->
                                    viewModel.handleIntent(
                                        TransactionProgressIntent.ApplySecondaryMemberInput(memberInput)
                                    )
                                },
                                onCancelled = {
                                    viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryMemberInput)
                                }
                            )
                            if (!shown) {
                                viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryMemberInput)
                            }
                        }
                    },
                    onTipSelection = {
                        viewModel.handleIntent(TransactionProgressIntent.StartSecondaryTipSelection)
                        secondaryScreenScope.launch {
                            val shown = secondaryDisplayManager.showTipSelection(
                                subtotal = (state.orderTransaction ?: state.transaction)?.amount ?: state.effectiveOrderTotal(),
                                currency = (state.orderTransaction ?: state.transaction)?.currency ?: "USD",
                                onTipSelected = { tipAmount ->
                                    viewModel.handleIntent(
                                        TransactionProgressIntent.ApplySecondaryTip(tipAmount)
                                    )
                                },
                                onCancelled = {
                                    viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryTipSelection)
                                }
                            )
                            if (!shown) {
                                viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryTipSelection)
                            }
                        }
                    },
                    onCancelOrder = {
                        viewModel.handleIntent(TransactionProgressIntent.CancelOrder)
                    },
                    onDone = { viewModel.handleIntent(TransactionProgressIntent.NavigateBack) }
                )
            } else {
                PortraitProgressLayout(
                    state = state,
                    canSwitchToManualEntry = canSwitchToManualEntry,
                    showInlineManualEntry = showInlineManualEntry,
                    onAbort = { viewModel.handleIntent(TransactionProgressIntent.AbortTransaction) },
                    onSwitchToManualEntry = {
                        viewModel.handleIntent(TransactionProgressIntent.SwitchToManualEntry)
                    },
                    onSelectPaymentOption = { option ->
                        viewModel.handleIntent(TransactionProgressIntent.SelectPaymentOption(option))
                    },
                    onSelectSafMode = { mode ->
                        viewModel.handleIntent(TransactionProgressIntent.SelectSafMode(mode))
                    },
                    onStartPayment = {
                        viewModel.handleIntent(TransactionProgressIntent.StartSelectedPayment)
                    },
                    onToggleSplit = {
                        viewModel.handleIntent(TransactionProgressIntent.ToggleSplitMode)
                    },
                    onRetry = { viewModel.handleIntent(TransactionProgressIntent.RetryTransaction) },
                    onQuery = { viewModel.handleIntent(TransactionProgressIntent.QueryTransaction) },
                    onCheckOut = { viewModel.handleIntent(TransactionProgressIntent.NavigateBack) },
                    onDone = { viewModel.handleIntent(TransactionProgressIntent.NavigateBack) }
                )
            }

            surchargeRemovalPrompt?.let { prompt ->
                com.sunmi.tapro.taplink.demo.ui.components.SurchargeRemovalDialog(
                    info = prompt.info,
                    onRemoveSurcharge = {
                        viewModel.handleIntent(TransactionProgressIntent.AnswerSurchargeRemoval(removeSurcharge = true))
                    },
                    onCancelSale = {
                        viewModel.handleIntent(TransactionProgressIntent.AnswerSurchargeRemoval(removeSurcharge = false))
                    }
                )
            }
            offlineAcceptancePrompt?.let { prompt ->
                OfflineAcceptanceDialog(
                    info = prompt.info,
                    onAccept = {
                        viewModel.handleIntent(TransactionProgressIntent.AnswerOfflineAcceptance(accept = true))
                    },
                    onDecline = {
                        viewModel.handleIntent(TransactionProgressIntent.AnswerOfflineAcceptance(accept = false))
                    },
                )
            }
            if (state.isAwaitingSecondaryMemberInput) {
                AlertDialog(
                    onDismissRequest = {
                        viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryMemberInput)
                        secondaryDisplayManager.dismiss()
                    },
                    title = { Text("Waiting for member ID on customer display") },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(
                            onClick = rememberDebouncedClick {
                                viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryMemberInput)
                                secondaryDisplayManager.dismiss()
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (state.isAwaitingSecondaryTipSelection) {
                AlertDialog(
                    onDismissRequest = {
                        viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryTipSelection)
                        secondaryDisplayManager.dismiss()
                    },
                    title = { Text("Waiting for tip on customer display") },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(
                            onClick = rememberDebouncedClick {
                                viewModel.handleIntent(TransactionProgressIntent.CancelSecondaryTipSelection)
                                secondaryDisplayManager.dismiss()
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (showReconnectDialog) {
                AlertDialog(
                    onDismissRequest = { showReconnectDialog = false },
                    title = { Text("Connection Lost") },
                    text = {
                        Text(
                            "The connection to the terminal dropped while the transaction " +
                                "is still in progress. Reconnect now? The ongoing transaction " +
                                "result will still update once the connection is restored."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = rememberDebouncedClick {
                                showReconnectDialog = false
                                // Rebuild the link WITHOUT disconnect() so the
                                // in-flight transaction's callback is preserved.
                                DependencyProvider.connectionManager.recoverConnection()
                            }
                        ) {
                            Text("Reconnect")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = rememberDebouncedClick { showReconnectDialog = false }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // Message card overlay - direct child of Box so it can align to top
            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { viewModel.handleIntent(TransactionProgressIntent.DismissMessage) },
                    onAction = { action ->
                        when (action) {
                            MessageAction.RETRY -> {
                                viewModel.handleIntent(TransactionProgressIntent.RetryTransaction)
                            }
                            MessageAction.DETAILS -> {
                                viewModel.handleIntent(TransactionProgressIntent.NavigateToDetail)
                            }
                            else -> {
                                viewModel.handleIntent(TransactionProgressIntent.DismissMessage)
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun PortraitProgressLayout(
    state: TransactionProgressState,
    canSwitchToManualEntry: Boolean,
    showInlineManualEntry: Boolean,
    onAbort: () -> Unit,
    onSwitchToManualEntry: () -> Unit,
    onRetry: () -> Unit,
    onQuery: () -> Unit,
    onCheckOut: () -> Unit,
    onDone: () -> Unit,
    onSelectPaymentOption: (PaymentOption) -> Unit,
    onSelectSafMode: (SafModeOption) -> Unit = {},
    onStartPayment: () -> Unit,
    onToggleSplit: () -> Unit,
) {
    // Portrait: Show only progress panel, no product details
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            SettleRightPanel(
                state = state,
                canSwitchToManualEntry = canSwitchToManualEntry,
                showInlineManualEntry = showInlineManualEntry,
                onAbort = onAbort,
                onSwitchToManualEntry = onSwitchToManualEntry,
                onRetry = onRetry,
                onQuery = onQuery,
                onSelectPaymentOption = onSelectPaymentOption,
                onSelectSafMode = onSelectSafMode,
                onStartPayment = onStartPayment,
                onToggleSplit = onToggleSplit,
                onDone = onDone,
                onCancelOrder = {},
                useTableSplitUi = false,
            )
        }
    }
}

@Composable
internal fun SettleLeftPanel(
    state: TransactionProgressState,
    modifier: Modifier = Modifier
) {
    val summaryTransaction = state.orderTransaction ?: state.transaction
    val goodsAmount = resolveGoodsAmount(state)
    val receivableAmount = if (state.isSplitMode) {
        state.effectiveOrderTotal()
    } else {
        summaryTransaction?.totalAmount ?: state.amount
    }
    val paidAmount = when {
        state.isSplitMode -> state.splitPaidAmount()
        state.isSuccess() || state.isLocallyAccepted() -> receivableAmount
        else -> BigDecimal.ZERO
    }
    val remainingAmount = when {
        state.isSplitMode -> state.splitRemaining()
        state.isSuccess() || state.isLocallyAccepted() -> BigDecimal.ZERO
        else -> receivableAmount
    }

    val paymentLabel = summaryTransaction?.headlessPaymentMethodLabel()
        .takeUnless { it.isNullOrBlank() }
        ?: state.transactionType

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.orderItems.isEmpty()) {
                Text(
                    text = state.transactionType,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                state.orderItems.forEach { item ->
                    ProductDetailRow(item = item)
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        AmountLine("Subtotal", goodsAmount)
        summaryTransaction?.tipAmount?.let { AmountLine("Tip", it) }
        summaryTransaction?.taxAmount?.let { AmountLine("Tax", it) }
        summaryTransaction?.surchargeAmount?.let { AmountLine("Surcharge", it) }
        summaryTransaction?.cashbackAmount?.let { AmountLine("Cashback", it) }
        summaryTransaction?.serviceFee?.let { AmountLine("Value-added fee", it) }
        AmountLine("Receivable", receivableAmount, emphasize = true)

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        AmountLine(if (state.isSplitMode) "Paid" else "Paid · $paymentLabel", paidAmount)

        if (state.memberInput.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Member ID",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = state.memberInput,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        AmountLine("Remaining", remainingAmount, emphasize = true, highlight = true)
    }
}

private fun resolveGoodsAmount(state: TransactionProgressState): BigDecimal {
    if (state.orderItems.isNotEmpty()) {
        return state.orderItems.fold(BigDecimal.ZERO) { acc, item -> acc + item.calculateSubtotal() }
    }
    val transaction = state.orderTransaction ?: state.transaction ?: return state.effectiveOrderTotal()
    if (
        transaction.type != TransactionType.SALE &&
        transaction.type != TransactionType.FORCED_AUTH &&
        transaction.type != TransactionType.POST_AUTH
    ) {
        return transaction.amount
    }
    val extrasTotal = (transaction.tipAmount ?: BigDecimal.ZERO)
        .add(transaction.taxAmount ?: BigDecimal.ZERO)
        .add(transaction.serviceFee ?: BigDecimal.ZERO)
        .add(transaction.surchargeAmount ?: BigDecimal.ZERO)
        .add(transaction.cashbackAmount ?: BigDecimal.ZERO)
    val derivedGoodsAmount = transaction.totalAmount
        ?.subtract(extrasTotal)
        ?.takeIf { it > BigDecimal.ZERO }
    return derivedGoodsAmount ?: transaction.amount
}

@Composable
private fun ProductDetailRow(item: OrderItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.product.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${AmountFormatter.format(item.product.price)} × ${item.quantity}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = AmountFormatter.format(item.calculateSubtotal()),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AmountLine(
    label: String,
    amount: BigDecimal,
    emphasize: Boolean = false,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = AmountFormatter.format(amount),
            style = (if (emphasize) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
                .copy(fontFeatureSettings = "tnum"),
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight || emphasize) MaterialTheme.colorScheme.brandEmphasis else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun SettleRightPanel(
    state: TransactionProgressState,
    canSwitchToManualEntry: Boolean,
    showInlineManualEntry: Boolean,
    onAbort: () -> Unit,
    onSwitchToManualEntry: () -> Unit,
    onRetry: () -> Unit,
    onQuery: () -> Unit,
    onSelectPaymentOption: (PaymentOption) -> Unit,
    onSelectSafMode: (SafModeOption) -> Unit = {},
    onStartPayment: () -> Unit,
    onToggleSplit: () -> Unit,
    onDone: () -> Unit = {},
    onCancelOrder: () -> Unit = {},
    onSplitCountChange: (Int) -> Unit = {},
    onSplitLinePaymentOptionChange: (Int, PaymentOption) -> Unit = { _, _ -> },
    onSplitLineAmountChange: (Int, String) -> Unit = { _, _ -> },
    onStartSplitLinePayment: (Int) -> Unit = {},
    useTableSplitUi: Boolean = false,
    onShowSummary: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (state.isReadyForPaymentSelection()) {
                Arrangement.Top
            } else {
                Arrangement.Center
            }
        ) {
            when {
                state.isReadyForPaymentSelection() -> SettlePaymentSelectionContent(
                    state = state,
                    useTableSplitUi = useTableSplitUi,
                    onShowSummary = onShowSummary,
                    onSelectPaymentOption = onSelectPaymentOption,
                    onSelectSafMode = onSelectSafMode,
                    onToggleSplit = onToggleSplit,
                    onSplitCountChange = onSplitCountChange,
                    onSplitLinePaymentOptionChange = onSplitLinePaymentOptionChange,
                    onSplitLineAmountChange = onSplitLineAmountChange,
                    onStartSplitLinePayment = onStartSplitLinePayment,
                    onStartPayment = onStartPayment,
                    onCancelOrder = onCancelOrder,
                )
                showInlineManualEntry -> InlineManualEntryForm()
                else -> SettleTransactionStatusContent(state = state)
            }
        }

        SettleBottomActionButtons(
            state = state,
            canSwitchToManualEntry = canSwitchToManualEntry,
            onAbort = onAbort,
            onSwitchToManualEntry = onSwitchToManualEntry,
            onRetry = onRetry,
            onQuery = onQuery,
            onDone = onDone,
        )
    }
}

@Composable
private fun SettlePaymentSelectionContent(
    state: TransactionProgressState,
    useTableSplitUi: Boolean,
    onShowSummary: (() -> Unit)?,
    onSelectPaymentOption: (PaymentOption) -> Unit,
    onSelectSafMode: (SafModeOption) -> Unit,
    onToggleSplit: () -> Unit,
    onSplitCountChange: (Int) -> Unit,
    onSplitLinePaymentOptionChange: (Int, PaymentOption) -> Unit,
    onSplitLineAmountChange: (Int, String) -> Unit,
    onStartSplitLinePayment: (Int) -> Unit,
    onStartPayment: () -> Unit,
    onCancelOrder: () -> Unit,
) {
    var paymentOptionsExpanded by rememberSaveable { mutableStateOf(false) }
    val isSplitUi = useTableSplitUi && state.isSplitMode
    val allSplitPaid = isSplitUi && state.allSplitLinesPaid()
    val hasPaidSplit = isSplitUi && state.hasPaidSplitLine()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        com.sunmi.tapro.taplink.demo.ui.components.TerminalSelection(enabled = !state.isStartingPayment)
        // Top bar: single payment option switch (non-split only) + split toggle
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!isSplitUi) {
                Box {
                    OutlinedButton(
                        onClick = { paymentOptionsExpanded = true },
                        enabled = !state.isStartingPayment,
                        modifier = Modifier
                            .widthIn(max = 200.dp)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Text(
                            text = state.selectedPaymentOption.label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select payment option",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    PaymentOptionMenu(
                        expanded = paymentOptionsExpanded,
                        selectedOption = state.selectedPaymentOption,
                        onDismiss = { paymentOptionsExpanded = false },
                        onSelect = onSelectPaymentOption
                    )
                }
            }

            if (state.isSafSelectorVisible()) {
                SafModeCompactDropdown(
                    selectedMode = state.selectedSafMode,
                    onSelectMode = onSelectSafMode,
                    enabled = !state.isStartingPayment,
                )
            }

            if (useTableSplitUi && !allSplitPaid && !hasPaidSplit) {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onToggleSplit),
                    enabled = !state.isStartingPayment,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.isSplitMode) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Text(if (state.isSplitMode) "End split" else "Split")
                }
            }
            onShowSummary?.let { action ->
                TextButton(onClick = action) { Text("Order summary", color = MaterialTheme.colorScheme.onSurface) }
            }
        }

        if (isSplitUi) {
            SettleSplitModeContent(
                state = state,
                onSplitCountChange = onSplitCountChange,
                onSplitLinePaymentOptionChange = onSplitLinePaymentOptionChange,
                onSplitLineAmountChange = onSplitLineAmountChange,
                onStartSplitLinePayment = onStartSplitLinePayment,
                onCancelOrder = onCancelOrder,
            )
        } else {
            SettleNonSplitModeContent(
                state = state,
                useTableSplitUi = useTableSplitUi,
                onStartPayment = onStartPayment,
                onCancelOrder = onCancelOrder,
            )
        }
    }
}

@Composable
private fun ColumnScope.SettleSplitModeContent(
    state: TransactionProgressState,
    onSplitCountChange: (Int) -> Unit,
    onSplitLinePaymentOptionChange: (Int, PaymentOption) -> Unit,
    onSplitLineAmountChange: (Int, String) -> Unit,
    onStartSplitLinePayment: (Int) -> Unit,
    onCancelOrder: () -> Unit,
) {
    val allSplitPaid = state.allSplitLinesPaid()
    val hasPaidSplit = state.hasPaidSplitLine()
    val minSplitCount = SplitPaymentLogic.minSplitCount(state.splitLines)
    val maxSplitCount = SplitPaymentLogic.maxSplitCount(state.effectiveOrderTotal(), state.splitLines)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // Split count control: - N +
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = rememberDebouncedClick { onSplitCountChange(state.splitCount - 1) },
                    enabled = !state.isStartingPayment && !allSplitPaid && state.splitCount > minSplitCount,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Decrease split count",
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "${state.splitCount} payments",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    textAlign = TextAlign.Center
                )
                IconButton(
                    onClick = rememberDebouncedClick { onSplitCountChange(state.splitCount + 1) },
                    enabled = !state.isStartingPayment && !allSplitPaid && state.splitCount < maxSplitCount,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase split count",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Split lines - each with independent payment option, amount, and charge button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.splitLines.forEachIndexed { index, line ->
                    SplitLineRow(
                        index = index,
                        line = line,
                        isPaid = line.isPaid,
                        isStartingPayment = state.isStartingPayment,
                        isChargingThisLine = state.isStartingPayment && state.activeSplitLineIndex == index,
                        onPaymentOptionChange = { option ->
                            onSplitLinePaymentOptionChange(index, option)
                        },
                        onAmountChange = { input ->
                            onSplitLineAmountChange(index, input)
                        },
                        onCharge = { onStartSplitLinePayment(index) }
                    )
                }
            }
        }

        // Split mode uses per-line Charge buttons rather than a standalone Pay button.
        if (!allSplitPaid && !hasPaidSplit) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = rememberDebouncedClick(onClick = onCancelOrder),
                enabled = !state.isStartingPayment,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.SettleNonSplitModeContent(
    state: TransactionProgressState,
    useTableSplitUi: Boolean,
    onStartPayment: () -> Unit,
    onCancelOrder: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = AmountFormatter.format(state.amount),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (useTableSplitUi) {
            SettleCancelPaymentRow(state.isStartingPayment, onStartPayment, onCancelOrder)
        } else {
            Button(
                onClick = rememberDebouncedClick(onClick = onStartPayment),
                enabled = !state.isStartingPayment,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(if (state.isStartingPayment) "Starting..." else "Pay") }
        }
    }
}

@Composable
private fun SettleCancelPaymentRow(
    isStartingPayment: Boolean,
    onStartPayment: () -> Unit,
    onCancelOrder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = rememberDebouncedClick(onClick = onCancelOrder),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Button(
            onClick = rememberDebouncedClick(onClick = onStartPayment),
            enabled = !isStartingPayment,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            if (isStartingPayment) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = if (isStartingPayment) "Starting..." else "Pay",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SettleTransactionStatusContent(state: TransactionProgressState) {
    val successColor = MaterialTheme.colorScheme.tertiary
    when {
        state.isPending() -> {
            val eventCode = state.headlessProgressEvent?.eventCode ?: state.progressStatus
            val stage = if (eventCode.isNullOrBlank()) PaymentStage.STARTING else PaymentStage.fromEvent(eventCode)
            PaymentProgressPresentation(
                formattedAmount = AmountFormatter.format(state.amount),
                stage = stage,
                referenceOrderId = state.transaction?.referenceOrderId,
                cancelling = state.isAborting,
                instructionOverride = state.progressMessage,
                modifier = Modifier.fillMaxSize(),
            )
        }
        state.isSuccess() || state.isLocallyAccepted() -> {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = successColor,
                modifier = Modifier.size(70.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (state.isLocallyAccepted()) "Accepted offline" else "Payment succeeded",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        else -> {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(70.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = state.getStatusDisplayText(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            if (state.errorMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SettleBottomActionButtons(
    state: TransactionProgressState,
    canSwitchToManualEntry: Boolean,
    onAbort: () -> Unit,
    onSwitchToManualEntry: () -> Unit,
    onRetry: () -> Unit,
    onQuery: () -> Unit,
    onDone: () -> Unit,
) {
    val canAbortPayment = state.isPending() && !state.isReadyForPaymentSelection()
    if (canAbortPayment || canSwitchToManualEntry) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            if (canAbortPayment) {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onAbort),
                    enabled = !state.isAborting
                ) {
                    Text(if (state.isAborting) "Aborting..." else "Abort")
                }
            }
            if (canSwitchToManualEntry) {
                OutlinedButton(onClick = rememberDebouncedClick(onClick = onSwitchToManualEntry)) { Text("Switch Manual") }
            }
        }
    }

    if (state.isComplete()) {
        val isSplitAllPaid = state.isSplitMode && state.allSplitLinesPaid()
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isSplitAllPaid && !state.isSuccess() && state.transaction?.type != TransactionType.BATCH_CLOSE && state.transaction?.type != TransactionType.TIP_ADJUST) {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onQuery),
                    enabled = !state.isQuerying,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isQuerying) "Querying..." else "Query",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (!isSplitAllPaid && state.canRetry) {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onRetry),
                    enabled = !state.isQuerying,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Button(
                onClick = rememberDebouncedClick(onClick = onDone),
                modifier = if (isSplitAllPaid) {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                } else {
                    Modifier
                        .width(160.dp)
                        .height(48.dp)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun InlineManualEntryForm() {
    var cardNumber by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf("") }
    var cvv by rememberSaveable { mutableStateOf("") }
    var zip by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Manual Entry",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        OutlinedTextField(
            value = cardNumber,
            onValueChange = { cardNumber = it },
            label = { Text("Card Number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = expiry,
                onValueChange = { expiry = it },
                label = { Text("MM/YY") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = cvv,
                onValueChange = { cvv = it },
                label = { Text("CVV") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = zip,
            onValueChange = { zip = it },
            label = { Text("ZIP / Postal Code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * A single split payment line with independent payment option dropdown, amount input, and charge button.
 */
@Composable
private fun SplitLineRow(
    index: Int,
    line: SplitLine,
    isPaid: Boolean,
    isStartingPayment: Boolean,
    isChargingThisLine: Boolean = false,
    onPaymentOptionChange: (PaymentOption) -> Unit,
    onAmountChange: (String) -> Unit,
    onCharge: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    @Composable
    fun Method(modifier: Modifier) {
        Box(modifier) {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = !isPaid && !isStartingPayment,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("${index + 1}. ${line.paymentOption.label.substringBefore(" -")}",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Default.ArrowDropDown, "Select payment option")
            }
            PaymentOptionMenu(expanded, line.paymentOption, { expanded = false }, onPaymentOptionChange)
        }
    }
    @Composable
    fun Amount(modifier: Modifier) {
        OutlinedTextField(
            value = line.amountInput,
            onValueChange = { input ->
                onAmountChange(SplitPaymentLogic.sanitizeAmountInput(input))
            },
            enabled = !isPaid && !isStartingPayment,
            modifier = modifier,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            label = { Text("Amount") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            prefix = { Text("$") },
        )
    }
    @Composable
    fun Charge() {
        Button(
            onClick = rememberDebouncedClick(onClick = onCharge),
            enabled = !isStartingPayment && !isPaid,
            modifier = Modifier.heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = if (isChargingThisLine) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                disabledContentColor = if (isChargingThisLine) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ),
        ) {
            if (isChargingThisLine) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(if (isPaid) "Paid" else "Charge", fontWeight = FontWeight.Bold)
            }
        }
    }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        if (maxWidth >= 480.dp && fontScale <= 1.3f) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Method(Modifier.weight(1.1f))
                Amount(Modifier.weight(1f))
                Charge()
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Method(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Amount(Modifier.weight(1f))
                    Charge()
                }
            }
        }
    }
}

/**
 * Formats the payment method that the headless read-card UI should show to the cashier.
 *
 * The headless callback only tells the currently enabled reader card types. The demo keeps
 * the requested payment method on [Transaction], so use it to distinguish Credit/Debit/EBT
 * while Tapro is still waiting for card input.
 */
private fun Transaction.headlessPaymentMethodLabel(): String {
    return when (paymentCategory) {
        PaymentCategory.EBT -> {
            val subMethod = subPaymentMethodId.orEmpty()
            if (subMethod.isBlank()) "EBT" else "EBT $subMethod"
        }

        PaymentCategory.CARD -> {
            val method = paymentMethodId
                ?.takeIf { it.isNotBlank() }
                ?: cardNetworkType?.takeIf { it.isNotBlank() }
            method?.toCreditDebitDisplayName() ?: "Card"
        }

        PaymentCategory.QR_MPM -> "QR MPM"
        PaymentCategory.QR_CPM -> "QR CPM"
        null -> paymentMethodId
            ?.takeIf { it.isNotBlank() }
            ?.toCreditDebitDisplayName()
            .orEmpty()
    }
}

/**
 * Converts API-oriented payment method IDs into cashier-friendly labels.
 */
private fun String.toCreditDebitDisplayName(): String {
    return when (uppercase()) {
        "CREDIT" -> "Credit"
        "DEBIT" -> "Debit"
        "EBT" -> "EBT"
        "SNAP" -> "EBT SNAP"
        "BENEFIT" -> "EBT BENEFIT"
        else -> replace('_', ' ')
            .lowercase()
            .replaceFirstChar { it.uppercase() }
    }
}

// Preview functions for different states
@Preview(showBackground = true)
@Composable
fun TransactionProgressScreenPendingPreview() {
    TaplinkTheme {
        TransactionProgressScreenPreview(
            transactionType = "SALE",
            amount = BigDecimal("25.50"),
            status = TransactionStatus.PENDING,
            canNavigateBack = false,
            canRetry = false,
            showViewDetailsButton = false
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TransactionProgressScreenProcessingPreview() {
    TaplinkTheme {
        TransactionProgressScreenPreview(
            transactionType = "AUTH",
            amount = BigDecimal("100.00"),
            status = TransactionStatus.PROCESSING,
            canNavigateBack = false,
            canRetry = false,
            showViewDetailsButton = false
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TransactionProgressScreenSuccessPreview() {
    TaplinkTheme {
        TransactionProgressScreenPreview(
            transactionType = "SALE",
            amount = BigDecimal("45.75"),
            status = TransactionStatus.SUCCESS,
            canNavigateBack = true,
            canRetry = false,
            showViewDetailsButton = true
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TransactionProgressScreenFailedPreview() {
    TaplinkTheme {
        TransactionProgressScreenPreview(
            transactionType = "REFUND",
            amount = BigDecimal("30.00"),
            status = TransactionStatus.FAILED,
            canNavigateBack = true,
            canRetry = true,
            showViewDetailsButton = false,
            errorMessage = "Connection timeout. Please check your network connection."
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TransactionProgressScreenAbortedPreview() {
    TaplinkTheme {
        TransactionProgressScreenPreview(
            transactionType = "SALE",
            amount = BigDecimal("15.25"),
            status = TransactionStatus.FAILED,
            canNavigateBack = true,
            canRetry = false,
            showViewDetailsButton = false
        )
    }
}

/**
 * Preview helper composable
 * Creates a preview state for the TransactionProgressScreen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionProgressScreenPreview(
    transactionType: String,
    amount: BigDecimal,
    status: TransactionStatus,
    canNavigateBack: Boolean,
    canRetry: Boolean,
    showViewDetailsButton: Boolean,
    errorMessage: String = ""
) {
    val previewState = TransactionProgressState(
        transactionId = "TXN123456",
        transactionType = transactionType,
        amount = amount,
        status = status,
        isLoading = status == TransactionStatus.PENDING || status == TransactionStatus.PROCESSING,
        canNavigateBack = canNavigateBack,
        canRetry = canRetry,
        showViewDetailsButton = showViewDetailsButton,
        errorMessage = errorMessage
    )
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaction Progress") },
                navigationIcon = {
                    if (previewState.canNavigateBack) {
                        IconButton(onClick = {}) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }

                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Upper section: Transaction type and amount
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = previewState.transactionType,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = AmountFormatter.format(previewState.amount),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
            
            // Middle section: Transaction status
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when {
                    previewState.isPending() -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(64.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 6.dp
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = previewState.getStatusDisplayText(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                    
                    previewState.isSuccess() || previewState.isLocallyAccepted() -> {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(80.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = previewState.getStatusDisplayText(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                    
                    previewState.isFailed() -> {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(80.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = previewState.getStatusDisplayText(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        
                        if (previewState.errorMessage.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = previewState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 32.dp)
                            )
                        }
                    }
                }
            }
            
            // Lower section: Action buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (previewState.showViewDetailsButton) {
                        Button(
                            onClick = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "View Details",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    
                    if (previewState.canRetry) {
                        Button(
                            onClick = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Retry Transaction",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Convert a [TransactionProgressState] into a [SecondaryOrderState] suitable for
 * the customer-facing secondary display during the READY_TO_PAY settle phase.
 *
 * Mirrors the logic in MainScreen's [buildSecondaryOrderState] so that the
 * customer sees the same order-list format they saw while items were being added.
 *
 * Returns null when the transaction has no order items (fallback: ad carousel only).
 */
private fun buildSettleSecondaryOrderState(state: TransactionProgressState): SecondaryOrderState? {
    if (state.orderItems.isEmpty()) return null
    val lines = state.orderItems.map { item ->
        SecondaryOrderLine(
            name = item.product.name,
            quantity = item.quantity,
            unitPrice = item.product.price,
            subtotal = item.calculateSubtotal()
        )
    }
    val totalAmount = (state.orderTransaction ?: state.transaction)?.totalAmount
        ?: state.orderItems.fold(BigDecimal.ZERO) { acc, item -> acc + item.calculateSubtotal() }
    return SecondaryOrderState(
        lines = lines,
        totalAmount = totalAmount,
        totalItemCount = state.orderItems.sumOf { it.quantity },
        currency = "USD"
    )
}
