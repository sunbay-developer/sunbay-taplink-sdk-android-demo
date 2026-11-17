package com.sunmi.tapro.taplink.demo.ui.screens.saf

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadModeOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.demo.ui.components.MessageCard
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.ui.utils.rememberScreenConfig
import com.sunmi.tapro.taplink.demo.util.SafAmountFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafScreen(
    onNavigateBack: () -> Unit,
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
    LaunchedEffect(state.uploadTask?.uploadTaskId) {
        val returnedTaskId = state.uploadTask?.uploadTaskId?.trim().orEmpty()
        if (returnedTaskId.isNotEmpty() && taskId.isBlank()) {
            taskId = returnedTaskId
        }
    }
    val onIntent: (SafIntent) -> Unit = viewModel::handleIntent

    BackHandler(onBack = onNavigateBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Store-and-Forward") },
                navigationIcon = {
                    IconButton(onClick = rememberDebouncedClick(onClick = onNavigateBack)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = rememberDebouncedClick { onIntent(SafIntent.Refresh) },
                        enabled = !state.isLoading
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh SAF data")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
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
            if (screenConfig.isLandscape) {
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
//                        item {
//                            ScenarioCoverageCard()
//                        }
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
                                onIntent = onIntent
                            )
                        }
                        item {
                            TransactionHistoryCard(state, onIntent)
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
                    //item { ScenarioCoverageCard() }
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
                            onIntent = onIntent
                        )
                    }
                    item { TransactionHistoryCard(state, onIntent) }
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
    }
}

