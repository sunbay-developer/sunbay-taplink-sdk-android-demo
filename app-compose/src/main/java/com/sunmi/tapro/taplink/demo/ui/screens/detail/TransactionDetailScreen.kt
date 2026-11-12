package com.sunmi.tapro.taplink.demo.ui.screens.detail

import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.ui.components.observeTerminals
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.ui.components.MessageCard
import com.sunmi.tapro.taplink.demo.ui.components.PosDialog
import com.sunmi.tapro.taplink.demo.ui.components.QueryResultDialog
import com.sunmi.tapro.taplink.demo.ui.screens.detail.components.TransactionHeader
import com.sunmi.tapro.taplink.demo.ui.screens.detail.components.OrderInfoSection
import com.sunmi.tapro.taplink.demo.ui.screens.detail.components.PaymentInfoSection
import com.sunmi.tapro.taplink.demo.ui.screens.detail.components.CardInfoSection
import com.sunmi.tapro.taplink.demo.ui.screens.detail.components.OperationPanel
import com.sunmi.tapro.taplink.demo.ui.screens.detail.components.SignatureSection
import com.sunmi.tapro.taplink.demo.ui.screens.detail.table.TransactionDetailTableScreen
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.AmountFormatter
import java.text.SimpleDateFormat
import java.util.*

