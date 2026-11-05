package com.sunmi.tapro.taplink.demo.ui.screens.cloud

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.service.cloud.*
import java.math.BigDecimal

@Composable
internal fun CloudSyncControls(state: CloudHistoryState, onIntent: (CloudHistoryIntent) -> Unit) {
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !state.loading, onClick = { onIntent(CloudHistoryIntent.Search) }) { Text("Sync Cloud") }
            TextButton(onClick = { filtersOpen = !filtersOpen }) { Text("Sync filters") }
            if (state.page?.nextToken != null) {
                TextButton(enabled = !state.loading, onClick = { onIntent(CloudHistoryIntent.NextPage) }) { Text("Next page") }
            }
        }
        if (filtersOpen) HistoryFilters(state.request) { onIntent(CloudHistoryIntent.Edit(it)) }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.page != null && !state.loading && state.error == null) {
            Text("Cloud sync complete", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun CloudHistorySection(
    state: CloudHistoryState,
    onIntent: (CloudHistoryIntent) -> Unit,
    onCloseBatch: () -> Unit,
    operationInProgress: Boolean
) {
    val request = state.request
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(request.type == CloudQueryType.PENDING_BATCHES,
                    { onIntent(CloudHistoryIntent.Select(CloudQueryType.PENDING_BATCHES)) }, label = { Text("Pending") })
                FilterChip(request.type == CloudQueryType.CLOSED_BATCHES,
                    { onIntent(CloudHistoryIntent.Select(CloudQueryType.CLOSED_BATCHES)) }, label = { Text("Closed") })
            }
            Text(request.terminalSn, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !state.loading, onClick = { onIntent(CloudHistoryIntent.Search) }) { Text("Refresh") }
                if (request.type == CloudQueryType.CLOSED_BATCHES) {
                    TextButton(onClick = { filtersOpen = !filtersOpen }) { Text("Filters") }
                } else {
                    Button(enabled = !operationInProgress && !state.loading && state.error == null && state.page != null,
                        onClick = onCloseBatch) { Text("Close batch") }
                }
            }
            if (filtersOpen && request.type == CloudQueryType.CLOSED_BATCHES) {
                HistoryFilters(request) { onIntent(CloudHistoryIntent.Edit(it)) }
            }
        }
        if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        state.error?.let { error -> item { Text(error, color = MaterialTheme.colorScheme.error) } }
        val batches = state.page?.records.orEmpty().filterIsInstance<CloudBatchSummary>()
        if (state.page != null && batches.isEmpty()) item { Text("No batches") }
        items(batches) { record ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(listOfNotNull(record.batchNo?.let { "Batch $it" }, record.channel, record.currency).joinToString(" · "),
                        style = MaterialTheme.typography.titleSmall)
                    record.status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    record.batchTime?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.weight(1f))
                        Text("Count", Modifier.width(56.dp))
                        Text("Amount", Modifier.width(100.dp))
                    }
                    record.statistics.forEach { stat ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(stat.label, Modifier.weight(1f))
                            Text(stat.count?.toPlainString().orEmpty(), Modifier.width(56.dp))
                            Text(stat.amount?.movePointLeft(2)?.toPlainString().orEmpty(), Modifier.width(100.dp))
                        }
                    }
                    record.batchNo?.let { number ->
                        TextButton(onClick = { onIntent(CloudHistoryIntent.BatchOrders(number)) }) { Text("View orders") }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryFilters(request: CloudQueryRequest, edit: (CloudQueryRequest) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (request.type == CloudQueryType.TRANSACTIONS) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!request.byBatch, { edit(request.copy(byBatch = false)) }, label = { Text("Date range") })
                FilterChip(request.byBatch, { edit(request.copy(byBatch = true)) }, label = { Text("Batch") })
            }
            if (request.byBatch) HistoryField("Batch number", request.batchNo) { edit(request.copy(batchNo = it)) }
            HistoryField("Status", request.status) { edit(request.copy(status = it)) }
            HistoryField("Transaction types", request.transactionTypes) { edit(request.copy(transactionTypes = it)) }
        } else {
            HistoryField("Channel", request.channelCode) { edit(request.copy(channelCode = it)) }
        }
        if (!request.byBatch) {
            HistoryField("From (ISO 8601)", request.startTime) { edit(request.copy(startTime = it)) }
            HistoryField("To (ISO 8601)", request.endTime) { edit(request.copy(endTime = it)) }
        }
    }
}

@Composable
private fun HistoryField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun CloudBatchesPreview() {
    com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme {
        CloudHistorySection(
            CloudHistoryState(
                CloudQueryRequest(type = CloudQueryType.PENDING_BATCHES, terminalSn = "P3-SN12345"),
                page = CloudQueryPage(listOf(CloudBatchSummary("12", "TSYS", "USD", "2026-11-05T09:00:00Z", listOf(
                    CloudBatchStatistic("Total", BigDecimal("4"), BigDecimal("2450")),
                    CloudBatchStatistic("Sale", BigDecimal("3"), BigDecimal("1850")),
                    CloudBatchStatistic("Post-auth", BigDecimal.ONE, BigDecimal("600")),
                    CloudBatchStatistic("Refund", BigDecimal.ZERO, BigDecimal.ZERO)
                ))), null)
            ), {}, {}, false
        )
    }
}