@Composable
private fun TerminalStateCard(
    state: SafState,
    onIntent: (SafIntent) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    SafSectionCard(
        title = "Terminal SAF State",
        icon = Icons.Default.Sync
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .toggleable(
                    value = state.offlineModeEnabled,
                    enabled = !state.isLoading,
                    role = Role.Switch,
                    onValueChange = { onIntent(SafIntent.SetOfflineMode(it)) }
                )
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Accept eligible offline payments", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = state.offlineModeEnabled, enabled = !state.isLoading, onCheckedChange = null)
        }
        HorizontalDivider(color = colors.outlineVariant)
        Text(
            text = "Home screen Sale mode",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SafModeOption.entries.forEach { mode ->
                val selected = state.selectedSaleMode == mode
                val title = when (mode) {
                    SafModeOption.DEFAULT -> "Default"
                    SafModeOption.ONLINE_ONLY -> "Online only"
                    SafModeOption.OFFLINE_ONLY -> "Offline only"
                }
                val description = when (mode) {
                    SafModeOption.DEFAULT -> "Try online first, then confirm offline acceptance"
                    SafModeOption.ONLINE_ONLY -> "Require online authorization without SAF fallback"
                    SafModeOption.OFFLINE_ONLY -> "Queue eligible payments offline immediately"
                }
                Surface(
                    onClick = { onIntent(SafIntent.SelectSaleMode(mode)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) colors.primaryContainer else colors.surface,
                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.85f) else colors.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = colors.brandEmphasis,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
        if (state.selectedSaleMode == SafModeOption.OFFLINE_ONLY && !state.offlineModeEnabled) {
            Text(
                text = "Enable offline payments to use Offline only.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
        }
        HorizontalDivider(color = colors.outlineVariant)
        val networkStatus = state.networkStatus
        val (networkLabel, networkColor) = when (networkStatus) {
            "ONLINE" -> "Online" to colors.tertiary
            "OFFLINE" -> "Offline" to colors.error
            else -> "Unknown" to colors.onSurfaceVariant
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Terminal network",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = networkColor.copy(alpha = 0.1f),
                contentColor = networkColor,
                border = BorderStroke(1.dp, networkColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = networkLabel,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

//@Composable
//private fun ScenarioCoverageCard() {
//    SafSectionCard(
//        title = "SAF Scenario Coverage",
//        subtitle = "Use these flows to exercise every SDK SAF behavior.",
//        icon = Icons.Default.Sync
//    ) {
//        Text("1. DEFAULT: disable terminal connectivity, start Sale, then accept or reject the prompt.")
//        Text("2. OFFLINE_ONLY: create a Pending transaction without attempting online authorization.")
//        Text("3. ONLINE_ONLY: verify an offline terminal returns a communication failure without storing SAF.")
//        Text("4. Pending: select an item below to upload or void it before upload.")
//        Text("5. Upload all: start a task and observe automatic polling until completion.")
//        Text("6. Result events: keep the callback enabled and upload in AUTO or MANUAL mode.")
//        Text("7. Error 306: use transaction Query before deciding whether another operation is safe.")
//        Text("8. Error 317: run Batch Close from Transactions, clear Pending SAF, then retry.")
//    }
//}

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
        title = "Offline limits",
        icon = Icons.Default.Settings
    ) {
        SafNumberField(
            value = singleLimit,
            onValueChange = onSingleLimitChange,
            label = "Single transaction limit (USD)"
        )
        SafNumberField(
            value = cumulativeLimit,
            onValueChange = onCumulativeLimitChange,
            label = "Cumulative amount limit (USD)"
        )
        SafNumberField(
            value = cumulativeCount,
            onValueChange = onCumulativeCountChange,
            label = "Cumulative count limit"
        )
        LoadingButton(
            text = "Save configuration",
            loadingText = "Saving...",
            isLoading = state.isSavingConfig,
            enabled = !state.isLoading,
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
                    enabled = !state.isLoading,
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
    onIntent: (SafIntent) -> Unit
) {
    val pending = state.pendingPage
    var pendingVoidId by remember { mutableStateOf<String?>(null) }
    SafSectionCard(
        title = "Pending Transactions",
        icon = Icons.Default.Inbox
    ) {
        if (pending == null) {
            InlineEmptyState(if (state.isLoading) "Loading pending transactions…" else "Pending transactions unavailable.")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryValue("Pending", pending.totalCount.toString(), Modifier.weight(1f))
                SummaryValue("Amount", SafAmountFormatter.centsToUsdCurrency(pending.totalAmount), Modifier.weight(1f))
                SummaryValue("Unknown", pending.receiveUnknownCount.toString(), Modifier.weight(1f))
            }
            if (pending.items.isEmpty()) {
                InlineEmptyState("No pending transactions.")
            } else {
                pending.items.forEachIndexed { index, item ->
                    SafTransactionRow(
                        item = item,
                        actionLabel = "Select",
                        showDivider = index < pending.items.lastIndex,
                        onAction = { onTransactionRequestIdChange(item.transactionRequestId) }
                    )
                }
            }
        }
        PageControls(
            pageNo = state.pendingPageNo,
            canGoNext = pending != null && state.pendingPageNo * pending.pageSize < pending.totalCount,
            onPrevious = { onIntent(SafIntent.PreviousPendingPage) },
            onNext = { onIntent(SafIntent.NextPendingPage) },
        )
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
            isLoading = state.isUploading,
            enabled = transactionRequestId.isNotBlank(),
            onClick = { onIntent(SafIntent.UploadOne(transactionRequestId.trim())) }
        )
        LoadingButton(
            text = "Void pending transaction",
            loadingText = "Voiding...",
            isLoading = state.isVoiding,
            enabled = transactionRequestId.isNotBlank(),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionHistoryCard(
    state: SafState,
    onIntent: (SafIntent) -> Unit
) {
    SafSectionCard(
        title = "Transaction History",
        icon = Icons.Default.History
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SafHistoryRange.entries.forEach { range ->
                FilterChip(
                    selected = state.historyRange == range,
                    onClick = { onIntent(SafIntent.SetHistoryRange(range)) },
                    label = {
                        Text(
                            when (range) {
                                SafHistoryRange.ALL_TIME -> "All"
                                SafHistoryRange.LAST_24_HOURS -> "24 hours"
                                SafHistoryRange.LAST_7_DAYS -> "7 days"
                            }
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "PROCESSING" to "Processing",
                "SUCCESS" to "Success",
                "FAILED" to "Failed"
            ).forEach { (status, label) ->
                FilterChip(
                    selected = status == state.selectedTransactionStatus,
                    onClick = { onIntent(SafIntent.ToggleStatus(status)) },
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        OutlinedButton(
            onClick = rememberDebouncedClick { onIntent(SafIntent.QueryTransactions) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Query history")
        }
        val history = state.transactionsPage
        if (history == null) {
            InlineEmptyState("History has not been queried.")
        } else if (history.items.isEmpty()) {
            InlineEmptyState("No matching transactions.")
        } else {
            Text(
                "${history.totalCount} result(s)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            history.items.forEachIndexed { index, item ->
                SafTransactionRow(
                    item = item,
                    showDivider = index < history.items.lastIndex
                )
            }
        }
        PageControls(
            pageNo = state.historyPageNo,
            canGoNext = history != null &&
                state.historyPageNo * history.pageSize < history.totalCount,
            onPrevious = { onIntent(SafIntent.PreviousHistoryPage) },
            onNext = { onIntent(SafIntent.NextHistoryPage) },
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
            supportingText = { Text("Use a globally unique ID for each new upload.") },
            singleLine = true
        )
        LoadingButton(
            text = "Start upload task",
            loadingText = "Starting...",
            isLoading = state.isUploading,
            enabled = operationId.isNotBlank(),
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
            isLoading = state.isRefreshingTask,
            enabled = taskId.isNotBlank() || operationId.isNotBlank(),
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
            KeyValueRow(
                label = "Automatic polling",
                value = if (state.isAutoPollingTask) "Active" else "Stopped"
            )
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
private fun PageControls(
    pageNo: Int,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    if (pageNo == 1 && !canGoNext) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = rememberDebouncedClick(onClick = onPrevious),
            modifier = Modifier.weight(1f),
            enabled = pageNo > 1,
        ) {
            Text("Previous")
        }
        Text("Page $pageNo", style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
            onClick = rememberDebouncedClick(onClick = onNext),
            modifier = Modifier.weight(1f),
            enabled = canGoNext,
        ) {
            Text("Next")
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
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(color = colors.brandSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.brandEmphasis,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.brandEmphasis
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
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
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true
    )
}

@Composable
private fun LoadingButton(
    text: String,
    loadingText: String,
    isLoading: Boolean,
    enabled: Boolean,
    outlined: Boolean = false,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val debouncedClick = rememberDebouncedClick(onClick = onClick)
    val content: @Composable () -> Unit = {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = if (outlined) colors.primary else colors.onPrimary
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(if (isLoading) loadingText else text, maxLines = 1)
    }
    if (outlined) {
        OutlinedButton(
            onClick = { if (enabled && !isLoading) debouncedClick() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = enabled,
            content = { content() }
        )
    } else {
        Button(
            onClick = { if (enabled && !isLoading) debouncedClick() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = colors.outlineVariant,
                disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.6f)
            ),
            content = { content() }
        )
    }
}

@Composable
private fun SafTransactionRow(
    item: SafUploadSummary,
    actionLabel: String? = null,
    showDivider: Boolean = true,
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
                Text(
                    item.transactionRequestId,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(item.transactionStatus ?: if (item.isPending) "Accepted offline" else "Status not supplied")
                        item.safStatus?.let { append(" · SAF ${it.name}") }
                        item.transactionResultCode?.let { append(" · $it") }
                        append(" · ")
                        append(SafAmountFormatter.centsToUsdCurrency(item.totalAmount ?: item.amount))
                        item.maskedPan?.let {
                            append(" · ")
                            append(it)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            actionLabel?.let {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onAction),
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(it)
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun SummaryValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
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
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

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
