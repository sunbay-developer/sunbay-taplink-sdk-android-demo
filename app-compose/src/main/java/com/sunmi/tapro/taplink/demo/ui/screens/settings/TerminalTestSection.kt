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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal fun TerminalTestSection(enabled: Boolean) {
    val model: TerminalTestViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Connected terminals", style = MaterialTheme.typography.titleMedium)
            Text("Add LAN terminals without disconnecting existing connections. Uses the initialized Android SDK.")
            OutlinedTextField(state.host, { model.onIntent(TerminalTestIntent.Host(it)) }, label = { Text("Tapro IP address") },
                singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.port, { model.onIntent(TerminalTestIntent.Port(it)) }, label = { Text("Port") },
                singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ model.onIntent(TerminalTestIntent.Connect) }, enabled = enabled && !state.connecting && state.host.isNotBlank()) {
                    Text(if (state.connecting) "Connecting…" else "Add terminal")
                }
                TextButton({ model.onIntent(TerminalTestIntent.Refresh) }, enabled = enabled) { Text("Refresh") }
            }
            if (state.terminals.isEmpty()) Text("No verified terminal connections.")
            Row {
                RadioButton(state.selectedSn == null, { model.onIntent(TerminalTestIntent.Select(null)) }, enabled = enabled)
                Text("SDK default (last connected terminal)")
            }
            state.terminals.forEach { terminal ->
                Column {
                    Row {
                        RadioButton(state.selectedSn == terminal.terminalSn,
                            { model.onIntent(TerminalTestIntent.Select(terminal.terminalSn)) }, enabled = enabled)
                        Text(terminal.terminalSn)
                    }
                    Text("${terminal.state} / ${terminal.availability} / ${terminal.modes.joinToString()}")
                    TextButton({ model.onIntent(TerminalTestIntent.Disconnect(terminal.terminalSn)) }, enabled = enabled) {
                        Text("Disconnect this terminal")
                    }
                }
            }
            Text("Payment test", style = MaterialTheme.typography.titleSmall)
            Text("Starts a real payment on the selected terminal. Verify the terminal and amount before pressing Sale.")
            OutlinedTextField(state.amountCents, { model.onIntent(TerminalTestIntent.Amount(it)) }, label = { Text("Amount in cents") },
                singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.currency, { model.onIntent(TerminalTestIntent.Currency(it)) }, label = { Text("Currency") },
                singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
            Button({ model.onIntent(TerminalTestIntent.Sale) }, enabled = enabled && state.activeRequestId == null && !state.requiresQuery) { Text("Sale") }
            TextButton({ model.onIntent(TerminalTestIntent.QueryOriginal) },
                enabled = enabled && state.activeRequestId == null && state.originalRequestId.isNotBlank()) { Text("Query original transaction") }
            if (state.requiresQuery) Text("Confirm the original result before starting another payment.")
            Text("Original request: ${state.originalRequestId.ifBlank { "—" }}")
            state.events.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
