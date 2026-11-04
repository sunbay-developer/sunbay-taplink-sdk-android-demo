package com.sunmi.tapro.taplink.saf.ui.screens.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import com.sunmi.tapro.taplink.saf.ui.utils.rememberScreenConfig
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus
import com.sunmi.tapro.taplink.saf.model.RestaurantRelatedTransaction
import com.sunmi.tapro.taplink.saf.model.displayText
import com.sunmi.tapro.taplink.saf.model.dollarsToCentsExactOrNull
import com.sunmi.tapro.taplink.saf.model.resolvedBaseAmount
import com.sunmi.tapro.taplink.saf.model.resolvedTransactionAmount
import com.sunmi.tapro.taplink.saf.model.toRestaurantPaymentAmounts
import com.sunmi.tapro.taplink.saf.ui.components.MessageCard
import com.sunmi.tapro.taplink.saf.ui.components.LoadingButton
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter
import java.math.BigDecimal
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantPaymentResultScreen(
    transactionRequestId: String,
    onNavigateBack: () -> Unit,
    embedded: Boolean = false,
    onClose: () -> Unit = {},
    viewModel: SafTransactionDetailViewModel = viewModel(
        // Keyed so that switching the selected transaction in the master-detail pane
        // creates a fresh ViewModel instead of reusing the previous one.
        key = "saf-detail-$transactionRequestId",
        factory = SafTransactionDetailViewModelFactory(
            application = LocalContext.current.applicationContext as android.app.Application,
            transactionRequestId = transactionRequestId,
        )
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onIntent = viewModel::handleIntent
    var showRefundDialog by remember { mutableStateOf(false) }
    var showVoidConfirmation by remember { mutableStateOf(false) }
    val order = state.restaurantOrder
    val transaction = state.transaction
    val latestResult = state.latestPaymentResult
    val latestAmounts = latestResult?.amount?.toRestaurantPaymentAmounts(latestResult.tipAmount)
    val orderAmountCents = latestAmounts?.orderAmountCents
        ?: transaction?.resolvedBaseAmount()?.toLong()
        ?: order?.subtotalCents
    val taxAmountCents = latestAmounts?.taxAmountCents ?: order?.taxCents
    val tipAmountCents = latestAmounts?.tipAmountCents
        ?: latestResult?.tipAmount?.dollarsToCentsExactOrNull()
        ?: transaction?.tipAmount?.toLong()
        ?: order?.tipCents
    val transactionAmountCents = latestAmounts?.transactionAmountCents
        ?: transaction?.resolvedTransactionAmount()?.toLong()
        ?: order?.finalTotalCents
        ?: order?.estimatedTotalCents

    // The embedded pane is only ~60% wide, so it stays single-column even on landscape screens.
    val landscape = rememberScreenConfig().isLandscape && !embedded

    // Each card is a lambda so portrait (stacked LazyColumn) and landscape (two columns)
    // share the exact same content; optional cards render nothing when data is missing.
    val statusCard: @Composable () -> Unit = {
        TransactionStatusCard(
            orderStatus = order?.status,
            safStatus = transaction?.safStatus ?: order?.safStatus,
            transactionStatus = latestResult?.transactionStatus,
            totalAmountCents = transactionAmountCents,
            updatedAt = order?.updatedAt
                ?: transaction?.finalResultAt
                ?: transaction?.receivedAt
                ?: transaction?.createTime,
            compact = landscape || embedded,
            offlineApproved = order?.offlineApproved == true,
        )
    }
    val amountCard: @Composable () -> Unit = {
        AmountBreakdownCard(
            orderAmountCents = orderAmountCents,
            taxAmountCents = taxAmountCents,
            tipAmountCents = tipAmountCents,
            transactionAmountCents = transactionAmountCents,
        )
    }
    val orderCard: @Composable () -> Unit = {
        order?.let {
            OrderDetailsCard(lineSummary = it.lineSummary, saleMode = it.saleMode.displayName)
        }
    }
    val paymentCard: @Composable () -> Unit = {
        if (transaction != null || latestResult != null) {
            PaymentDetailsCard(transaction = transaction, result = latestResult)
        }
    }
    val referenceCard: @Composable () -> Unit = {
        ReferenceDetailsCard(
            transactionRequestId = transactionRequestId,
            referenceOrderId = latestResult?.referenceOrderId
                ?: transaction?.referenceOrderId
                ?: order?.referenceOrderId,
            transactionId = latestResult?.transactionId
                ?: transaction?.transactionId
                ?: order?.transactionId,
            resultCode = latestResult?.transactionResultCode
                ?: transaction?.transactionResultCode
                ?: order?.resultCode,
            resultMessage = latestResult?.transactionResultMsg
                ?: transaction?.transactionResultMsg
                ?: order?.resultMessage,
        )
    }
    val relatedCard: @Composable () -> Unit = {
        if (!order?.relatedTransactions.isNullOrEmpty()) {
            RelatedTransactionsCard(order?.relatedTransactions.orEmpty())
        }
    }
    val operationCard: @Composable () -> Unit = {
        OperationCard(
            state = state,
            onQuery = { onIntent(SafTransactionDetailIntent.Query) },
            onUpload = { onIntent(SafTransactionDetailIntent.Upload) },
            onVoid = { showVoidConfirmation = true },
            onRefund = { showRefundDialog = true },
        )
    }
    val hasRelated = !order?.relatedTransactions.isNullOrEmpty()
    val hasPayment = transaction != null || latestResult != null

    val body: @Composable (Modifier) -> Unit = { bodyModifier ->
        Box(modifier = bodyModifier) {
            if (landscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Left: at-a-glance summary and the actions an operator needs most.
                    Column(
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        statusCard()
                        amountCard()
                        operationCard()
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    // Right: order, payment and reference details.
                    Column(
                        modifier = Modifier
                            .weight(0.6f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        orderCard()
                        paymentCard()
                        referenceCard()
                        relatedCard()
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { statusCard() }
                    item { amountCard() }
                    if (order != null) item { orderCard() }
                    if (hasPayment) item { paymentCard() }
                    item { referenceCard() }
                    if (hasRelated) item { relatedCard() }
                    item { operationCard() }
                }
            }

            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { onIntent(SafTransactionDetailIntent.DismissMessage) },
                    onAction = { action ->
                        if (action == MessageAction.DISMISS) {
                            onIntent(SafTransactionDetailIntent.DismissMessage)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                )
            }
        }
    }

    if (embedded) {
        // Pane inside the landscape master-detail list: close icon instead of back.
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Payment Result") },
                actions = {
                    IconButton(onClick = rememberDebouncedClick(onClick = onClose)) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
            )
            body(Modifier.weight(1f).fillMaxWidth())
        }
    } else {
        BackHandler(onBack = onNavigateBack)
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Payment Result") },
                    navigationIcon = {
                        IconButton(onClick = rememberDebouncedClick(onClick = onNavigateBack)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
            }
        ) { padding ->
            body(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }

    if (showRefundDialog) {
        RefundDialog(
            onDismiss = { showRefundDialog = false },
            onConfirm = {
                showRefundDialog = false
                onIntent(SafTransactionDetailIntent.Refund(it))
            },
        )
    }
    if (showVoidConfirmation) {
        val isPendingSaf =
            (state.transaction?.safStatus ?: state.restaurantOrder?.safStatus) ==
                SafStatusOption.PENDING
        ConfirmationDialog(
            title = "Void transaction?",
            text = if (isPendingSaf) {
                "This pending SAF transaction will be voided before upload."
            } else {
                "This approved transaction will be voided using its original request reference."
            },
            confirmLabel = "Void",
            onDismiss = { showVoidConfirmation = false },
            onConfirm = {
                showVoidConfirmation = false
                onIntent(SafTransactionDetailIntent.Void)
            },
        )
    }
}

@Composable
private fun TransactionStatusCard(
    orderStatus: RestaurantPaymentStatus?,
    safStatus: SafStatusOption?,
    transactionStatus: String?,
    totalAmountCents: Long?,
    updatedAt: Long?,
    compact: Boolean = false,
    offlineApproved: Boolean = false,
) {
    val presentation = transactionStatusPresentation(orderStatus, safStatus, transactionStatus)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = presentation.color.copy(alpha = 0.10f)
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 16.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                presentation.icon,
                contentDescription = null,
                modifier = Modifier.width(42.dp),
                tint = presentation.color,
            )
            Text(
                presentation.title,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = presentation.color,
                textAlign = TextAlign.Center,
            )
            Text(
                presentation.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            safStatus?.let {
                // SAF-specific emphasis: offline/pending state shown as a chip.
                Surface(
                    color = presentation.color.copy(alpha = 0.16f),
                    contentColor = presentation.color,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (offlineApproved) Icons.Default.CloudOff else Icons.Default.CloudQueue,
                            contentDescription = null,
                            Modifier.size(14.dp),
                        )
                        Text(
                            "SAF ${it.name}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            totalAmountCents?.let {
                Text(
                    RestaurantAmount.formatCents(it),
                    style = if (compact) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.displaySmall
                    },
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Transaction total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            updatedAt?.let {
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                        .format(Date(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AmountBreakdownCard(
    orderAmountCents: Long?,
    taxAmountCents: Long?,
    tipAmountCents: Long?,
    transactionAmountCents: Long?,
) {
    DetailCard("Amount", Icons.Default.Payments) {
        orderAmountCents?.let { KeyValueRow("Order amount", RestaurantAmount.formatCents(it)) }
        taxAmountCents?.takeIf { it > 0L }?.let {
            KeyValueRow("Tax", RestaurantAmount.formatCents(it))
        }
        tipAmountCents?.takeIf { it > 0L }?.let {
            KeyValueRow("Tip", RestaurantAmount.formatCents(it))
        }
        HorizontalDivider()
        KeyValueRow(
            "Total",
            transactionAmountCents?.let(RestaurantAmount::formatCents) ?: "Unavailable",
            emphasized = true,
        )
    }
}

@Composable
private fun OrderDetailsCard(
    lineSummary: String,
    saleMode: String,
) {
    DetailCard("Order", Icons.Default.ReceiptLong) {
        KeyValueRow("Items", lineSummary.ifBlank { "No item summary" })
        KeyValueRow("Processing route", saleMode)
    }
}

@Composable
private fun PaymentDetailsCard(
    transaction: SafUploadSummary?,
    result: PaymentResult?,
) {
    val card = result?.cardInfo
    DetailCard("Payment", Icons.Default.CreditCard) {
        result?.transactionType?.let { KeyValueRow("Transaction type", it) }
        (transaction?.maskedPan ?: card?.maskedPan)?.let { KeyValueRow("Card", it) }
        card?.cardNetworkType?.let { KeyValueRow("Payment type", it) }
        card?.entryMode?.let { KeyValueRow("Entry mode", it) }
        transaction?.safStatus?.let { KeyValueRow("SAF status", it.name) }
        transaction?.authCode?.let { KeyValueRow("Authorization code", it) }
        transaction?.rrn?.let { KeyValueRow("RRN", it) }
        transaction?.batchNo?.let { KeyValueRow("Batch", it.toString()) }
        transaction?.statusDescription?.let { KeyValueRow("Status detail", it) }
        transaction?.lastError?.let { KeyValueRow("Last error", it) }
    }
}

@Composable
private fun ReferenceDetailsCard(
    transactionRequestId: String,
    referenceOrderId: String?,
    transactionId: String?,
    resultCode: String?,
    resultMessage: String?,
) {
    DetailCard("References", Icons.Default.Tag) {
        referenceOrderId?.let { KeyValueRow("Order ID", it) }
        KeyValueRow("Request ID", transactionRequestId)
        transactionId?.let { KeyValueRow("Transaction ID", it) }
        resultCode?.let { KeyValueRow("Result code", it) }
        resultMessage?.takeIf(String::isNotBlank)?.let { KeyValueRow("Result message", it) }
    }
}

@Composable
private fun RelatedTransactionsCard(
    transactions: List<RestaurantRelatedTransaction>,
) {
    DetailCard("Related transactions", Icons.Default.ReceiptLong) {
        transactions.sortedByDescending { it.createdAt }.forEachIndexed { index, transaction ->
            if (index > 0) HorizontalDivider()
            KeyValueRow("Type", transaction.type.name)
            KeyValueRow("Status", transaction.status.displayText())
            transaction.amountCents?.let {
                KeyValueRow("Amount", SafAmountFormatter.centsToUsdCurrency(BigDecimal.valueOf(it)))
            }
            KeyValueRow("Request ID", transaction.transactionRequestId)
            transaction.transactionId?.let { KeyValueRow("Transaction ID", it) }
            transaction.resultCode?.let { KeyValueRow("Result code", it) }
            transaction.resultMessage?.takeIf(String::isNotBlank)?.let {
                KeyValueRow("Result message", it)
            }
            KeyValueRow(
                "Updated",
                DateFormat.getDateTimeInstance().format(Date(transaction.updatedAt)),
            )
        }
    }
}

@Composable
private fun OperationCard(
    state: SafTransactionDetailState,
    onQuery: () -> Unit,
    onUpload: () -> Unit,
    onVoid: () -> Unit,
    onRefund: () -> Unit,
) {
    val transaction = state.transaction
    val order = state.restaurantOrder
    val safStatus = transaction?.safStatus ?: order?.safStatus
    val isApproved = safStatus == SafStatusOption.APPROVED ||
        (safStatus == null && order?.status == RestaurantPaymentStatus.APPROVED)
    val busy = state.activeOperation != null
    DetailCard("Available actions", Icons.Default.CloudQueue) {
        OperationButton(
            label = "Query",
            operation = SafDetailOperation.QUERY,
            activeOperation = state.activeOperation,
            enabled = !busy,
            onClick = onQuery,
        )
        OperationButton(
            label = "Upload",
            operation = SafDetailOperation.UPLOAD,
            activeOperation = state.activeOperation,
            enabled = transaction?.safStatus == SafStatusOption.PENDING && !busy,
            onClick = onUpload,
        )
        OperationButton(
            label = if (safStatus == SafStatusOption.PENDING) {
                "Void pending SAF"
            } else {
                "Void transaction"
            },
            operation = SafDetailOperation.VOID,
            activeOperation = state.activeOperation,
            enabled = (safStatus == SafStatusOption.PENDING || isApproved) && !busy,
            onClick = onVoid,
        )
        OperationButton(
            label = "Refund",
            operation = SafDetailOperation.REFUND,
            activeOperation = state.activeOperation,
            enabled = isApproved && !busy,
            onClick = onRefund,
        )
    }
}

@Composable
private fun OperationButton(
    label: String,
    operation: SafDetailOperation,
    activeOperation: SafDetailOperation?,
    enabled: Boolean,
    outlined: Boolean = false,
    onClick: () -> Unit,
) {
    LoadingButton(
        text = label,
        loadingText = when (operation) {
            SafDetailOperation.QUERY -> "Querying..."
            SafDetailOperation.UPLOAD -> "Uploading..."
            SafDetailOperation.VOID -> "Voiding..."
            SafDetailOperation.REFUND -> "Refunding..."
        },
        isLoading = activeOperation == operation,
        enabled = enabled,
        outlined = outlined,
        onClick = onClick,
    )
}

@Composable
private fun RefundDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refund transaction") },
        text = {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Refund amount (USD)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount) },
                enabled = amount.isNotBlank(),
            ) {
                Text("Refund")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ConfirmationDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DetailCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun KeyValueRow(
    label: String,
    value: String,
    emphasized: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(0.4f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(0.6f),
            style = if (emphasized) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodySmall
            },
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

private data class TransactionStatusPresentation(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val color: Color,
)

@Composable
private fun transactionStatusPresentation(
    orderStatus: RestaurantPaymentStatus?,
    safStatus: SafStatusOption?,
    transactionStatus: String?,
): TransactionStatusPresentation {
    val normalizedTransactionStatus = transactionStatus?.uppercase()
    val resolved = orderStatus?.displayText()
        ?: safStatus?.name?.lowercase()?.replaceFirstChar(Char::uppercase)
        ?: transactionStatus
        ?: "Status unavailable"
    return when {
        orderStatus == RestaurantPaymentStatus.APPROVED ||
            safStatus == SafStatusOption.APPROVED ||
            normalizedTransactionStatus in setOf("SUCCESS", "S") ->
            TransactionStatusPresentation(
                resolved,
                "Payment completed successfully.",
                Icons.Default.CheckCircle,
                MaterialTheme.colorScheme.primary,
            )
        orderStatus == RestaurantPaymentStatus.DECLINED ||
            safStatus == SafStatusOption.DECLINED ||
            normalizedTransactionStatus in setOf("FAILED", "F") ->
            TransactionStatusPresentation(
                resolved,
                "The payment was not approved.",
                Icons.Default.Error,
                MaterialTheme.colorScheme.error,
            )
        orderStatus == RestaurantPaymentStatus.NEEDS_REVIEW ->
            TransactionStatusPresentation(
                resolved,
                "Query this request before attempting another payment.",
                Icons.Default.Error,
                MaterialTheme.colorScheme.error,
            )
        else ->
            TransactionStatusPresentation(
                resolved,
                if (orderStatus == RestaurantPaymentStatus.LOCALLY_ACCEPTED ||
                    safStatus == SafStatusOption.PENDING
                ) {
                    "Locally accepted. Final approval is still pending."
                } else {
                    "The transaction is still being processed."
                },
                Icons.Default.HourglassTop,
                MaterialTheme.colorScheme.tertiary,
            )
    }
}
