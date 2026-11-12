package com.sunmi.tapro.taplink.demo.ui.screens.list

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import com.sunmi.tapro.taplink.demo.ui.components.HistoryWorkspace
import com.sunmi.tapro.taplink.demo.ui.components.useHistoryTwoPanes
import com.sunmi.tapro.taplink.demo.ui.components.rememberHistorySelection
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistoryViewModel
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistorySection
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistoryIntent
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryType
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.BatchCloseInfo
import com.sunmi.tapro.taplink.demo.ui.components.MessageCard
import com.sunmi.tapro.taplink.demo.ui.components.OrderCard
import com.sunmi.tapro.taplink.demo.ui.components.PosDialog
import com.sunmi.tapro.taplink.demo.ui.components.QueryResultDialog
import com.sunmi.tapro.taplink.demo.util.AmountFormatter
import com.sunmi.tapro.taplink.demo.ui.screens.detail.TransactionDetailScreen
import com.sunmi.tapro.taplink.demo.ui.screens.list.components.EmptyState
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import com.sunmi.tapro.taplink.sdk.model.common.PaymentCategory

/**
 * Transaction List Screen - Toast POS style
 * 
 * Displays a list of orders with filtering and search capabilities.
 * Supports operations like query transaction, batch close, and standalone refund.
 * 
 * Following MVI pattern:
 * - Observes state from ViewModel
 * - Sends intents to ViewModel for user actions
 * - Handles navigation events
 * 
 * Design features:
 * - Order-centric layout (not transaction-centric)
 * - Compact spacing for receipt-like appearance
 * - Responsive button layout (vertical < 600dp, horizontal >= 600dp)
 * - Toast POS style visual hierarchy
 * 
 * @param viewModel Transaction List ViewModel
 * @param onNavigateToDetail Callback to navigate to transaction detail screen
 * @param onNavigateBack Callback to navigate back to main screen
 * @param onNavigateToProgress Callback to navigate to transaction progress screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    viewModel: TransactionListViewModel = viewModel(
        factory = TransactionListViewModelFactory(
            LocalContext.current.applicationContext as android.app.Application
        )
    ),
    onNavigateToDetail: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToProgress: (String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val connection by DependencyProvider.connectionManager.connectionState.collectAsStateWithLifecycle()
    val cloudConnected = (connection as? ConnectionState.Connected)?.mode == ConnectionMode.CLOUD
    val cloudHistory: CloudHistoryViewModel? = if (cloudConnected) viewModel(
        key = "cloud-history-${DependencyProvider.connectionManager.connectionGeneration}"
    ) else null
    var showBatches by rememberSaveable { mutableStateOf(false) }
    val historyState = cloudHistory?.state?.collectAsStateWithLifecycle()?.value
    fun openBatches() {
        if (cloudHistory != null) {
            showBatches = true
            cloudHistory.handle(CloudHistoryIntent.Select(CloudQueryType.PENDING_BATCHES))
        } else viewModel.handleIntent(TransactionListIntent.ShowBatchCloseDialog)
    }
    fun handleCloudIntent(intent: CloudHistoryIntent) {
        if (intent is CloudHistoryIntent.BatchOrders) {
            showBatches = false
            viewModel.handleIntent(TransactionListIntent.SelectCloudBatch(intent.batchNo))
        }
        cloudHistory?.handle(intent)
    }
    var topBarMenuExpanded by remember { mutableStateOf(false) }
    val split = useHistoryTwoPanes()
    val listScrollState = rememberLazyListState()
    var selection by rememberHistorySelection()
    val displayList = state.getDisplayList()

    LaunchedEffect(cloudConnected) { if (!cloudConnected) showBatches = false }

    val resolvedSelection = selection.resolve(
        displayList.map { it.primaryTransaction.transactionRequestId } +
            displayList.flatMap { order -> order.transactions.map { it.transactionRequestId } }, split)
    val activeSelectedId = resolvedSelection.selectedId
    LaunchedEffect(resolvedSelection) { selection = resolvedSelection }
    fun goBack() {
        when {
            showBatches -> {
                showBatches = false
                cloudHistory?.handle(CloudHistoryIntent.Select(CloudQueryType.TRANSACTIONS))
            }
            // Only a full-screen detail consumes Back; the two-pane list returns home.
            activeSelectedId != null && !split -> selection = resolvedSelection.close()
            else -> viewModel.handleIntent(TransactionListIntent.NavigateBack)
        }
    }
    BackHandler(enabled = showBatches || activeSelectedId != null, onBack = ::goBack)

    Scaffold(
        topBar = {
            if (split || activeSelectedId == null || showBatches) Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = { Text(if (showBatches) "Batches" else "Orders") },
                    navigationIcon = {
                        IconButton(onClick = rememberDebouncedClick { goBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                        val showCompactActions = !split || fontScale > 1.2f
                        if (!showCompactActions) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = rememberDebouncedClick { viewModel.handleIntent(TransactionListIntent.ShowQueryDialog) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Query", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = rememberDebouncedClick { openBatches() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    enabled = !state.isAnyOperationInProgress()
                                ) {
                                    Icon(Icons.Default.DoneAll, contentDescription = null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Batch", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = rememberDebouncedClick { viewModel.handleIntent(TransactionListIntent.ShowStandaloneRefundDialog) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Refund", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = rememberDebouncedClick { viewModel.handleIntent(TransactionListIntent.ShowClearAllDialog) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    enabled = state.transactions.isNotEmpty() && historyState?.loading != true
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        } else {
                            IconButton(onClick = { topBarMenuExpanded = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(
                                expanded = topBarMenuExpanded,
                                onDismissRequest = { topBarMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Query") },
                                    onClick = rememberDebouncedClick {
                                        topBarMenuExpanded = false
                                        viewModel.handleIntent(TransactionListIntent.ShowQueryDialog)
                                    },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (cloudConnected) "Batches" else "Batch close") },
                                    onClick = rememberDebouncedClick {
                                        topBarMenuExpanded = false
                                        openBatches()
                                    },
                                    enabled = !state.isAnyOperationInProgress(),
                                    leadingIcon = { Icon(Icons.Default.DoneAll, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Standalone refund") },
                                    onClick = rememberDebouncedClick {
                                        topBarMenuExpanded = false
                                        viewModel.handleIntent(TransactionListIntent.ShowStandaloneRefundDialog)
                                    },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Clear all") },
                                    onClick = rememberDebouncedClick {
                                        topBarMenuExpanded = false
                                        viewModel.handleIntent(TransactionListIntent.ShowClearAllDialog)
                                    },
                                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                                    enabled = state.transactions.isNotEmpty() && historyState?.loading != true
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.brandSurface,
                        titleContentColor = MaterialTheme.colorScheme.brandEmphasis
                    )
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding).consumeWindowInsets(padding)
        ) {
            @Composable
            fun ListContentColumn() {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listScrollState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (displayList.isEmpty()) {
                            item {
                                val isBatchFiltered = state.cloudBatchFilter != null
                                EmptyState(
                                    title = if (state.transactions.isEmpty()) "No orders yet" else "No matching orders",
                                    actionLabel = if (isBatchFiltered) "Clear batch filter" else null,
                                    onAction = if (isBatchFiltered) {
                                        { viewModel.handleIntent(TransactionListIntent.SelectCloudBatch(null)) }
                                    } else null,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        items(displayList, key = { it.orderId }) { orderGroup ->
                            val isSelected = orderGroup.transactions.any {
                                it.transactionRequestId == activeSelectedId
                            }
                            OrderCard(
                                orderGroup = orderGroup,
                                onTransactionClick = { transactionRequestId ->
                                    selection = resolvedSelection.select(transactionRequestId)
                                },
                                isSelected = isSelected,
                                selectedTransactionId = activeSelectedId,
                            )
                        }
                    }
                }
            }

            if (showBatches && historyState != null) {
                CloudHistorySection(
                    state = historyState,
                    onIntent = ::handleCloudIntent,
                    onCloseBatch = { viewModel.handleIntent(TransactionListIntent.ShowBatchCloseDialog) },
                    operationInProgress = state.isAnyOperationInProgress()
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    if (split || activeSelectedId == null) {
                        TransactionListControls(
                            selectedMode = state.connectionModeFilter,
                            unknownOnly = state.unknownModeOnly,
                            batchNo = state.cloudBatchFilter,
                            selectedFilter = state.selectedFilter,
                            cloudState = historyState?.takeIf { it.request.type == CloudQueryType.TRANSACTIONS },
                            onMode = { mode, unknown ->
                                viewModel.handleIntent(TransactionListIntent.SelectMode(mode, unknown))
                            },
                            onClearBatch = { viewModel.handleIntent(TransactionListIntent.SelectCloudBatch(null)) },
                            onFilter = { viewModel.handleIntent(TransactionListIntent.SelectFilter(it)) },
                            onCloudIntent = ::handleCloudIntent,
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        HistoryWorkspace(
                            selectedId = activeSelectedId,
                            listContent = { ListContentColumn() },
                            detailContent = { transactionId ->
                                TransactionDetailScreen(
                                    transactionId = transactionId,
                                    onNavigateBack = { selection = resolvedSelection.close() },
                                    onNavigateToProgress = onNavigateToProgress,
                                    embeddedInMasterDetail = split,
                                    onCloseDetail = { selection = resolvedSelection.close() },
                                )
                            },
                        )
                    }
                }
            }

            if (state.queryInProgress) CircularProgressIndicator(Modifier.align(Alignment.Center))

            // Message card overlay - floats on top
            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { viewModel.handleIntent(TransactionListIntent.DismissMessage) },
                    onAction = { action ->
                        when (action) {
                            MessageAction.RETRY -> {
                                viewModel.handleIntent(TransactionListIntent.RefreshTransactions)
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
    
    // Query Transaction Dialog
    if (state.showQueryDialog) {
        QueryTransactionDialog(
            transactions = state.transactions,
            onDismiss = { viewModel.handleIntent(TransactionListIntent.HideQueryDialog) },
            onQuery = { transactionId, requestId ->
                viewModel.handleIntent(
                    TransactionListIntent.QueryTransaction(
                        transactionId = transactionId,
                        requestId = requestId
                    )
                )
            }
        )
    }

    // Full detail query result dialog
    state.queriedPaymentResult?.let { result ->
        QueryResultDialog(
            result = result,
            onDismiss = { viewModel.handleIntent(TransactionListIntent.DismissQueryResultDialog) }
        )
    }
    
    // Batch Close Confirmation Dialog
    if (state.showBatchCloseDialog) {
        BatchCloseDialog(
            onDismiss = { viewModel.handleIntent(TransactionListIntent.HideBatchCloseDialog) },
            onConfirm = { printReceipt ->
                viewModel.handleIntent(TransactionListIntent.BatchClose(printReceipt))
            }
        )
    }

    if (state.showBatchCloseSafPendingDialog) {
        BatchCloseSafPendingDialog(
            message = state.batchCloseSafPendingMessage
                ?: "Pending offline transactions must be uploaded before batch close can continue.",
            onDismiss = {
                viewModel.handleIntent(TransactionListIntent.CancelBatchCloseSafUpload)
            },
            onConfirm = {
                viewModel.handleIntent(TransactionListIntent.ConfirmBatchCloseSafUpload)
            }
        )
    }
    
    // Batch Close Result Dialog (in-progress → success summary / failure)
    if (state.showBatchCloseResultDialog) {
        BatchCloseResultDialog(
            inProgress = state.batchCloseInProgress,
            batchNo = state.batchCloseResultBatchNo,
            result = state.batchCloseResult,
            error = state.batchCloseError,
            progressMessage = state.batchCloseProgressMessage,
            onDismiss = {
                val next = if (state.batchCloseError == null) CloudQueryType.CLOSED_BATCHES else CloudQueryType.PENDING_BATCHES
                viewModel.handleIntent(TransactionListIntent.DismissBatchCloseResult)
                cloudHistory?.handle(CloudHistoryIntent.Select(next))
            }
        )
    }

    // Standalone Refund Dialog
    if (state.showStandaloneRefundDialog) {
        StandaloneRefundDialog(
            onDismiss = { viewModel.handleIntent(TransactionListIntent.HideStandaloneRefundDialog) },
            onRefund = { amount, paymentCategory, cardNetworkType ->
                viewModel.handleIntent(
                    TransactionListIntent.StandaloneRefund(
                        amount = amount,
                        paymentCategory = paymentCategory,
                        cardNetworkType = cardNetworkType
                    )
                )
            }
        )
    }
    
    // Clear All Transactions Dialog
    if (state.showClearAllDialog) {
        ClearAllTransactionsDialog(
            transactionCount = state.transactions.size,
            onDismiss = { viewModel.handleIntent(TransactionListIntent.HideClearAllDialog) },
            onConfirm = { viewModel.handleIntent(TransactionListIntent.ClearAllTransactions) }
        )
    }

    // Handle navigation events
    LaunchedEffect(state.navigationEvent) {
        state.navigationEvent?.let { event ->
            when (event) {
                is TransactionListNavigationEvent.ToMain -> onNavigateBack()
                is TransactionListNavigationEvent.ToDetail -> onNavigateToDetail(event.transactionId)
                is TransactionListNavigationEvent.ToProgress -> onNavigateToProgress(event.transactionId)
            }
            viewModel.handleIntent(TransactionListIntent.ClearNavigationEvent)
        }
    }
}

/**
 * Query Transaction Dialog - POS style
 *
 * Dialog for querying a transaction by request ID or transaction ID
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueryTransactionDialog(
    transactions: List<com.sunmi.tapro.taplink.demo.model.Transaction>,
    onDismiss: () -> Unit,
    onQuery: (String, String) -> Unit
) {
    var transactionId by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf("") }
    var transactionIdExpanded by remember { mutableStateOf(false) }
    var requestIdExpanded by remember { mutableStateOf(false) }
    val transactionIdOptions = remember(transactions) {
        transactions.mapNotNull { it.transactionId?.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val requestIdOptions = remember(transactions) {
        transactions.map { it.transactionRequestId.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val canQuery = transactionId.isNotBlank() || requestId.isNotBlank()

    PosDialog(
        onDismissRequest = onDismiss,
        title = "Query Transaction",
        subtitle = "Enter either ID.",
        icon = Icons.Default.Search,
        iconTint = MaterialTheme.colorScheme.primary,
        iconBackgroundColor = MaterialTheme.colorScheme.primaryContainer,
        confirmText = "Query",
        onConfirm = {
            if (canQuery) {
                onQuery(transactionId, requestId)
            }
        },
        confirmEnabled = canQuery,
        dismissText = "Cancel",
        onDismiss = onDismiss
    ) {
        ExposedDropdownMenuBox(
            expanded = transactionIdExpanded,
            onExpandedChange = { transactionIdExpanded = !transactionIdExpanded }
        ) {
            OutlinedTextField(
                value = transactionId,
                onValueChange = { transactionId = it },
                label = { Text("Transaction ID") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = transactionIdExpanded) },
                shape = MaterialTheme.shapes.medium
            )
            ExposedDropdownMenu(
                expanded = transactionIdExpanded,
                onDismissRequest = { transactionIdExpanded = false }
            ) {
                transactionIdOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            transactionId = option
                            transactionIdExpanded = false
                        }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        ExposedDropdownMenuBox(
            expanded = requestIdExpanded,
            onExpandedChange = { requestIdExpanded = !requestIdExpanded }
        ) {
            OutlinedTextField(
                value = requestId,
                onValueChange = { requestId = it },
                label = { Text("Request ID") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = requestIdExpanded) },
                shape = MaterialTheme.shapes.medium
            )
            ExposedDropdownMenu(
                expanded = requestIdExpanded,
                onDismissRequest = { requestIdExpanded = false }
            ) {
                requestIdOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            requestId = option
                            requestIdExpanded = false
                        }
                    )
                }
            }
        }
    }
}

/**
 * Batch Close Dialog - POS style
 *
 * Confirmation dialog for batch close operation
 */