/**
 * Transaction Detail Screen - Toast POS style
 *
 * Displays complete order information in receipt-like format.
 * Follows MVI pattern with TransactionDetailViewModel for state management.
 *
 * Features:
 * - Order header with prominent amount and status
 * - Order details in compact receipt format
 * - Payment breakdown with clear hierarchy
 * - Card information (collapsible)
 * - Available follow-up operations
 * - Optimized for portrait mode with smooth scrolling
 *
 * Design features:
 * - Toast POS style visual hierarchy
 * - Compact spacing (6-8dp between sections)
 * - Receipt-like information display
 * - Clear visual grouping with cards
 *
 * @param transactionId Transaction ID to display
 * @param onNavigateBack Callback to navigate back
 * @param onNavigateToProgress Callback to navigate to progress screen for follow-up operations
 * @param embeddedInMasterDetail When true, renders the detail body with close in its transaction header
 * @param onCloseDetail When embedded, called when user closes the detail panel
 * @param viewModel ViewModel instance (injected via factory)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailScreen(
    transactionId: String,
    onNavigateBack: () -> Unit,
    onNavigateToProgress: (String) -> Unit,
    embeddedInMasterDetail: Boolean = false,
    onCloseDetail: () -> Unit = {},
    viewModel: TransactionDetailViewModel = viewModel(
        key = "order-detail-$transactionId",
        factory = TransactionDetailViewModelFactory(
            context = LocalContext.current
        )
    )
) {
    val state by viewModel.state.collectAsState()

    // Load transaction on first composition
    LaunchedEffect(transactionId) {
        viewModel.handleIntent(TransactionDetailIntent.LoadTransaction(transactionId))
    }

    // Handle navigation events
    LaunchedEffect(state.navigationEvent) {
        state.navigationEvent?.let { event ->
            when (event) {
                is TransactionDetailNavigationEvent.Back ->
                    if (embeddedInMasterDetail) onCloseDetail() else onNavigateBack()

                is TransactionDetailNavigationEvent.ToProgress -> onNavigateToProgress(event.transactionId)
            }
            viewModel.handleIntent(TransactionDetailIntent.ClearNavigationEvent)
        }
    }

    val topBar: @Composable () -> Unit = {
        TopAppBar(
            title = { Text("Order Details") },
            navigationIcon = {
                IconButton(
                    onClick = rememberDebouncedClick {
                        viewModel.handleIntent(TransactionDetailIntent.NavigateBack)
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            )
        )
    }

    if (embeddedInMasterDetail) {
        TransactionDetailScreenContent(state, viewModel, onCloseDetail)
    } else {
        Scaffold(topBar = topBar) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                TransactionDetailScreenContent(state, viewModel)
            }
        }
    }

    // Operation input dialog
    if (state.showOperationDialog && state.currentOperationType != null) {
        OperationInputDialog(
            operationType = state.currentOperationType!!,
            onDismiss = { viewModel.handleIntent(TransactionDetailIntent.HideOperationDialog) },
            onConfirm = { amount, tipAmount, taxAmount, surchargeAmount, requestCount ->
                viewModel.handleIntent(
                    TransactionDetailIntent.ConfirmOperation(
                        operationType = state.currentOperationType!!,
                        amount = amount,
                        tipAmount = tipAmount,
                        taxAmount = taxAmount,
                        surchargeAmount = surchargeAmount,
                        requestCount = requestCount
                    )
                )
            }
        )
    }

    if (state.showSafVoidConfirmation) {
        AlertDialog(
            onDismissRequest = {
                viewModel.handleIntent(TransactionDetailIntent.DismissSafVoidConfirmation)
            },
            title = { Text("Void pending SAF transaction?") },
            text = {
                Text(
                    "This removes the locally pending transaction before upload.\n\n" +
                        "Transaction request ID: ${state.transaction?.transactionRequestId.orEmpty()}"
                )
            },
            confirmButton = {
                Button(
                    onClick = rememberDebouncedClick {
                        viewModel.handleIntent(TransactionDetailIntent.ConfirmVoidSafTransaction)
                    }
                ) {
                    Text("Void transaction")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = rememberDebouncedClick {
                        viewModel.handleIntent(TransactionDetailIntent.DismissSafVoidConfirmation)
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    state.queriedPaymentResult?.let { result ->
        QueryResultDialog(
            result = result,
            onDismiss = { viewModel.handleIntent(TransactionDetailIntent.DismissQueryResultDialog) }
        )
    }
}

@Composable
private fun TransactionDetailScreenContent(
    state: TransactionDetailState,
    viewModel: TransactionDetailViewModel,
    onCloseDetail: (() -> Unit)? = null,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.isLoading -> {
                // Loading indicator
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            state.transaction != null -> {
                // Transaction details content
                TransactionDetailContent(
                    state = state,
                    onPerformOperation = { operationType ->
                        viewModel.handleIntent(
                            TransactionDetailIntent.PerformOperation(
                                operationType
                            )
                        )
                    },
                    onDismissMessage = {
                        viewModel.handleIntent(TransactionDetailIntent.DismissMessage)
                    },
                    onQueryTransaction = {
                        viewModel.handleIntent(TransactionDetailIntent.QueryTransaction)
                    },
                    onIntent = viewModel::handleIntent,
                    onCloseDetail = onCloseDetail,
                    terminalSelector = {
                        val transaction = state.transaction
                        if (transaction.terminalSn != null || DependencyProvider.paymentService === DependencyProvider.taplinkPaymentService) {
                            FollowUpTerminalSelector(state) { sn ->
                                viewModel.handleIntent(TransactionDetailIntent.SelectFollowUpTerminal(sn))
                            }
                        }
                    },
                )
            }

            else -> {
                // Error state - no order found
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Order not found",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = rememberDebouncedClick { viewModel.handleIntent(TransactionDetailIntent.NavigateBack) }) {
                        Text("Go Back")
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowUpTerminalSelector(state: TransactionDetailState, select: (String?) -> Unit) {
    val devices = observeTerminals().terminals
    var expanded by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    val original = state.transaction?.terminalSn ?: "SDK default"
    Box {
        TextButton(onClick = { DependencyProvider.terminalDirectory.refresh(); expanded = true }, enabled = !state.isQuerying) {
            Text("Follow-up terminal: ${state.followUpSnOverride ?: original}", modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Original · $original") }, onClick = {
                select(null)
                expanded = false
            })
            devices.filter { it.terminalSn != state.transaction?.terminalSn }.forEach { device ->
                DropdownMenuItem(text = { Text(device.terminalSn) }, onClick = {
                    select(device.terminalSn)
                    expanded = false
                })
            }
            DropdownMenuItem(text = { Text("Enter a test SN…") }, onClick = {
                input = state.followUpSnOverride.orEmpty()
                expanded = false
                custom = true
            })
        }
    }
    if (custom) {
        AlertDialog(onDismissRequest = { custom = false }, title = { Text("Test terminal SN") },
            text = { OutlinedTextField(value = input, onValueChange = { input = it },
                label = { Text("Terminal SN") }, singleLine = true) },
            confirmButton = { TextButton(enabled = input.isNotBlank(), onClick = {
                select(input.trim())
                custom = false
            }) { Text("Use SN") } },
            dismissButton = { TextButton(onClick = { custom = false }) { Text("Cancel") } })
    }
}

/**
 * Transaction detail content - Toast POS style
 *
 * Portrait: single column, vertical scroll.
 * Landscape: compact header at top, then two columns in one scroll with divider.
 */
