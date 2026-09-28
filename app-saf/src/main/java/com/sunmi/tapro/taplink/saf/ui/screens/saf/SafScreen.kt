package com.sunmi.tapro.taplink.saf.ui.screens.saf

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.resolvedTransactionAmount
import com.sunmi.tapro.taplink.saf.ui.components.LoadingButton
import com.sunmi.tapro.taplink.saf.ui.components.MessageCard
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.saf.ui.utils.rememberScreenConfig
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    viewModel: SafViewModel = viewModel(
        factory = SafViewModelFactory(
            LocalContext.current.applicationContext as android.app.Application
        )
    )
) {
    val state by viewModel.state.collectAsState()
    val screenConfig = rememberScreenConfig()
    var singleLimit by remember(state.safConfig) {
        mutableStateOf(SafAmountFormatter.centsToUsd(state.safConfig?.singleTransactionLimit))
    }
    var cumulativeLimit by remember(state.safConfig) {
        mutableStateOf(SafAmountFormatter.centsToUsd(state.safConfig?.cumulativeAmountLimit))
    }
    var cumulativeCount by remember(state.safConfig) {
        mutableStateOf(state.safConfig?.cumulativeCountLimit?.toString().orEmpty())
    }
    var operationId by remember { mutableStateOf("") }
    var taskId by remember { mutableStateOf("") }
    var transactionRequestId by remember { mutableStateOf("") }
    val onIntent: (SafIntent) -> Unit = viewModel::handleIntent

    BackHandler(onBack = onNavigateBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Store-and-Forward")
                        Text(
                            "Offline transaction management",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = rememberDebouncedClick(onClick = onNavigateBack)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = rememberDebouncedClick { onIntent(SafIntent.Refresh) },
                        enabled = !state.isBusy
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh SAF data")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (screenConfig.isLandscape && state.offlineModeEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            TerminalStateCard(state, onIntent)
                        }
                        item {
                            SafConfigurationCard(
                                state = state,
                                singleLimit = singleLimit,
                                cumulativeLimit = cumulativeLimit,
                                cumulativeCount = cumulativeCount,
                                onSingleLimitChange = { singleLimit = it },
                                onCumulativeLimitChange = { cumulativeLimit = it },
                                onCumulativeCountChange = { cumulativeCount = it },
                                onIntent = onIntent
                            )
                        }
                        item {
                            UploadModeCard(state, onIntent)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            PendingTransactionsCard(
                                state = state,
                                transactionRequestId = transactionRequestId,
                                onTransactionRequestIdChange = { transactionRequestId = it },
                                onIntent = onIntent,
                                onNavigateToDetail = onNavigateToDetail,
                            )
                        }
                        item {
                            TransactionHistoryCard(state, onIntent, onNavigateToDetail)
                        }
                        item {
                            UploadTaskCard(
                                state = state,
                                operationId = operationId,
                                taskId = taskId,
                                onOperationIdChange = { operationId = it },
                                onTaskIdChange = { taskId = it },
                                onIntent = onIntent
                            )
                        }
                        state.lastUpload?.let { result ->
                            item { LastResultCard(result) }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { TerminalStateCard(state, onIntent) }
                    if (state.offlineModeEnabled) {
                        item {
                            SafConfigurationCard(
                                state = state,
                                singleLimit = singleLimit,
                                cumulativeLimit = cumulativeLimit,
                                cumulativeCount = cumulativeCount,
                                onSingleLimitChange = { singleLimit = it },
                                onCumulativeLimitChange = { cumulativeLimit = it },
                                onCumulativeCountChange = { cumulativeCount = it },
                                onIntent = onIntent
                            )
                        }
                        item { UploadModeCard(state, onIntent) }
                        item {
                            PendingTransactionsCard(
                                state = state,
                                transactionRequestId = transactionRequestId,
                                onTransactionRequestIdChange = { transactionRequestId = it },
                                onIntent = onIntent,
                                onNavigateToDetail = onNavigateToDetail,
                            )
                        }
                        item { TransactionHistoryCard(state, onIntent, onNavigateToDetail) }
                        item {
                            UploadTaskCard(
                                state = state,
                                operationId = operationId,
                                taskId = taskId,
                                onOperationIdChange = { operationId = it },
                                onTaskIdChange = { taskId = it },
                                onIntent = onIntent
                            )
                        }
                        state.lastUpload?.let { result ->
                            item { LastResultCard(result) }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }

            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { onIntent(SafIntent.DismissMessage) },
                    onAction = { action ->
                        when (action) {
                            MessageAction.RETRY -> onIntent(SafIntent.Refresh)
                            MessageAction.DISMISS -> onIntent(SafIntent.DismissMessage)
                            else -> Unit
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }
        }

        if (state.showEnableAuthorizationDialog) {
            AlertDialog(
                onDismissRequest = { onIntent(SafIntent.CancelEnableOfflineMode) },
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
                                text = "Enable SAF transactions",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "Merchant authorization required",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Store-and-Forward (SAF) allows the terminal to locally approve eligible " +
                                "payments when online authorization is unavailable."
                        )
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            )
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
                                    text = "Offline-approved transactions remain pending until uploaded. " +
                                        "The issuer may later decline them, and the merchant is responsible " +
                                        "for reviewing and settling all pending transactions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                        Text(
                            text = "By enabling SAF, you confirm that you are authorized to change this " +
                                "terminal setting and accept the associated payment and settlement risk.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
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
                                onIntent(SafIntent.CancelEnableOfflineMode)
                            }
                        ) {
                            Text("Not now")
                        }
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            onClick = rememberDebouncedClick {
                                onIntent(SafIntent.ConfirmEnableOfflineMode)
                            }
                        ) {
                            Text(
                                text = "Enable SAF",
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

@Composable
private fun TerminalStateCard(
    state: SafState,
    onIntent: (SafIntent) -> Unit
) {
    SafSectionCard(
        title = "Terminal SAF State",
        subtitle = "Control offline acceptance and inspect online availability.",
        icon = Icons.Default.Sync
    ) {
        SettingRow(
            title = "SAF mode",
            description = if (state.offlineModeEnabled) {
                "Authorized. SAF configuration and offline transaction tools are available."
            } else {
                "Enable to authorize offline acceptance and configure SAF."
            }
        ) {
            Switch(
                checked = state.offlineModeEnabled,
                onCheckedChange = { onIntent(SafIntent.SetOfflineMode(it)) },
                enabled = !state.isBusy
            )
        }
        if (state.offlineModeEnabled) {
            HorizontalDivider()
            val onlineStatus = state.terminalOnlineStatus
            KeyValueRow(
                label = "Online processing",
                value = when (onlineStatus?.canProcessOnline) {
                    true -> "Available"
                    false -> "Unavailable"
                    null -> "Unknown"
                }
            )
            onlineStatus?.reason?.takeIf(String::isNotBlank)?.let {
                KeyValueRow(label = "Reason", value = it)
            }
        }
    }
}

@Composable
private fun SafConfigurationCard(
    state: SafState,
    singleLimit: String,
    cumulativeLimit: String,
    cumulativeCount: String,
    onSingleLimitChange: (String) -> Unit,
    onCumulativeLimitChange: (String) -> Unit,
    onCumulativeCountChange: (String) -> Unit,
    onIntent: (SafIntent) -> Unit
) {
    SafSectionCard(
        title = "SAF Configuration",
        subtitle = "Amounts are shown in USD (for example, 10.00). They are converted to cents when saved.",
        icon = Icons.Default.Settings
    ) {
        SafNumberField(
            value = singleLimit,
            onValueChange = onSingleLimitChange,
            label = "Single transaction limit"
        )
        SafNumberField(
            value = cumulativeLimit,
            onValueChange = onCumulativeLimitChange,
            label = "Cumulative amount limit"
        )
        SafNumberField(
            value = cumulativeCount,
            onValueChange = onCumulativeCountChange,
            label = "Cumulative count limit"
        )
        LoadingButton(
            text = "Save configuration",
            loadingText = "Saving...",
            isLoading = state.activeOperation == SafOperation.SAVE_CONFIG,
            enabled = !state.isBusy,
            onClick = {
                onIntent(SafIntent.SaveConfig(singleLimit, cumulativeLimit, cumulativeCount))
            }
        )
    }
}

@Composable
private fun UploadModeCard(
    state: SafState,
    onIntent: (SafIntent) -> Unit
) {
    SafSectionCard(
        title = "Upload Mode",
        subtitle = "Choose whether pending transactions upload automatically or manually.",
        icon = Icons.Default.CloudUpload
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SafUploadModeOption.entries.forEach { mode ->
                FilterChip(
                    selected = state.uploadMode == mode,
                    onClick = { onIntent(SafIntent.SetUploadMode(mode.name)) },
                    label = { Text(mode.name) },
                    enabled = !state.isBusy
                )
            }
        }
    }
}

@Composable
private fun PendingTransactionsCard(
    state: SafState,
    transactionRequestId: String,
    onTransactionRequestIdChange: (String) -> Unit,
    onIntent: (SafIntent) -> Unit,
    onNavigateToDetail: (String) -> Unit,
) {
    val pending = state.pendingPage
    var pendingVoidId by remember { mutableStateOf<String?>(null) }
    SafSectionCard(
        title = "Pending Transactions",
        subtitle = "Review locally accepted transactions and upload an individual record.",
        icon = Icons.Default.Inbox
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryValue(
                label = "Pending",
                value = (pending?.totalCount ?: 0).toString(),
                modifier = Modifier.weight(1f)
            )
            SummaryValue(
                label = "Amount",
                value = SafAmountFormatter.centsToUsdCurrency(pending?.totalAmount ?: BigDecimal.ZERO),
                modifier = Modifier.weight(1f)
            )
            SummaryValue(
                label = "Unknown",
                value = (pending?.receiveUnknownCount ?: 0).toString(),
                modifier = Modifier.weight(1f)
            )
        }
        if (pending?.items.isNullOrEmpty()) {
            InlineEmptyState("No pending SAF transactions.")
        } else {
            pending.items.forEach { item ->
                SafTransactionRow(
                    item = item,
                    restaurantOrder = state.restaurantOrders[item.transactionRequestId],
                    actionLabel = "Details",
                    onAction = { onNavigateToDetail(item.transactionRequestId) }
                )
            }
            val hasPreviousPage = state.pendingPageNo > 1
            val hasNextPage = state.pendingPageNo * pending.pageSize < pending.totalCount
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = rememberDebouncedClick {
                        onIntent(SafIntent.PreviousPendingPage)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = hasPreviousPage && !state.isBusy,
                ) {
                    Text("Previous")
                }
                Text(
                    text = "Page ${state.pendingPageNo}",
                    modifier = Modifier.align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.labelLarge,
                )
                OutlinedButton(
                    onClick = rememberDebouncedClick {
                        onIntent(SafIntent.NextPendingPage)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = hasNextPage && !state.isBusy,
                ) {
                    Text("Next")
                }
            }
        }
        OutlinedTextField(
            value = transactionRequestId,
            onValueChange = onTransactionRequestIdChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Transaction request ID") },
            singleLine = true
        )
        LoadingButton(
            text = "Upload transaction",
            loadingText = "Uploading...",
            isLoading = state.activeOperation == SafOperation.UPLOAD_TRANSACTION,
            enabled = transactionRequestId.isNotBlank() && !state.isBusy,
            onClick = { onIntent(SafIntent.UploadOne(transactionRequestId.trim())) }
        )
        LoadingButton(
            text = "Void pending transaction",
            loadingText = "Voiding...",
            isLoading = state.activeOperation == SafOperation.VOID_PENDING,
            enabled = transactionRequestId.isNotBlank() && !state.isBusy,
            outlined = true,
            onClick = { pendingVoidId = transactionRequestId.trim() }
        )
        pendingVoidId?.let { requestId ->
            AlertDialog(
                onDismissRequest = { pendingVoidId = null },
                title = { Text("Void pending SAF transaction?") },
                text = {
                    Text(
                        "This removes the locally pending transaction before upload. " +
                            "Transaction request ID: $requestId"
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingVoidId = null
                            onIntent(SafIntent.VoidPending(requestId))
                        }
                    ) {
                        Text("Void transaction")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { pendingVoidId = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun TransactionHistoryCard(
    state: SafState,
    onIntent: (SafIntent) -> Unit,
    onNavigateToDetail: (String) -> Unit,
) {
    var showBatchCloseConfirmation by remember { mutableStateOf(false) }
    SafSectionCard(
        title = "Transaction History",
        subtitle = "Filter uploaded SAF transactions by final processing status.",
        icon = Icons.Default.History
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                SafStatusOption.PROCESSING,
                SafStatusOption.APPROVED,
                SafStatusOption.DECLINED
            ).forEach { status ->
                FilterChip(
                    selected = status in state.selectedStatuses,
                    onClick = { onIntent(SafIntent.ToggleStatus(status)) },
                    label = {
                        Text(
                            text = status.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    enabled = !state.isBusy,
                )
            }
        }
        LoadingButton(
            text = "Query history",
            loadingText = "Querying...",
            isLoading = state.activeOperation == SafOperation.QUERY_TRANSACTIONS,
            enabled = !state.isBusy,
            outlined = true,
            idleIcon = Icons.Default.Refresh,
            onClick = { onIntent(SafIntent.QueryTransactions) },
        )
        val history = state.transactionsPage
        if (history == null) {
            InlineEmptyState("Select statuses and query SAF history.")
        } else if (history.items.isEmpty()) {
            InlineEmptyState("No SAF transactions match the selected statuses.")
        } else {
            Text(
                "${history.totalCount} result(s)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            history.items.forEach {
                SafTransactionRow(
                    item = it,
                    restaurantOrder = state.restaurantOrders[it.transactionRequestId],
                    actionLabel = "Details",
                    onAction = { onNavigateToDetail(it.transactionRequestId) },
                )
            }
        }
        LoadingButton(
            text = "Batch close",
            loadingText = "Closing batch...",
            isLoading = state.activeOperation == SafOperation.BATCH_CLOSE,
            enabled = !state.isBusy,
            outlined = true,
            onClick = { showBatchCloseConfirmation = true },
        )
    }
    if (showBatchCloseConfirmation) {
        AlertDialog(
            onDismissRequest = { showBatchCloseConfirmation = false },
            title = { Text("Close current batch?") },
            text = {
                Text("Batch close can be blocked while SAF transactions are still pending.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBatchCloseConfirmation = false
                        onIntent(SafIntent.BatchClose)
                    },
                ) {
                    Text("Batch close")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBatchCloseConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun UploadTaskCard(
    state: SafState,
    operationId: String,
    taskId: String,
    onOperationIdChange: (String) -> Unit,
    onTaskIdChange: (String) -> Unit,
    onIntent: (SafIntent) -> Unit
) {
    SafSectionCard(
        title = "Batch Upload Task",
        subtitle = "Start an idempotent upload operation or query an existing task.",
        icon = Icons.Default.CloudUpload
    ) {
        OutlinedTextField(
            value = operationId,
            onValueChange = onOperationIdChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Operation ID") },
            supportingText = { Text("Use a globally unique value for each new upload operation.") },
            singleLine = true
        )
        LoadingButton(
            text = "Start upload task",
            loadingText = "Starting...",
            isLoading = state.activeOperation == SafOperation.START_UPLOAD_ALL,
            enabled = operationId.isNotBlank() && !state.isBusy,
            onClick = { onIntent(SafIntent.StartUploadAll(operationId.trim())) }
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        OutlinedTextField(
            value = taskId,
            onValueChange = onTaskIdChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Upload task ID") },
            supportingText = { Text("Enter a task ID, or leave it empty to query by operation ID.") },
            singleLine = true
        )
        LoadingButton(
            text = "Query upload task",
            loadingText = "Querying...",
            isLoading = state.activeOperation == SafOperation.QUERY_UPLOAD_TASK,
            enabled = (taskId.isNotBlank() || operationId.isNotBlank()) && !state.isBusy,
            outlined = true,
            onClick = {
                onIntent(
                    SafIntent.QueryTask(
                        uploadTaskId = taskId.trim().takeIf(String::isNotBlank),
                        operationId = operationId.trim().takeIf(String::isNotBlank)
                    )
                )
            }
        )
        state.uploadTask?.let { task ->
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            KeyValueRow(label = "Status", value = task.status.name)
            KeyValueRow(label = "Task ID", value = task.uploadTaskId)
            task.operationId?.let { KeyValueRow(label = "Operation ID", value = it) }
            KeyValueRow(
                label = "Progress",
                value = "${task.processedCount}/${task.totalCount}"
            )
            KeyValueRow(label = "Pending", value = task.pendingCount.toString())
            KeyValueRow(label = "Failed", value = task.failedCount.toString())
            if (task.totalCount > 0) {
                LinearProgressIndicator(
                    progress = { task.processedCount.toFloat() / task.totalCount.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LastResultCard(result: SafUploadSummary) {
    SafSectionCard(
        title = "Latest SAF Notification",
        subtitle = "Most recent uploaded or final-result callback from the terminal.",
        icon = Icons.Default.Sync
    ) {
        KeyValueRow(label = "Status", value = result.safStatus.name)
        KeyValueRow(label = "Transaction request ID", value = result.transactionRequestId)
        result.transactionId?.let { KeyValueRow(label = "Transaction ID", value = it) }
        result.maskedPan?.let { KeyValueRow(label = "Card", value = it) }
        result.authCode?.let { KeyValueRow(label = "Authorization code", value = it) }
        result.statusDescription?.let { KeyValueRow(label = "Details", value = it) }
    }
}

@Composable
private fun SafSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    description: String,
    action: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        action()
    }
}

@Composable
private fun SafNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = { updated ->
            if (updated.all(Char::isDigit)) onValueChange(updated)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )
}

@Composable
private fun SafTransactionRow(
    item: SafUploadSummary,
    restaurantOrder: RestaurantOrderRecord? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                restaurantOrder?.let {
                    Text(
                        "${it.tableName} · ${it.diningMode.name.replace('_', ' ')}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    item.transactionRequestId,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(item.safStatus.name)
                        append(" · ")
                        append(
                            SafAmountFormatter.centsToUsdCurrency(
                                item.resolvedTransactionAmount()
                            )
                        )
                        item.maskedPan?.let {
                            append(" · ")
                            append(it)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            actionLabel?.let {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onAction),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(it)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}

@Composable
private fun SummaryValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val SafState.isBusy: Boolean
    get() = isLoading || activeOperation != null

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            modifier = Modifier.weight(0.4f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            modifier = Modifier.weight(0.6f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun InlineEmptyState(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