@Composable
private fun BatchCloseDialog(
    onDismiss: () -> Unit,
    onConfirm: (PrintReceipt) -> Unit
) {
    var selectedReceipt by remember { mutableStateOf(PrintReceipt.AUTO) }
    val receiptOptions = listOf(
        PrintReceipt.AUTO to "Use terminal batch report setting",
        PrintReceipt.BOTH to "Print total and detail",
        PrintReceipt.TOTAL to "Print total only",
        PrintReceipt.DETAIL to "Print detail only",
        PrintReceipt.NONE to "Do not print"
    )
    PosDialog(
        onDismissRequest = onDismiss,
        title = "Close this batch?",
        subtitle = "Closing the batch settles all pending transactions.",
        icon = Icons.Default.DoneAll,
        iconTint = MaterialTheme.colorScheme.secondary,
        iconBackgroundColor = MaterialTheme.colorScheme.secondaryContainer,
        confirmText = "Close Batch",
        onConfirm = { onConfirm(selectedReceipt) },
        dismissText = "Cancel",
        onDismiss = onDismiss
    ) {
        Column {
            receiptOptions.forEach { (receipt, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedReceipt == receipt,
                        onClick = { selectedReceipt = receipt }
                    )
                    Text(text = label)
                }
            }
        }
    }
}

