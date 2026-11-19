package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState
import com.sunmi.tapro.taplink.demo.repository.unlistedLanEndpoint
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import java.util.Locale

@Composable
fun ConnectedDevicesSection(
    selectedSn: String? = null,
    onSelectTerminal: ((String) -> Unit)? = null
) {
    val state = observeTerminals(pollAvailability = true)
    val directory = DependencyProvider.terminalDirectory
    val connectionManager = DependencyProvider.connectionManager
    val connection by connectionManager.connectionState.collectAsStateWithLifecycle()
    ConnectedDevicesContent(
        state = state,
        onRefresh = { directory.refresh(manual = true) },
        onDisconnect = directory::disconnect,
        onDisconnectAll = connectionManager::disconnect,
        unlistedEndpoint = state.unlistedLanEndpoint(connection),
        selectedSn = selectedSn,
        onSelectTerminal = onSelectTerminal
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConnectedDevicesContent(
    state: TerminalDirectoryState,
    onRefresh: () -> Unit,
    onDisconnect: (String) -> Unit,
    onDisconnectAll: () -> Unit,
    unlistedEndpoint: LanEndpoint? = null,
    selectedSn: String? = null,
    onSelectTerminal: ((String) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Surface(color = colors.brandSurface) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Connected devices",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.brandEmphasis
                    )
                    IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh devices")
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Device actions")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            // Legacy connections can exist without a registered terminal snapshot.
                            DropdownMenuItem(
                                text = { Text("Disconnect all") },
                                leadingIcon = { Icon(Icons.Outlined.LinkOff, contentDescription = null) },
                                onClick = { menuExpanded = false; onDisconnectAll() }
                            )
                        }
                    }
                }
            }
            state.error?.let { error ->
                Surface(color = colors.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        error,
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onErrorContainer
                    )
                }
            }
            if (state.terminals.isEmpty() && unlistedEndpoint == null) {
                Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Devices, contentDescription = null, tint = colors.onSurfaceVariant)
                    Text("No terminals connected", style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                }
            }
            state.terminals.forEachIndexed { index, terminal ->
                key(terminal.terminalSn) {
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                    val isSelected = selectedSn != null && selectedSn == terminal.terminalSn && state.terminals.size > 1
                    ConnectedDeviceRow(
                        terminal = terminal,
                        isSelected = isSelected,
                        onSelect = if (onSelectTerminal != null && state.terminals.size > 1) {
                            { onSelectTerminal(terminal.terminalSn) }
                        } else null,
                        onDisconnect = { onDisconnect(terminal.terminalSn) }
                    )
                }
            }
            unlistedEndpoint?.let { endpoint ->
                if (state.terminals.isNotEmpty()) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Devices, contentDescription = null, tint = colors.onSurfaceVariant)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow {
                            Text(
                                "${endpoint.ip}:",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                            )
                            Text(
                                endpoint.port,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                            )
                        }
                        Text("LAN · Connected", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedDeviceRow(
    terminal: DemoTerminal,
    isSelected: Boolean = false,
    onSelect: (() -> Unit)? = null,
    onDisconnect: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (isSelected) colors.brandSurface else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onSelect != null) Modifier.clickable(onClick = onSelect) else Modifier)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
            val wide = maxWidth / LocalDensity.current.fontScale >= 560.dp
            if (wide) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    DeviceIdentity(terminal, isSelected = isSelected, modifier = Modifier.weight(1f))
                    DeviceStatus(terminal, Modifier.weight(1f))
                    DisconnectDeviceButton(terminal.terminalSn, onDisconnect)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeviceIdentity(terminal, isSelected = isSelected, modifier = Modifier.weight(1f))
                        DisconnectDeviceButton(terminal.terminalSn, onDisconnect)
                    }
                    DeviceStatus(terminal)
                }
            }
        }
    }
}

@Composable
private fun DeviceIdentity(
    terminal: DemoTerminal,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            terminal.terminalSn,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (isSelected) MaterialTheme.colorScheme.brandEmphasis else MaterialTheme.colorScheme.onSurface
        )
        Text(
            (terminal.modes.distinct().map { mode ->
                when (mode.uppercase(Locale.ROOT)) {
                    "LAN" -> "LAN"
                    "CABLE", "USB" -> "USB"
                    "APP_TO_APP" -> "On-Device"
                    else -> readableStatus(mode)
                }
            } + readableStatus(terminal.state)).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceStatus(terminal: DemoTerminal, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val warning = if (colors.surface.luminance() > .5f) Color(0xFF805008) else Color(0xFFEFC078)
    val availabilityColor = when (terminal.availability) {
        "READY" -> colors.tertiary
        "BUSY", "RECOVERING", "NOT_READY" -> warning
        else -> colors.onSurfaceVariant
    }
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = availabilityColor.copy(alpha = .10f),
            contentColor = availabilityColor,
            shape = CircleShape,
            border = BorderStroke(1.dp, availabilityColor.copy(alpha = .45f)),
            modifier = Modifier.align(Alignment.CenterVertically)
        ) {
            Text(readableStatus(terminal.availability), Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge)
        }
        Row(
            Modifier.align(Alignment.CenterVertically),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp),
                tint = colors.onSurfaceVariant)
            Text("Internet ${readableStatus(terminal.networkStatus).lowercase(Locale.ROOT)}",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun DisconnectDeviceButton(serial: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Outlined.LinkOff, contentDescription = "Disconnect $serial",
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun readableStatus(value: String): String = value
    .lowercase(Locale.ROOT)
    .replace('_', ' ')
    .replaceFirstChar { it.titlecase(Locale.ROOT) }
