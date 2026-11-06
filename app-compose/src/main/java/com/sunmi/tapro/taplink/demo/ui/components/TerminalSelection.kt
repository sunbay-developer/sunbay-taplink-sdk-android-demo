package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences.ConnectionMode
import kotlinx.coroutines.delay

@Composable
internal fun observeTerminals(pollAvailability: Boolean = false): com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState {
    val directory = DependencyProvider.terminalDirectory
    val state by directory.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, pollAvailability) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            directory.refresh()
            if (pollAvailability) {
                while (true) {
                    delay(1000)
                    directory.refresh()
                }
            }
        }
    }
    return state
}

@Composable
fun TerminalSelection(enabled: Boolean = true) {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    if (ConnectionPreferences.getConnectionMode(DependencyProvider.requireContext()) == ConnectionMode.CLOUD) return
    val state = observeTerminals()
    var expanded by remember { mutableStateOf(false) }
    if (state.terminals.size > 1) {
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { DependencyProvider.terminalDirectory.refresh(); expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text("Payment terminal: ${state.selectedSn.orEmpty()}")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                state.terminals.forEach { terminal ->
                    DropdownMenuItem(text = { Text("${terminal.terminalSn} · ${terminal.availability}") }, onClick = {
                        DependencyProvider.terminalDirectory.select(terminal.terminalSn)
                        expanded = false
                    })
                }
            }
        }
    }
}

@Composable
fun ConnectedDevicesSection() {
    val state = observeTerminals(pollAvailability = true)
    val directory = DependencyProvider.terminalDirectory
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Connected devices", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { directory.refresh(manual = true) }) { Text("Refresh") }
                TextButton(onClick = directory::disconnectAll) { Text("Disconnect all") }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (state.terminals.isEmpty()) Text("No registered terminals")
            state.terminals.forEach { terminal ->
                Text(terminal.terminalSn, style = MaterialTheme.typography.titleSmall)
                Text("${terminal.state} / ${terminal.availability} / ${terminal.modes.joinToString()}")
                Text("Network: ${terminal.networkStatus}")
                TextButton(onClick = { directory.disconnect(terminal.terminalSn) }) { Text("Disconnect") }
            }
        }
    }
}