@Composable
private fun BatchCloseSafPendingDialog(
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    PosDialog(
        onDismissRequest = onDismiss,
        title = "Upload SAF Pending Transactions?",
        subtitle = message,
        icon = Icons.Default.CloudUpload,
        iconTint = MaterialTheme.colorScheme.tertiary,
        iconBackgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
        confirmText = "Upload & Continue",
        onConfirm = onConfirm,
        dismissText = "Cancel",
        onDismiss = onDismiss
    )
}

/**
 * Batch Close Result Dialog - POS style.
 *
 * Opens immediately when batch close starts (showing a progress spinner) and is updated
 * in place once the result arrives: settlement summary on success, error on failure.
 */
@Composable
private fun BatchCloseResultDialog(
    inProgress: Boolean,
    batchNo: String?,
    result: BatchCloseInfo?,
    error: String?,
    progressMessage: String?,
    onDismiss: () -> Unit
) {
    PosDialog(
        onDismissRequest = { if (!inProgress) onDismiss() },
        title = when {
            inProgress -> "Closing Batch..."
            error != null -> "Batch Close Failed"
            else -> "Batch Closed"
        },
        subtitle = when {
            inProgress -> progressMessage
            error != null -> error
            result != null && result.totalCount == 0 -> "No transactions in this batch."
            else -> null
        },
        icon = when {
            inProgress -> null
            error != null -> Icons.Default.Error
            else -> Icons.Default.CheckCircle
        },
        iconTint = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        iconBackgroundColor = if (error != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        confirmText = "Done",
        onConfirm = onDismiss,
        confirmEnabled = !inProgress,
        // Single acknowledge button; no cancel while a result dialog is showing.
        dismissText = null
    ) {
        when {
            inProgress -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            result != null -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!batchNo.isNullOrBlank()) {
                        BatchCloseSummaryRow(label = "Batch No.", value = batchNo)
                    }
                    BatchCloseSummaryRow(label = "Transactions", value = result.totalCount.toString())
                    BatchCloseSummaryRow(label = "Total Amount", value = AmountFormatter.format(result.totalAmount))
                    BatchCloseSummaryRow(label = "Total Tip", value = AmountFormatter.format(result.totalTip))
                    BatchCloseSummaryRow(label = "Total Tax", value = AmountFormatter.format(result.totalTax))
                    BatchCloseSummaryRow(label = "Total Surcharge", value = AmountFormatter.format(result.totalSurchargeAmount))
                    BatchCloseSummaryRow(label = "Total Service Fee", value = AmountFormatter.format(result.totalServiceFee))
                    BatchCloseSummaryRow(label = "Cash Discount", value = AmountFormatter.format(result.cashDiscount))
                    if (result.closeTime.isNotBlank()) {
                        BatchCloseSummaryRow(label = "Close Time", value = result.closeTime)
                    }
                }
            }
        }
    }
}

