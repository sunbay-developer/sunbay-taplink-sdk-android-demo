package com.sunmi.tapro.taplink.demo.ui.screens.list

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.ConnectionMode

@Composable
internal fun ModeFilterRow(
    selectedMode: ConnectionMode?,
    unknownOnly: Boolean,
    batchNo: String?,
    onMode: (ConnectionMode?, Boolean) -> Unit,
    onClearBatch: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(if (unknownOnly) "Unknown mode" else selectedMode?.displayName() ?: "All modes")
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded, { expanded = false }) {
                DropdownMenuItem(text = { Text("All modes") }, onClick = { onMode(null, false); expanded = false })
                ConnectionMode.entries.forEach { mode ->
                    DropdownMenuItem(text = { Text(mode.displayName()) }, onClick = { onMode(mode, false); expanded = false })
                }
                DropdownMenuItem(text = { Text("Unknown mode") }, onClick = { onMode(null, true); expanded = false })
            }
        }
        batchNo?.let {
            InputChip(selected = true, onClick = onClearBatch, label = { Text("Batch $it") },
                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear batch filter", Modifier.size(16.dp)) })
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun OrderModesPreview() {
    com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme {
        Column(Modifier.fillMaxSize()) {
            Text("Orders", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
            ModeFilterRow(null, false, null, { _, _ -> }, {})
            com.sunmi.tapro.taplink.demo.ui.screens.list.components.QuickFilterChips(
                com.sunmi.tapro.taplink.demo.ui.screens.list.components.FilterType.ALL, {})
            com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudSyncControls(
                com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistoryState(
                    com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest()
                ), {})
            val modes = listOf(ConnectionMode.CLOUD, ConnectionMode.LAN, null)
            modes.forEachIndexed { index, mode ->
                val transaction = com.sunmi.tapro.taplink.demo.model.Transaction(
                    transactionRequestId = "preview-$index", referenceOrderId = "order-$index",
                    type = com.sunmi.tapro.taplink.demo.model.TransactionType.SALE,
                    amount = java.math.BigDecimal("12.50"), currency = "USD",
                    status = com.sunmi.tapro.taplink.demo.model.TransactionStatus.SUCCESS,
                    timestamp = 1_793_844_000_000, connectionMode = mode
                )
                com.sunmi.tapro.taplink.demo.ui.components.OrderCard(
                    com.sunmi.tapro.taplink.demo.model.groupTransactionsByOrder(listOf(transaction)).single(), {},
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
    }
}
