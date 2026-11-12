package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import androidx.compose.material3.TopAppBarDefaults
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.saf.ui.components.SafPageTitle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import com.sunmi.tapro.taplink.demo.ui.components.HistoryWorkspace
import com.sunmi.tapro.taplink.demo.ui.components.useHistoryTwoPanes
import com.sunmi.tapro.taplink.demo.ui.components.rememberHistorySelection
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.sunmi.tapro.taplink.saf.ui.screens.detail.RestaurantPaymentResultScreen
import com.sunmi.tapro.taplink.saf.util.AmountFormatter
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import com.sunmi.tapro.taplink.demo.ui.components.PosDialog
import com.sunmi.tapro.taplink.demo.ui.components.QueryResultDialog
import com.sunmi.tapro.taplink.saf.model.DiningMode
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick
import java.text.SimpleDateFormat
import java.util.Locale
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
    detailContent: @Composable (String, Boolean, () -> Unit) -> Unit = { id, embedded, back ->
        RestaurantPaymentResultScreen(transactionRequestId = id, onNavigateBack = back, embedded = embedded)
    },
) {
    val split = useHistoryTwoPanes()
    val listScrollState = rememberLazyListState()
    var menuExpanded by remember { mutableStateOf(false) }
    var showBatchCloseConfirmation by remember { mutableStateOf(false) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var selectedReceipt by remember { mutableStateOf(PrintReceipt.AUTO) }
    val canRunOperation = state.connectionState is ConnectionState.Connected &&
        !state.isPaying && !state.isBatchClosing && !state.isLoadingSafPending &&
        !state.showBatchCloseResultDialog

    var selection by rememberHistorySelection()
    val resolvedSelection = selection.resolve(state.recentOrders.map { it.transactionRequestId }, split)
    val activeSelectedId = resolvedSelection.selectedId
    LaunchedEffect(resolvedSelection) { selection = resolvedSelection }
    fun goBack() {
        if (activeSelectedId != null && !split) selection = resolvedSelection.close() else onBack()
    }
    BackHandler(onBack = ::goBack)
    Scaffold(
        topBar = {
            if (split || activeSelectedId == null) TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.brandSurface),
                title = {
                    val count = state.recentOrders.size
                    SafPageTitle(if (count > 0) "Recent Checks ($count)" else "Recent Checks")
                },
                navigationIcon = {
                    IconButton(onClick = ::goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (split) {
                        TextButton(
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            enabled = canRunOperation,
                            onClick = { onIntent(RestaurantCheckoutIntent.ShowQueryDialog) },
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Query")
                        }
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
                                    text = { Text("Query transaction") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null)
                                    },
                                    enabled = canRunOperation,
                                    onClick = {
                                        menuExpanded = false
                                        onIntent(RestaurantCheckoutIntent.ShowQueryDialog)
                                    },
                                )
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
                .padding(padding).consumeWindowInsets(padding),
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
                HistoryWorkspace(
                    selectedId = activeSelectedId,
                    listContent = {
                        val orderNumberMap = remember(state.recentOrders) {
                            state.recentOrders.sortedBy { it.createdAt }
                                .mapIndexed { index, order -> order.transactionRequestId to (index + 1) }
                                .toMap()
                        }
                        LazyColumn(
                            state = listScrollState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.recentOrders, key = { it.transactionRequestId }) { order ->
                                RecentCheckCard(
                                    order = order,
                                    orderNumber = orderNumberMap[order.transactionRequestId] ?: 1,
                                    selected = order.transactionRequestId == activeSelectedId,
                                    compact = split,
                                    onTransactionClick = { txId ->
                                        if (split) {
                                            selection = resolvedSelection.select(txId)
                                        } else {
                                            onOpenResult(txId)
                                        }
                                    }
                                )
                            }
                        }
                    },
                    detailContent = { id ->
                        detailContent(id, split) { selection = resolvedSelection.close() }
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

    if (state.showQueryDialog) {
        RecentChecksQueryDialog(
            onDismiss = { onIntent(RestaurantCheckoutIntent.HideQueryDialog) },
            onQuery = { txId, reqId ->
                onIntent(RestaurantCheckoutIntent.QueryTransaction(txId, reqId))
            }
        )
    }

    state.queriedPaymentResult?.let { result ->
        QueryResultDialog(
            result = result,
            onDismiss = { onIntent(RestaurantCheckoutIntent.DismissQueryResultDialog) }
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
internal fun RecentCheckCard(
    order: RestaurantOrderRecord,
    orderNumber: Int,
    selected: Boolean = false,
    compact: Boolean = false,
    onTransactionClick: (String) -> Unit,
) {
    val relatedTransactions = order.relatedTransactions.orEmpty()
    val totalTransactions = 1 + relatedTransactions.size
    var isExpanded by rememberSaveable(order.transactionRequestId) { mutableStateOf(false) }

    val display = restaurantStatusDisplay(order.status, order.safStatus)
    val statusColor = safStatusColor(display.status)

    val onCardClick = {
        if (totalTransactions == 1) {
            onTransactionClick(order.transactionRequestId)
        } else {
            isExpanded = !isExpanded
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
            .clickable(onClick = rememberDebouncedClick(onClick = onCardClick)),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(durationMillis = 200))
                .padding(16.dp)
        ) {
            // Header Row: #1 (count) · Table 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#$orderNumber" +
                        (if (totalTransactions > 1) " ($totalTransactions)" else "") +
                        " · ${order.tableName}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.brandEmphasis
                    )
                }
                if (totalTransactions > 1) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse transactions" else "Expand transactions"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Amount and Status Badge Row (aligned with OrderCard)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = RestaurantAmount.formatCents(
                        order.finalTotalCents ?: order.estimatedTotalCents
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.brandEmphasis else MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    contentColor = statusColor,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = display.title,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Metadata row: DineIn / Takeout · Auto/Online · Time
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(order.updatedAt))
            val diningStr = if (order.diningMode == DiningMode.DINE_IN) "Dine In" else "Takeout"
            Text(
                text = "$diningStr · ${order.saleMode.displayName} · $timeStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // SAF badge if any
            display.safBadge?.let { badge ->
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    contentColor = statusColor,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (order.offlineApproved) Icons.Default.CloudOff else Icons.Default.CloudQueue,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "SAF ${badge.name}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!compact && order.lineSummary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = order.lineSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Expanded transactions list (when order has multiple transactions)
            AnimatedVisibility(
                visible = isExpanded && totalTransactions > 1,
                enter = expandVertically(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // 1. Primary Transaction (SALE)
                    SafTransactionRow(
                        title = "Sale (Primary)",
                        statusText = display.title,
                        statusColor = statusColor,
                        amountText = RestaurantAmount.formatCents(order.finalTotalCents ?: order.estimatedTotalCents),
                        timeText = timeStr,
                        onClick = rememberDebouncedClick { onTransactionClick(order.transactionRequestId) }
                    )

                    // 2. Related Transactions (REFUND / VOID)
                    relatedTransactions.forEach { related ->
                        Spacer(modifier = Modifier.height(6.dp))
                        val relDisplay = restaurantStatusDisplay(related.status, null)
                        val relColor = safStatusColor(relDisplay.status)
                        val relTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(related.updatedAt))
                        val relTypeTitle = when (related.type) {
                            RestaurantRelatedTransactionType.REFUND -> "Refund"
                            RestaurantRelatedTransactionType.VOID -> "Void"
                        }
                        val relAmount = related.amountCents?.let { RestaurantAmount.formatCents(it) } ?: "-"

                        SafTransactionRow(
                            title = relTypeTitle,
                            statusText = relDisplay.title,
                            statusColor = relColor,
                            amountText = relAmount,
                            timeText = relTime,
                            onClick = rememberDebouncedClick { onTransactionClick(related.transactionRequestId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafTransactionRow(
    title: String,
    statusText: String,
    statusColor: androidx.compose.ui.graphics.Color,
    amountText: String,
    timeText: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = amountText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = statusColor.copy(alpha = 0.12f),
                contentColor = statusColor,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = statusText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RecentChecksQueryDialog(
    onDismiss: () -> Unit,
    onQuery: (String, String) -> Unit,
) {
    var transactionId by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf("") }
    val canQuery = transactionId.isNotBlank() || requestId.isNotBlank()

    PosDialog(
        onDismissRequest = onDismiss,
        title = "Query Transaction",
        subtitle = "Search by Transaction ID or Request ID",
        icon = Icons.Default.Search,
        confirmText = "Query",
        onConfirm = {
            if (canQuery) {
                onQuery(transactionId, requestId)
            }
        },
        confirmEnabled = canQuery,
        dismissText = "Cancel",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = requestId,
                onValueChange = { requestId = it },
                label = { Text("Transaction Request ID") },
                placeholder = { Text("e.g. SAF...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = transactionId,
                onValueChange = { transactionId = it },
                label = { Text("Transaction ID (Nexus SN)") },
                placeholder = { Text("Optional if Request ID provided") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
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
