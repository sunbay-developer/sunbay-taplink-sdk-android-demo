package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.saf.ui.components.SafPageTitle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.demo.service.BatchCloseInfo
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.RestaurantRelatedTransactionType
import com.sunmi.tapro.taplink.saf.model.restaurantStatusDisplay
import com.sunmi.tapro.taplink.saf.ui.components.MessageCard
import com.sunmi.tapro.taplink.saf.ui.components.safStatusColor
import com.sunmi.tapro.taplink.saf.ui.components.useSafSplitLayout
import com.sunmi.tapro.taplink.saf.ui.screens.detail.RestaurantPaymentResultScreen
import com.sunmi.tapro.taplink.saf.util.AmountFormatter
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentChecksScreen(
    viewModel: RestaurantCheckoutViewModel,
    onBack: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecentChecksContent(state, viewModel::handleIntent, onBack, onOpenResult)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentChecksContent(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onBack: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val split = useSafSplitLayout()
    var menuExpanded by remember { mutableStateOf(false) }
    var showBatchCloseConfirmation by remember { mutableStateOf(false) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var selectedReceipt by remember { mutableStateOf(PrintReceipt.AUTO) }
    val canRunOperation = state.connectionState is ConnectionState.Connected &&
        !state.isPaying && !state.isBatchClosing && !state.isLoadingSafPending &&
        !state.showBatchCloseResultDialog

    // Landscape master-detail selection; ignored (and dropped) when the order disappears
    // (e.g. after Clear) or in portrait, where the detail opens via navigation.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeSelectedId = selectedId?.takeIf { id ->
        split && state.recentOrders.any { it.transactionRequestId == id }
    }

    BackHandler(onBack = onBack)
    BackHandler(enabled = activeSelectedId != null) { selectedId = null }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val count = state.recentOrders.size
                    SafPageTitle(if (count > 0) "Recent Checks ($count)" else "Recent Checks")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (split) {
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            enabled = canRunOperation,
                            onClick = { showBatchCloseConfirmation = true },
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Batch close")
                        }
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            enabled = canRunOperation,
                            onClick = {
                                onIntent(
                                    RestaurantCheckoutIntent.LoadSafPendingTransactions
                                )
                            },
                        ) {
                            if (state.isLoadingSafPending) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, Modifier.size(18.dp))
                            }
                            Spacer(Modifier.size(4.dp))
                            Text("Load SAF")
                        }
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            enabled = state.recentOrders.isNotEmpty() && canRunOperation,
                            onClick = { showClearConfirmation = true },
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Clear")
                        }
                    } else {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Batch close") },
                                    leadingIcon = {
                                        Icon(Icons.Default.DoneAll, contentDescription = null)
                                    },
                                    enabled = canRunOperation,
                                    onClick = {
                                        menuExpanded = false
                                        showBatchCloseConfirmation = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (state.isLoadingSafPending) {
                                                "Loading SAF..."
                                            } else {
                                                "Load SAF pending"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        if (state.isLoadingSafPending) {
                                            CircularProgressIndicator(
                                                Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(Icons.Default.Refresh, contentDescription = null)
                                        }
                                    },
                                    enabled = canRunOperation,
                                    onClick = {
                                        menuExpanded = false
                                        onIntent(
                                            RestaurantCheckoutIntent.LoadSafPendingTransactions
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Clear local transactions") },
                                    leadingIcon = {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                                    },
                                    enabled = state.recentOrders.isNotEmpty() && canRunOperation,
                                    onClick = {
                                        menuExpanded = false
                                        showClearConfirmation = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.recentOrders.isEmpty()) {
                EmptyRecentChecks(
                    isLoading = state.isLoadingSafPending,
                    onLoadSaf = {
                        onIntent(RestaurantCheckoutIntent.LoadSafPendingTransactions)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                RecentChecksMasterDetail(
                    split = split,
                    selectedId = activeSelectedId,
                    listContent = {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.recentOrders, key = { it.transactionRequestId }) { order ->
                                RecentCheckCard(
                                    order = order,
                                    selected = order.transactionRequestId == activeSelectedId,
                                ) {
                                    if (split) {
                                        // Toggle inline selection instead of navigating.
                                        selectedId = order.transactionRequestId.takeUnless {
                                            it == selectedId
                                        }
                                    } else {
                                        onOpenResult(order.transactionRequestId)
                                    }
                                }
                            }
                        }
                    },
                    detailContent = { id ->
                        RestaurantPaymentResultScreen(
                            transactionRequestId = id,
                            onNavigateBack = { selectedId = null },
                            embedded = true,
                            onClose = { selectedId = null },
                        )
                    },
                )
            }

            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = {
                        onIntent(RestaurantCheckoutIntent.DismissMessage)
                    },
                    onAction = { action ->
                        if (action == MessageAction.DISMISS) {
                            onIntent(RestaurantCheckoutIntent.DismissMessage)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                )
            }
        }
    }

    if (showBatchCloseConfirmation) {
        BatchCloseConfirmationDialog(
            selectedReceipt = selectedReceipt,
            onReceiptSelected = { selectedReceipt = it },
            onDismiss = { showBatchCloseConfirmation = false },
            onConfirm = {
                showBatchCloseConfirmation = false
                onIntent(RestaurantCheckoutIntent.BatchClose(selectedReceipt))
            },
        )
    }

    if (state.showBatchCloseSafPendingDialog) {
        AlertDialog(
            onDismissRequest = {
                onIntent(RestaurantCheckoutIntent.CancelBatchCloseSafUpload)
            },
            title = { Text("Tapro blocked batch close (317)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(state.batchCloseSafPendingMessage.orEmpty())
                    BatchCloseResponseDetails(state.batchCloseResponse)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onIntent(
                            RestaurantCheckoutIntent.ConfirmBatchCloseSafUpload
                        )
                    },
                ) {
                    Text("Upload & Continue")
                }
            },
            dismissButton = {
                OutlinedButton(
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    onClick = {
                        onIntent(
                            RestaurantCheckoutIntent.CancelBatchCloseSafUpload
                        )
                    },
                ) {
                    Text("Keep pending")
                }
            },
        )
    }

    if (state.showBatchCloseResultDialog) {
        BatchCloseResultDialog(
            inProgress = state.isBatchClosing,
            batchNo = state.batchCloseBatchNo,
            result = state.batchCloseResult,
            error = state.batchCloseError,
            progressMessage = state.batchCloseProgressMessage,
            response = state.batchCloseResponse,
            onDismiss = {
                onIntent(RestaurantCheckoutIntent.DismissBatchCloseResult)
            },
        )
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Clear local transactions?") },
            text = {
                Text(
                    "This removes locally stored transaction and SAF cache data. " +
                        "Terminal and cloud records are not affected."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmation = false
                        onIntent(
                            RestaurantCheckoutIntent.ClearRecentTransactions
                        )
                    },
                ) {
                    Text("Clear local data")
                }
            },
            dismissButton = {
                OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = { showClearConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun EmptyRecentChecks(
    isLoading: Boolean,
    onLoadSaf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("No recent checks", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        if (isLoading) {
            CircularProgressIndicator()
        } else {
            OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = onLoadSaf) {
                Icon(Icons.Default.Refresh, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                Text("Load SAF")
            }
        }
    }
}

@Composable
private fun RecentChecksMasterDetail(
    split: Boolean,
    selectedId: String?,
    listContent: @Composable () -> Unit,
    detailContent: @Composable (String) -> Unit,
) {
    if (!split) {
        // Portrait: the list fills the screen; taps navigate to the detail route.
        Box(modifier = Modifier.fillMaxSize()) { listContent() }
        return
    }
    Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(0.40f).fillMaxHeight()) { listContent() }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(modifier = Modifier.weight(0.60f).fillMaxHeight()) {
            if (selectedId == null) {
                // Empty state: icon + short label only.
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Default.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Select a transaction",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                detailContent(selectedId)
            }
        }
    }
}

@Composable
private fun RecentCheckCard(
    order: RestaurantOrderRecord,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val relatedTransactions = order.relatedTransactions.orEmpty()
    val display = restaurantStatusDisplay(order.status, order.safStatus)
    val statusColor = safStatusColor(display.status)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        order.tableName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        order.referenceOrderId,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    RestaurantAmount.formatCents(
                        order.finalTotalCents ?: order.estimatedTotalCents
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    contentColor = statusColor,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        display.title,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM,
                        DateFormat.SHORT,
                    ).format(Date(order.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (order.lineSummary.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    order.lineSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            display.safBadge?.let {
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    contentColor = statusColor,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (order.offlineApproved) Icons.Default.CloudOff else Icons.Default.CloudQueue,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            "SAF ${it.name}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (relatedTransactions.isNotEmpty()) {
                val refundCount = relatedTransactions.count {
                    it.type == RestaurantRelatedTransactionType.REFUND
                }
                val voidCount = relatedTransactions.count {
                    it.type == RestaurantRelatedTransactionType.VOID
                }
                Text(
                    buildList {
                        if (refundCount > 0) add(if (refundCount == 1) "1 refund" else "$refundCount refunds")
                        if (voidCount > 0) add(if (voidCount == 1) "1 void" else "$voidCount voids")
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Composable
private fun BatchCloseConfirmationDialog(
    selectedReceipt: PrintReceipt,
    onReceiptSelected: (PrintReceipt) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val receiptOptions = listOf(
        PrintReceipt.AUTO to "Use terminal batch report setting",
        PrintReceipt.BOTH to "Print total and detail",
        PrintReceipt.TOTAL to "Print total only",
        PrintReceipt.DETAIL to "Print detail only",
        PrintReceipt.NONE to "Do not print",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batch Close") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Send batch close to Tapro. The terminal checks pending SAF transactions " +
                        "and clears voided SAF records before settlement.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(6.dp))
                receiptOptions.forEach { (receipt, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selectedReceipt == receipt,
                                role = Role.RadioButton,
                                onClick = { onReceiptSelected(receipt) },
                            )
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selectedReceipt == receipt, onClick = null)
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Close Batch") }
        },
        dismissButton = {
            OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun BatchCloseResultDialog(
    inProgress: Boolean,
    batchNo: String?,
    result: BatchCloseInfo?,
    error: String?,
    progressMessage: String?,
    response: RestaurantBatchCloseResponse?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!inProgress) onDismiss() },
        title = {
            Text(
                when {
                    inProgress -> "Closing Batch..."
                    error != null -> "Batch Close Failed"
                    progressMessage != null -> "Batch Close Processing"
                    else -> "Batch Closed"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    inProgress -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        progressMessage?.takeIf(String::isNotBlank)?.let {
                            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    error != null -> Text(error)
                    progressMessage != null -> Text(progressMessage)
                    result == null -> Text("The terminal did not return a batch summary.")
                    result.totalCount == 0 -> Text("No transactions were settled in this batch.")
                    else -> {
                        batchNo?.takeIf(String::isNotBlank)?.let {
                            BatchCloseSummaryRow("Batch No.", it)
                        }
                        BatchCloseSummaryRow("Transactions", result.totalCount.toString())
                        BatchCloseSummaryRow("Total Amount", AmountFormatter.format(result.totalAmount))
                        BatchCloseSummaryRow("Total Tip", AmountFormatter.format(result.totalTip))
                        BatchCloseSummaryRow("Total Tax", AmountFormatter.format(result.totalTax))
                        BatchCloseSummaryRow(
                            "Total Surcharge",
                            AmountFormatter.format(result.totalSurchargeAmount),
                        )
                        BatchCloseSummaryRow(
                            "Total Service Fee",
                            AmountFormatter.format(result.totalServiceFee),
                        )
                        BatchCloseSummaryRow(
                            "Cash Discount",
                            AmountFormatter.format(result.cashDiscount),
                        )
                        result.closeTime.takeIf(String::isNotBlank)?.let {
                            BatchCloseSummaryRow("Close Time", it)
                        }
                    }
                }
                BatchCloseResponseDetails(response)
            }
        },
        confirmButton = {
            TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = onDismiss, enabled = !inProgress) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun BatchCloseResponseDetails(response: RestaurantBatchCloseResponse?) {
    if (response == null) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Batch request", style = MaterialTheme.typography.labelLarge)
        Text("Request ID: ${response.transactionRequestId}", style = MaterialTheme.typography.bodySmall)
        response.terminalSn?.let { Text("Terminal: $it", style = MaterialTheme.typography.bodySmall) }
        if (response.code != null) Text("Latest batch response", style = MaterialTheme.typography.labelLarge)
        response.code?.let { Text("Response code: $it") }
        response.message?.takeIf(String::isNotBlank)?.let { Text(it) }
        response.transactionStatus?.let { Text("Transaction status: $it") }
        response.transactionResultCode?.let { Text("Transaction result code: $it") }
        response.transactionResultMsg?.takeIf(String::isNotBlank)?.let { Text(it) }
        response.safPendingSummary?.let {
            Text("Pending SAF: ${it.pendingCount}")
            Text("Pending amount: ${SafAmountFormatter.centsToUsdCurrency(it.totalAmount)}")
            Text("Reception unknown: ${it.receiveUnknownCount}")
        }
    }
}

@Composable
private fun BatchCloseSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