/**
 * A single label/value row used inside the batch close result dialog.
 */
@Composable
private fun BatchCloseSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Standalone Refund Dialog - POS style
 *
 * Dialog for processing a standalone refund without referencing an original transaction
 */
@Composable
private fun StandaloneRefundDialog(
    onDismiss: () -> Unit,
    onRefund: (String, PaymentCategory, String?) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var selectedPaymentCategory by remember { mutableStateOf(PaymentCategory.CARD) }
    var selectedCardNetworkType by remember { mutableStateOf<String?>("CREDIT") }

    PosDialog(
        onDismissRequest = onDismiss,
        title = "Standalone Refund",
        subtitle = "This refund will not reference any original transaction",
        icon = Icons.Default.Refresh,
        iconTint = MaterialTheme.colorScheme.tertiary,
        iconBackgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
        confirmText = "Refund",
        onConfirm = {
            if (amount.isNotBlank()) {
                onRefund(amount, selectedPaymentCategory, selectedCardNetworkType)
            }
        },
        confirmEnabled = amount.isNotBlank(),
        dismissText = "Cancel",
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = amount,
            onValueChange = { newValue ->
                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                    amount = newValue
                }
            },
            label = { Text("Amount") },
            prefix = { Text("$") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Card network",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedPaymentCategory == PaymentCategory.CARD &&
                    selectedCardNetworkType == "CREDIT",
                onClick = {
                    selectedPaymentCategory = PaymentCategory.CARD
                    selectedCardNetworkType = "CREDIT"
                },
                label = { Text("Credit") }
            )
            FilterChip(
                selected = selectedPaymentCategory == PaymentCategory.CARD &&
                    selectedCardNetworkType == "DEBIT",
                onClick = {
                    selectedPaymentCategory = PaymentCategory.CARD
                    selectedCardNetworkType = "DEBIT"
                },
                label = { Text("Debit") }
            )
            FilterChip(
                selected = selectedPaymentCategory == PaymentCategory.CARD &&
                    selectedCardNetworkType == null,
                onClick = {
                    selectedPaymentCategory = PaymentCategory.CARD
                    selectedCardNetworkType = null
                },
                label = { Text("Auto") }
            )
            FilterChip(
                selected = selectedPaymentCategory == PaymentCategory.EBT,
                onClick = {
                    selectedPaymentCategory = PaymentCategory.EBT
                    selectedCardNetworkType = null
                },
                label = { Text("EBT") }
            )
        }
    }
}

/**
 * Clear All Transactions Dialog - POS style
 *
 * Confirmation dialog for clearing all transaction records
 */
@Composable
private fun ClearAllTransactionsDialog(
    transactionCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    PosDialog(
        onDismissRequest = onDismiss,
        title = "Clear all transactions?",
        subtitle = if (transactionCount == 1) "This permanently deletes 1 local transaction record."
            else "This permanently deletes $transactionCount local transaction records.",
        icon = Icons.Default.DeleteSweep,
        iconTint = MaterialTheme.colorScheme.error,
        iconBackgroundColor = MaterialTheme.colorScheme.errorContainer,
        confirmText = "Clear All",
        onConfirm = onConfirm,
        confirmColors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error
        ),
        dismissText = "Cancel",
        onDismiss = onDismiss
    )
}