@Composable
internal fun TransactionDetailContent(
    state: TransactionDetailState,
    onPerformOperation: (TransactionType) -> Unit,
    onDismissMessage: () -> Unit,
    onQueryTransaction: () -> Unit,
    onIntent: (TransactionDetailIntent) -> Unit,
    terminalSelector: @Composable () -> Unit,
    onCloseDetail: (() -> Unit)? = null,
) {
    val transaction = state.transaction ?: return
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (com.sunmi.tapro.taplink.demo.ui.utils.historyUsesTwoPanes(maxWidth.value, fontScale)) {
            TransactionDetailTableScreen(
                terminalSelector = terminalSelector,
                onCloseDetail = onCloseDetail,
                transaction = transaction,
                orderItems = state.orderItems,
                isCardInfoExpanded = state.isCardInfoExpanded,
                availableOperations = state.availableOperations,
                isLoading = state.isLoading,
                isQuerying = state.isQuerying,
                canManagePendingSaf = state.canManagePendingSaf(),
                isSafOperationInProgress = state.isSafOperationInProgress,
                labelOverrides = buildTipLabelOverride(transaction),
                onToggleCardInfo = {
                    onIntent(TransactionDetailIntent.ToggleCardInfoExpanded)
                },
                onPerformOperation = onPerformOperation,
                onQueryTransaction = onQueryTransaction,
                onUploadSaf = {
                    onIntent(TransactionDetailIntent.UploadSafTransaction)
                },
                onVoidSaf = {
                    onIntent(TransactionDetailIntent.RequestVoidSafTransaction)
                },
                orderNumber = state.orderNumber?.toString()
            )
        } else {
            val compactHeader = maxWidth >= 480.dp && fontScale <= 1.3f
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionHeader(
                    transaction = transaction,
                    compact = compactHeader,
                    orderNumber = state.orderNumber?.toString(),
                    onClose = onCloseDetail
                )

                OrderInfoSection(
                    transaction = transaction,
                    orderItems = state.orderItems,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                PaymentInfoSection(
                    transaction = transaction,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                CardInfoSection(
                    transaction = transaction,
                    isExpanded = state.isCardInfoExpanded,
                    onToggleExpanded = { onIntent(TransactionDetailIntent.ToggleCardInfoExpanded) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                SignatureSection(
                    receiptJson = transaction.receiptJson,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // Only show OperationPanel if there are operations or query button
                val shouldShowOperations = state.availableOperations.isNotEmpty() ||
                                          state.canManagePendingSaf() ||
                                          transaction.type != TransactionType.BATCH_CLOSE
                if (shouldShowOperations) {
                    OperationPanel(
                        terminalSelector = terminalSelector,
                        availableOperations = state.availableOperations,
                        isQuerying = state.isQuerying,
                        isEnabled = !state.isLoading && !state.isQuerying,
                        showQueryButton = transaction.type != TransactionType.BATCH_CLOSE,
                        labelOverrides = buildTipLabelOverride(transaction),
                        onPerformOperation = onPerformOperation,
                        onQueryClick = onQueryTransaction,
                        showSafActions = state.canManagePendingSaf(),
                        isSafOperationInProgress = state.isSafOperationInProgress,
                        onUploadSaf = {
                            onIntent(TransactionDetailIntent.UploadSafTransaction)
                        },
                        onVoidSaf = {
                            onIntent(TransactionDetailIntent.RequestVoidSafTransaction)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // Message card overlay - floats on top
        state.message?.let { message ->
            MessageCard(
                message = message,
                onDismiss = onDismissMessage,
                onAction = { action ->
                    when (action) {
                        MessageAction.RETRY -> {
                            // Retry logic handled by ViewModel
                        }
                        else -> {}
                    }
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            )
        }
    }
}

/**
 * Build label override map for TIP_ADJUST button.
 * Shows "Add Tip" when no tip exists, "Tip Adjust" when tip already present.
 */
private fun buildTipLabelOverride(transaction: com.sunmi.tapro.taplink.demo.model.Transaction): Map<TransactionType, String> {
    val hasTip = transaction.tipAmount != null && transaction.tipAmount > java.math.BigDecimal.ZERO
    return mapOf(TransactionType.TIP_ADJUST to if (hasTip) "Tip Adjust" else "Add Tip")
}

/**
 * Operation input dialog - POS style
 * For operations that require amount input (REFUND, TIP_ADJUST, etc.)
 * POST_AUTH shows additional fields for tip, tax, and surcharge amounts.
 */
@Composable
private fun OperationInputDialog(
    operationType: TransactionType,
    onDismiss: () -> Unit,
    onConfirm: (
        amount: String,
        tipAmount: String?,
        taxAmount: String?,
        surchargeAmount: String?,
        requestCount: Int
    ) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var tipAmount by remember { mutableStateOf("") }
    var taxAmount by remember { mutableStateOf("") }
    var surchargeAmount by remember { mutableStateOf("") }
    var requestCount by remember { mutableStateOf("1") }
    val isPostAuth = operationType == TransactionType.POST_AUTH
    val isRefund = operationType == TransactionType.REFUND
    val amountRegex = remember { Regex("^\\d*\\.?\\d{0,2}$") }
    val parsedRequestCount = requestCount.toIntOrNull()
    val isRequestCountValid = !isRefund || parsedRequestCount in 1..10

    PosDialog(
        onDismissRequest = onDismiss,
        title = operationType.displayName(),
        subtitle = if (isRefund) "Each request refunds the entered amount against this order." else null,
        confirmText = "Confirm",
        onConfirm = {
            onConfirm(
                amount,
                tipAmount.takeIf { isPostAuth && it.isNotBlank() },
                taxAmount.takeIf { isPostAuth && it.isNotBlank() },
                surchargeAmount.takeIf { isPostAuth && it.isNotBlank() },
                parsedRequestCount ?: 1
            )
        },
        confirmEnabled = amount.isNotBlank() && isRequestCountValid,
        dismissText = "Cancel",
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = amount,
            onValueChange = { if (it.isEmpty() || it.matches(amountRegex)) amount = it },
            label = { Text(if (isPostAuth) "Completion amount" else "Amount") },
            prefix = { Text("$") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium
        )
        if (isRefund) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = requestCount,
                onValueChange = { value ->
                    if (value.length <= 2 && value.all(Char::isDigit)) {
                        requestCount = value
                    }
                },
                label = { Text("Refund request count") },
                supportingText = {
                    Text("1–10 requests, each with a unique request ID.")
                },
                isError = requestCount.isNotEmpty() && !isRequestCountValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
        }
        if (isPostAuth) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = tipAmount,
                onValueChange = { if (it.isEmpty() || it.matches(amountRegex)) tipAmount = it },
                label = { Text("Tip (optional)") },
                prefix = { Text("$") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = taxAmount,
                onValueChange = { if (it.isEmpty() || it.matches(amountRegex)) taxAmount = it },
                label = { Text("Tax (optional)") },
                prefix = { Text("$") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = surchargeAmount,
                onValueChange = { if (it.isEmpty() || it.matches(amountRegex)) surchargeAmount = it },
                label = { Text("Surcharge (optional)") },
                prefix = { Text("$") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
        }
    }
}
