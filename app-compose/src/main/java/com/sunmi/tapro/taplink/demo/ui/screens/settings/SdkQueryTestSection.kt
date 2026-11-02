package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun SdkQueryTestSection(enabled: Boolean) {
    val model: SdkQueryTestViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("SDK request routing test", style = MaterialTheme.typography.titleMedium)
            Text("Query an existing transaction by its original request ID. This does not submit a new payment.")
            if (!enabled) Text("Select App-to-App, Cable, or LAN to test the Android SDK.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = state.explicitTerminal,
                    onCheckedChange = { model.onIntent(SdkQueryTestIntent.ExplicitTerminal(it)) },
                    enabled = enabled,
                )
                Text("Specify terminal SN")
            }
            if (state.explicitTerminal) {
                OutlinedTextField(
                    value = state.terminalSn,
                    onValueChange = { model.onIntent(SdkQueryTestIntent.TerminalSn(it)) },
                    label = { Text("terminalSn") },
                    supportingText = { Text("Blank SN tests 302; an unknown SN tests 212. Input is sent unchanged.") },
                    singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text("Use the SDK default terminal. No SN is sent.")
            }
            OutlinedTextField(
                value = state.requestId,
                onValueChange = { model.onIntent(SdkQueryTestIntent.RequestId(it)) },
                label = { Text("Original transaction request ID") },
                singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { model.onIntent(SdkQueryTestIntent.Query) },
                enabled = enabled && !state.running && state.requestId.isNotBlank(),
            ) { Text(if (state.running) "Waiting for SDK callback…" else "Query original transaction") }
            state.request?.let { request ->
                Text("Submitted: ${request.transactionRequestId}")
                Text("Terminal: ${request.terminalSn?.let { "\"$it\"" } ?: "SDK default"}")
            }
            Text("Result/error callbacks: ${state.terminalCallbackCount}")
            state.events.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            TextButton(onClick = { model.onIntent(SdkQueryTestIntent.Clear) }) {
                Text(if (state.running) "Clear view (query continues)" else "Clear results")
            }
            Text(
                "Use Connected terminals above to add LAN terminals and inspect their state. " +
                    "This query panel keeps the current SDK initialization.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
