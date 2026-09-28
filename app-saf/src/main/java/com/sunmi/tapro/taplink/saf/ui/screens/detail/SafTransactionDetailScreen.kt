package com.sunmi.tapro.taplink.saf.ui.screens.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.ui.components.MessageCard
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafTransactionDetailScreen(
    transactionRequestId: String,
    onNavigateBack: () -> Unit,
    viewModel: SafTransactionDetailViewModel = viewModel(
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
    var showBatchCloseConfirmation by remember { mutableStateOf(false) }

    BackHandler(onBack = onNavigateBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SAF Transaction") },
                navigationIcon = {
                    IconButton(onClick = rememberDebouncedClick(onClick = onNavigateBack)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    state.transaction?.let {
                        TransactionCard(it)
                    } ?: LoadingCard()
                }
                state.latestPaymentResult?.let { result ->
                    item { QueryResultCard(result) }
                }
                item {
                    OperationCard(
                        state = state,
                        onQuery = { onIntent(SafTransactionDetailIntent.Query) },
                        onUpload = { onIntent(SafTransactionDetailIntent.Upload) },
                        onVoid = { showVoidConfirmation = true },
                        onRefund = { showRefundDialog = true },
                        onBatchClose = { showBatchCloseConfirmation = true },
                    )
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
        ConfirmationDialog(
            title = "Void transaction?",
            text = "Pending SAF records are removed locally. Uploaded records use a standard void.",
            confirmLabel = "Void",
            onDismiss = { showVoidConfirmation = false },
            onConfirm = {
                showVoidConfirmation = false
                onIntent(SafTransactionDetailIntent.Void)
            },
        )
    }
    if (showBatchCloseConfirmation) {
        ConfirmationDialog(
            title = "Close current batch?",
            text = "Batch close can be blocked while SAF transactions are still pending.",
            confirmLabel = "Batch close",
            onDismiss = { showBatchCloseConfirmation = false },
            onConfirm = {
                showBatchCloseConfirmation = false
                onIntent(SafTransactionDetailIntent.BatchClose)
            },
        )
    }
}

@Composable
private fun TransactionCard(transaction: SafUploadSummary) {
    DetailCard("Transaction Details") {
        KeyValueRow("SAF status", transaction.safStatus.name)
        KeyValueRow("Request ID", transaction.transactionRequestId)
        transaction.transactionId?.let { KeyValueRow("Transaction ID", it) }
        transaction.referenceOrderId?.let { KeyValueRow("Reference order ID", it) }
        KeyValueRow(
            "Amount",
            SafAmountFormatter.centsToUsdCurrency(transaction.totalAmount ?: transaction.amount),
        )
        transaction.maskedPan?.let { KeyValueRow("Card", it) }
        transaction.authCode?.let { KeyValueRow("Authorization code", it) }
        transaction.rrn?.let { KeyValueRow("RRN", it) }
        transaction.batchNo?.let { KeyValueRow("Batch", it.toString()) }
        transaction.statusDescription?.let { KeyValueRow("Details", it) }
        transaction.lastError?.let { KeyValueRow("Last error", it) }
    }
}

@Composable
private fun QueryResultCard(result: PaymentResult) {
    DetailCard("Latest Operation Result") {
        KeyValueRow("Status", result.transactionStatus ?: "Unknown")
        KeyValueRow("Code", result.code)
        KeyValueRow("Message", result.message)
        result.transactionId?.let { KeyValueRow("Transaction ID", it) }
        result.transactionType?.let { KeyValueRow("Type", it) }
        result.amount?.priceCurrency?.let { KeyValueRow("Currency", it) }
        result.amount?.transAmount?.let {
            KeyValueRow("Transaction amount", SafAmountFormatter.centsToUsdCurrency(it))
        }
        result.batchCloseInfo?.let {
            KeyValueRow("Closed transaction count", it.totalCount.toString())
            KeyValueRow("Closed amount", SafAmountFormatter.centsToUsdCurrency(it.totalAmount))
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
    onBatchClose: () -> Unit,
) {
    val transaction = state.transaction
    val busy = state.activeOperation != null
    DetailCard("Operations") {
        OperationButton(
            label = "Query",
            operation = SafDetailOperation.QUERY,
            activeOperation = state.activeOperation,
            enabled = transaction != null && !busy,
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
            label = if (transaction?.safStatus == SafStatusOption.PENDING) {
                "Void pending SAF"
            } else {
                "Void transaction"
            },
            operation = SafDetailOperation.VOID,
            activeOperation = state.activeOperation,
            enabled = transaction?.safStatus in setOf(
                SafStatusOption.PENDING,
                SafStatusOption.APPROVED,
            ) && !busy,
            onClick = onVoid,
        )
        OperationButton(
            label = "Refund",
            operation = SafDetailOperation.REFUND,
            activeOperation = state.activeOperation,
            enabled = transaction?.safStatus == SafStatusOption.APPROVED && !busy,
            onClick = onRefund,
        )
        OperationButton(
            label = "Batch close",
            operation = SafDetailOperation.BATCH_CLOSE,
            activeOperation = state.activeOperation,
            enabled = transaction != null && !busy,
            outlined = true,
            onClick = onBatchClose,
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
    val content: @Composable () -> Unit = {
        if (activeOperation == operation) {
            CircularProgressIndicator(modifier = Modifier.width(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
    if (outlined) {
        OutlinedButton(
            onClick = rememberDebouncedClick(onClick = onClick),
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            content = { content() },
        )
    } else {
        Button(
            onClick = rememberDebouncedClick(onClick = onClick),
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            content = { content() },
        )
    }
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
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun LoadingCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.width(12.dp))
            Text("Loading SAF transaction...")
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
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
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}
