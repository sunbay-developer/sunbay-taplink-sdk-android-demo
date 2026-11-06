package com.sunmi.tapro.taplink.demo.ui.screens.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.ConnectionMode

@Composable
internal fun ModeFilterMenu(
    selectedMode: ConnectionMode?,
    unknownOnly: Boolean,
    onMode: (ConnectionMode?, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = if (unknownOnly) "Unknown mode" else selectedMode?.displayName() ?: "All modes"
    Box(modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp)
                .semantics { contentDescription = "Connection mode: $selectedLabel" },
        ) {
            Icon(Icons.Default.MoreHoriz, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ModeOption("All connection modes", !unknownOnly && selectedMode == null) {
                onMode(null, false)
                expanded = false
            }
            ConnectionMode.entries.forEach { mode ->
                ModeOption(mode.displayName(), !unknownOnly && selectedMode == mode) {
                    onMode(mode, false)
                    expanded = false
                }
            }
            ModeOption("Unknown mode", unknownOnly) {
                onMode(null, true)
                expanded = false
            }
        }
    }
}

@Composable
private fun ModeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        trailingIcon = { if (selected) Icon(Icons.Default.Check, contentDescription = "Selected") },
    )
}
