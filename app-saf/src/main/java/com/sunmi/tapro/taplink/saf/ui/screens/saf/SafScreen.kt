package com.sunmi.tapro.taplink.saf.ui.screens.saf

import com.sunmi.tapro.taplink.saf.ui.components.SafPageTitle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.sunmi.tapro.taplink.saf.ui.components.safWindowSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.RestaurantOrderRecord
import com.sunmi.tapro.taplink.saf.model.resolvedTransactionAmount
import com.sunmi.tapro.taplink.saf.model.restaurantStatusDisplay
import com.sunmi.tapro.taplink.saf.ui.components.LoadingButton
import com.sunmi.tapro.taplink.saf.ui.components.MessageCard
import com.sunmi.tapro.taplink.saf.ui.components.SafPanel
import com.sunmi.tapro.taplink.saf.ui.components.useSafSplitLayout
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.saf.util.SafAmountFormatter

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
    SafScreenContent(state, viewModel::handleIntent, onNavigateBack, onNavigateToDetail)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SafScreenContent(
    state: SafState,
    onIntent: (SafIntent) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
) {
    val split = useSafSplitLayout()
    val dialogBodyMaxHeight = safWindowSize().height * 0.45f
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
    LaunchedEffect(state.uploadTask?.uploadTaskId) {
        val returnedTaskId = state.uploadTask?.uploadTaskId?.trim().orEmpty()
        if (returnedTaskId.isNotEmpty() && taskId.isBlank()) {
            taskId = returnedTaskId
        }
    }

    BackHandler(onBack = onNavigateBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    SafPageTitle("Store-and-Forward")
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
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (split) {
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
                        Text(
                            text = "Enable SAF transactions",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = dialogBodyMaxHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            )
                        ) {
                            Text(
                                text = "Offline-approved transactions remain pending until uploaded. " +
                                    "The issuer may later decline them, and the merchant is responsible " +
                                    "for reviewing and settling all pending transactions.",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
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
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            onClick = rememberDebouncedClick {
                                onIntent(SafIntent.CancelEnableOfflineMode)
                            }
                        ) {
                            Text("Not now")
                        }
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            onClick = rememberDebouncedClick {
                                onIntent(SafIntent.ConfirmEnableOfflineMode)
                            }
                        ) {
                            Text(
                                text = "Enable SAF",
                                fontWeight = FontWeight.Bold,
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = state.offlineModeEnabled,
                        enabled = !state.isBusy,
                        role = Role.Switch,
                        onValueChange = { onIntent(SafIntent.SetOfflineMode(it)) },
                    )
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Terminal SAF mode",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Switch(
                    checked = state.offlineModeEnabled,
                    onCheckedChange = null,
                    enabled = !state.isBusy,
                )
            }
            if (state.offlineModeEnabled) {
                HorizontalDivider()
                val networkStatus = state.networkStatus
                KeyValueRow(
                    label = "Terminal network",
                    value = when (networkStatus) {
                        "ONLINE" -> "Online"
                        "OFFLINE" -> "Offline"
                        else -> "Unknown"
                    }
                )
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
        title = "Transaction Limits",
        icon = Icons.Default.Settings
    ) {
        SafNumberField(
            value = singleLimit,
            onValueChange = onSingleLimitChange,
            label = "Single transaction (USD)"
        )
        SafNumberField(
            value = cumulativeLimit,
            onValueChange = onCumulativeLimitChange,
            label = "Cumulative amount (USD)"
        )
        SafNumberField(
            value = cumulativeCount,
            onValueChange = onCumulativeCountChange,
            label = "Cumulative count"
        )
        LoadingButton(
            text = "Save limits",
            loadingText = "Saving...",
            isLoading = state.activeOperation == SafOperation.SAVE_CONFIG,
            enabled = !state.isBusy,
            onClick = {
                onIntent(SafIntent.SaveConfig(singleLimit, cumulativeLimit, cumulativeCount))
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UploadModeCard(
    state: SafState,
    onIntent: (SafIntent) -> Unit
) {
    SafSectionCard(
        title = "Upload Mode",
        icon = Icons.Default.CloudUpload
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SafUploadModeOption.entries.forEach { mode ->
                val label = when (mode) {
                    SafUploadModeOption.AUTO -> "Auto"
                    SafUploadModeOption.MANUAL -> "Manual"
                }
                FilterChip(
                    selected = state.uploadMode == mode,
                    onClick = { onIntent(SafIntent.SetUploadMode(mode.name)) },
                    label = { Text(label) },
                    enabled = !state.isBusy,
                    modifier = Modifier.heightIn(min = 48.dp)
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
        icon = Icons.Default.Inbox
    ) {
        if (pending == null) {
            if (!state.isLoading) InlineEmptyState("Pending totals unavailable")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryValue(
                    label = "Pending",
                    value = pending.totalCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                SummaryValue(
                    label = "Amount",
                    value = SafAmountFormatter.centsToUsdCurrency(pending.totalAmount),
                    modifier = Modifier.weight(1f)
                )
                SummaryValue(
                    label = "Unknown",
                    value = pending.receiveUnknownCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
            pending.items.forEach { item ->
                SafTransactionRow(
                    item = item,
                    restaurantOrder = state.restaurantOrders[item.transactionRequestId],
                    onAction = { onNavigateToDetail(item.transactionRequestId) }
                )
            }
            val hasPreviousPage = state.pendingPageNo > 1
            val hasNextPage = state.pendingPageNo * pending.pageSize < pending.totalCount
            if (hasPreviousPage || hasNextPage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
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
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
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
                    OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = { pendingVoidId = null }) {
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
        icon = Icons.Default.History
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "PROCESSING",
                "SUCCESS",
                "FAILED"
            ).forEach { status ->
                FilterChip(
                    selected = status == state.selectedTransactionStatus,
                    onClick = { onIntent(SafIntent.ToggleStatus(status)) },
                    label = {
                        Text(
                            text = status,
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
        if (history != null) {
            if (history.items.isEmpty()) {
                InlineEmptyState("No results")
            } else if (history.items.size < history.totalCount) {
                Text(
                    "Showing ${history.items.size} of ${history.totalCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            history.items.forEach {
                SafTransactionRow(
                    item = it,
                    restaurantOrder = state.restaurantOrders[it.transactionRequestId],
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
                OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = { showBatchCloseConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UploadTaskCard(
    state: SafState,
    operationId: String,
    taskId: String,
    onOperationIdChange: (String) -> Unit,
    onTaskIdChange: (String) -> Unit,
    onIntent: (SafIntent) -> Unit
) {
    var taskIdExpanded by remember { mutableStateOf(false) }
    val taskIdOptions = remember(state.uploadTaskIds, state.uploadTask?.uploadTaskId) {
        (listOfNotNull(state.uploadTask?.uploadTaskId?.takeIf(String::isNotBlank)) + state.uploadTaskIds)
            .distinct()
    }

    SafSectionCard(
        title = "Batch Upload Task",
        icon = Icons.Default.CloudUpload
    ) {
        OutlinedTextField(
            value = operationId,
            onValueChange = onOperationIdChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Operation ID") },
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
        ExposedDropdownMenuBox(
            expanded = taskIdExpanded,
            onExpandedChange = { taskIdExpanded = it }
        ) {
            OutlinedTextField(
                value = taskId,
                onValueChange = onTaskIdChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryEditable),
                label = { Text("Upload task ID") },
                supportingText = { Text("Select a Tapro task ID or leave blank to query by operation ID.") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = taskIdExpanded) },
                singleLine = true
            )
            ExposedDropdownMenu(
                expanded = taskIdExpanded,
                onDismissRequest = { taskIdExpanded = false }
            ) {
                if (taskIdOptions.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No task ID returned from Tapro yet") },
                        onClick = {},
                        enabled = false
                    )
                } else {
                    taskIdOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = rememberDebouncedClick {
                                onTaskIdChange(option)
                                taskIdExpanded = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
                if (taskId.isNotBlank()) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Clear (query by operation ID)") },
                        onClick = rememberDebouncedClick {
                            onTaskIdChange("")
                            taskIdExpanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                    )
                }
            }
        }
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
            KeyValueRow(label = "Operation ID", value = task.operationId)
            KeyValueRow(
                label = "Progress",
                value = "${task.finalCount}/${task.totalCount}"
            )
            KeyValueRow(label = "Pending", value = task.pendingCount.toString())
            KeyValueRow(label = "Operation errors", value = task.errors.size.toString())
            task.items.forEach { item ->
                KeyValueRow(
                    label = item.transactionRequestId,
                    value = "${item.transactionStatus ?: "—"} · ${item.transactionResultCode ?: "—"}"
                )
            }
            task.errors.forEach { error ->
                KeyValueRow(
                    label = error.transactionRequestId,
                    value = "${error.errorCode}: ${error.errorMessage}"
                )
            }
            if (task.totalCount > 0) {
                LinearProgressIndicator(
                    progress = { task.finalCount.toFloat() / task.totalCount.toFloat() },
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
        icon = Icons.Default.Sync
    ) {
        KeyValueRow(label = "SAF marker", value = result.safStatus?.name ?: "—")
        KeyValueRow(label = "Transaction status", value = result.transactionStatus ?: "Not supplied")
        result.transactionResultCode?.let { KeyValueRow(label = "Result code", value = it) }
        KeyValueRow(label = "Transaction request ID", value = result.transactionRequestId)
        result.transactionId?.let { KeyValueRow(label = "Transaction ID", value = it) }
        result.maskedPan?.let { KeyValueRow(label = "Card", value = it) }
        result.authCode?.let { KeyValueRow(label = "Authorization code", value = it) }
        result.transactionResultMsg?.let { KeyValueRow(label = "Details", value = it) }
    }
}

@Composable
private fun SafSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    SafPanel(title = title, icon = icon, content = content)
}

@Composable
private fun SafNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true
    )
}

@Composable
private fun SafTransactionRow(
    item: SafUploadSummary,
    restaurantOrder: RestaurantOrderRecord?,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = "View transaction details",
                    onClick = rememberDebouncedClick(onClick = onAction),
                )
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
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
                        val display = restaurantStatusDisplay(
                            restaurantOrder?.status, item.safStatus, item.transactionStatus,
                        )
                        append(display.title)
                        display.safBadge?.let { append(" · SAF ${it.name}") }
                        item.transactionResultCode?.let { append(" · $it") }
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
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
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
    val colors = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = colors.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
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
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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
