package com.sunmi.tapro.taplink.demo.ui.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryType
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme

private val CloudQueryType.label: String
    get() = when (this) {
        CloudQueryType.TRANSACTIONS -> "Transactions"
        CloudQueryType.PENDING_BATCHES -> "Pending batches"
        CloudQueryType.CLOSED_BATCHES -> "Closed batches"
        CloudQueryType.MERCHANT_TERMINALS -> "Merchant terminals (v2)"
    }

@Composable
internal fun CloudQueriesScreen(onBack: () -> Unit, model: CloudQueriesViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    CloudQueriesContent(state, onBack, model::handle)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudQueriesContent(state: CloudQueriesState, onBack: () -> Unit, onIntent: (CloudQueriesIntent) -> Unit) {
    val request = state.request
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Cloud queries") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column {
                    OutlinedButton(onClick = { menuOpen = true }) {
                        Text(request.type.label)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        CloudQueryType.entries.forEach { type ->
                            DropdownMenuItem(text = { Text(type.label) }, onClick = {
                                menuOpen = false
                                if (type != request.type) onIntent(CloudQueriesIntent.Select(type))
                            })
                        }
                    }
                }
            }
            item {
                QueryFields(request) { onIntent(CloudQueriesIntent.Edit(it)) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !state.loading, onClick = { onIntent(CloudQueriesIntent.Search) }) {
                        Text("Query")
                    }
                    if (state.page?.nextToken != null) {
                        OutlinedButton(enabled = !state.loading, onClick = { onIntent(CloudQueriesIntent.NextPage) }) {
                            Text("Next page")
                        }
                    }
                }
            }
            if (state.loading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            state.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            state.page?.let { page ->
                if (page.records.isEmpty()) item { Text("No records") }
                items(page.records) { record ->
                    Column {
                        HorizontalDivider()
                        SelectionContainer {
                            Text(
                                record,
                                modifier = Modifier.padding(vertical = 8.dp),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryFields(request: CloudQueryRequest, edit: (CloudQueryRequest) -> Unit) {
    val type = request.type
    var filtersOpen by rememberSaveable(type) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (type == CloudQueryType.TRANSACTIONS) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!request.byBatch, { edit(request.copy(byBatch = false)) }, label = { Text("Time range") })
                FilterChip(request.byBatch, { edit(request.copy(byBatch = true)) }, label = { Text("Batch number") })
            }
            if (request.byBatch) {
                QueryField("Batch number", request.batchNo) { edit(request.copy(batchNo = it)) }
            } else {
                TimeFields(request, edit)
            }
        }
        if (type == CloudQueryType.PENDING_BATCHES || type == CloudQueryType.CLOSED_BATCHES) {
            QueryField("Terminal SN", request.terminalSn) { edit(request.copy(terminalSn = it)) }
        }
        if (type == CloudQueryType.MERCHANT_TERMINALS) {
            QueryField("Page size (1–200)", request.size) { edit(request.copy(size = it)) }
        }
        if (type == CloudQueryType.TRANSACTIONS || type == CloudQueryType.CLOSED_BATCHES) {
            TextButton(onClick = { filtersOpen = !filtersOpen }) {
                Text(if (filtersOpen) "Hide filters" else "Filters")
            }
            if (filtersOpen && type == CloudQueryType.TRANSACTIONS) {
                QueryField("Transaction status", request.status) { edit(request.copy(status = it)) }
                QueryField("Transaction types (comma-separated)", request.transactionTypes) { edit(request.copy(transactionTypes = it)) }
                QueryField("Terminal SN", request.terminalSn) { edit(request.copy(terminalSn = it)) }
                QueryField("Page size (1–200)", request.size) { edit(request.copy(size = it)) }
            }
            if (filtersOpen && type == CloudQueryType.CLOSED_BATCHES) {
                QueryField("Channel code", request.channelCode) { edit(request.copy(channelCode = it)) }
                TimeFields(request, edit)
            }
        }
    }
}

@Composable
private fun TimeFields(request: CloudQueryRequest, edit: (CloudQueryRequest) -> Unit) {
    QueryField("Start time", request.startTime) { edit(request.copy(startTime = it)) }
    QueryField("End time", request.endTime) { edit(request.copy(endTime = it)) }
}

@Composable
private fun QueryField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun CloudQueriesPreview() {
    TaplinkTheme {
        CloudQueriesContent(
            state = CloudQueriesState(CloudQueryRequest(
                startTime = "2026-09-01T09:00:00+08:00", endTime = "2026-09-02T09:00:00+08:00"
            )),
            onBack = {},
            onIntent = {}
        )
    }
}
