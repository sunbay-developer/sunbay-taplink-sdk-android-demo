package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.repository.lanStatus
import com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.CloudPreferences
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences

// ─── Helper functions ──────────────────────────────────────────────────────────

internal fun getModeName(mode: ConnectionMode): String = when (mode) {
    ConnectionMode.ON_DEVICE -> "On-Device"
    ConnectionMode.CROSS_DEVICE -> "Cross-Device"
    ConnectionMode.SUB_SCREEN -> "Sub-Screen"
    ConnectionMode.CLOUD -> "Cloud"
    ConnectionMode.APP_TO_APP -> "App to App (legacy)"
    ConnectionMode.CABLE -> "Cable (legacy)"
    ConnectionMode.LAN -> "LAN (legacy)"
}

internal fun getModeIcon(mode: ConnectionMode): ImageVector = when (mode) {
    ConnectionMode.ON_DEVICE -> Icons.Default.PhoneAndroid
    ConnectionMode.CROSS_DEVICE -> Icons.Default.Cable
    ConnectionMode.CLOUD -> Icons.Default.Cloud
    ConnectionMode.SUB_SCREEN -> Icons.Default.Print
    ConnectionMode.APP_TO_APP -> Icons.Default.PhoneAndroid
    ConnectionMode.CABLE -> Icons.Default.Cable
    ConnectionMode.LAN -> Icons.Default.Wifi
}

private fun getCableProtocolLabel(protocol: ConnectionPreferences.CableProtocol): String = when (protocol) {
    ConnectionPreferences.CableProtocol.USB_AOA -> "USB AOA · Android Open Accessory"
    ConnectionPreferences.CableProtocol.USB_VSP -> "USB VSP · Virtual Serial Port"
    ConnectionPreferences.CableProtocol.RS232 -> "RS232 · Serial"
}

private fun maskValue(value: String): String =
    if (value.length > 4) value.take(4) + "****" else "****"

// ─── Section content composables ──────────────────────────────────────────────

/**
 * Connection section: mode dropdown + mode-specific configuration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConnectionSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    var modeDropdownExpanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = modeDropdownExpanded,
        onExpandedChange = { modeDropdownExpanded = it }
    ) {
        OutlinedTextField(
            value = getModeName(state.selectedMode),
            onValueChange = {},
            readOnly = true,
            label = { Text("Mode") },
            leadingIcon = {
                Icon(
                    imageVector = getModeIcon(state.selectedMode),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeDropdownExpanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            shape = MaterialTheme.shapes.medium
        )
        ExposedDropdownMenu(
            expanded = modeDropdownExpanded,
            onDismissRequest = { modeDropdownExpanded = false }
        ) {
            listOf(
                ConnectionMode.ON_DEVICE,
                ConnectionMode.CROSS_DEVICE,
                ConnectionMode.SUB_SCREEN,
                ConnectionMode.CLOUD
            ).forEach { mode ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = getModeIcon(mode),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (state.selectedMode == mode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = getModeName(mode),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (state.selectedMode == mode) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    },
                    onClick = {
                        onIntent(SettingsIntent.SelectMode(mode))
                        modeDropdownExpanded = false
                    },
                    trailingIcon = {
                        if (state.selectedMode == mode) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(16.dp))

    // Mode-specific configuration
    when (state.selectedMode) {
        ConnectionMode.ON_DEVICE -> AppToAppConfiguration(
            appToAppMode = state.appToAppMode,
            onAppToAppModeChange = { onIntent(SettingsIntent.UpdateAppToAppMode(it)) }
        )
        ConnectionMode.CROSS_DEVICE -> CrossDeviceConfiguration(
            state = state,
            onIntent = onIntent
        )
        ConnectionMode.APP_TO_APP -> AppToAppConfiguration(
            appToAppMode = state.appToAppMode,
            onAppToAppModeChange = { onIntent(SettingsIntent.UpdateAppToAppMode(it)) },
            legacy = true
        )
        ConnectionMode.CABLE -> CableConfiguration(
            cableProtocol = state.cableProtocol,
            onCableProtocolChange = { onIntent(SettingsIntent.UpdateCableProtocol(it)) }
        )
        ConnectionMode.LAN -> LanConfiguration(
            autoReconnect = state.lanAutoReconnect,
            isAutoDiscovering = state.isAutoDiscovering,
            isQrScanning = state.isQrScanning,
            addressList = { LanAddressList(state, onIntent) },
            onAutoReconnectChange = { onIntent(SettingsIntent.UpdateLanAutoReconnect(it)) },
            onAutoDiscover = { onIntent(SettingsIntent.AutoDiscoverAndConnect) },
            onScanQr = { onIntent(SettingsIntent.ScanQrAndConnect) }
        )
        ConnectionMode.CLOUD -> CloudConfiguration(
            state = state,
            onValueChange = { field, value ->
                val intent = when (field) {
                    "apiKey" -> SettingsIntent.UpdateCloudApiKey(value)
                    "baseUrl" -> SettingsIntent.UpdateCloudBaseUrl(value)
                    "terminalSn" -> SettingsIntent.UpdateCloudTerminalSn(value)
                    "merchantId" -> SettingsIntent.UpdateCloudMerchantId(value)
                    "appId" -> SettingsIntent.UpdateCloudAppId(value)
                    "notifyUrl" -> SettingsIntent.UpdateCloudNotifyUrl(value)
                    "terminalEventNotifyUrl" -> SettingsIntent.UpdateCloudTerminalEventNotifyUrl(value)
                    else -> null
                }
                intent?.let { onIntent(it) }
            },
            onAddOption = { field, value -> onIntent(SettingsIntent.AddCloudOption(field, value)) },
            onPushToTerminalChange = { onIntent(SettingsIntent.UpdateCloudPushToTerminal(it)) }
        )
        ConnectionMode.SUB_SCREEN -> SubScreenModeConfiguration(
            state = state,
            onIntent = onIntent
        )
    }

    Spacer(modifier = Modifier.height(20.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(16.dp))
    SdkSectionContent(state = state, onIntent = onIntent)

    Spacer(modifier = Modifier.height(20.dp))
    com.sunmi.tapro.taplink.demo.ui.components.ConnectedDevicesSection()
}

@Composable
internal fun SecondaryDisplaySectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    SettingsSwitchRow(
        label = "Show ads and order details on secondary display",
        checked = state.secondaryDisplayAdEnabled,
        onCheckedChange = { onIntent(SettingsIntent.UpdateSecondaryDisplayAdEnabled(it)) }
    )
}

@Composable
internal fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun SettingsRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = rememberDebouncedClick(onClick = onClick))
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun TransportOptions(
    selected: ConnectionPreferences.CrossDeviceStrategy,
    onChange: (ConnectionPreferences.CrossDeviceStrategy) -> Unit
) {
    Text("Connection type", style = MaterialTheme.typography.labelLarge)
    ConnectionPreferences.CrossDeviceStrategy.values().forEach { strategy ->
        val label = when (strategy) {
            ConnectionPreferences.CrossDeviceStrategy.LAN -> "LAN"
            ConnectionPreferences.CrossDeviceStrategy.CABLE -> "Cable"
        }
        SettingsRadioRow(label, selected == strategy) { onChange(strategy) }
    }
}

@Composable
fun CrossDeviceConfiguration(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Column {
        TransportOptions(state.crossDeviceStrategy) { onIntent(SettingsIntent.UpdateCrossDeviceStrategy(it)) }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.crossDeviceStrategy == ConnectionPreferences.CrossDeviceStrategy.LAN) {
            LanAddressList(state, onIntent)
            LanAutoReconnectSetting(
                enabled = state.lanAutoReconnect,
                onEnabledChange = { onIntent(SettingsIntent.UpdateLanAutoReconnect(it)) }
            )
        } else {
            CableConfiguration(state.crossDeviceCableProtocol) { onIntent(SettingsIntent.UpdateCrossDeviceCableProtocol(it)) }
        }
    }
}

@Composable
fun SubScreenModeConfiguration(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Connect a terminal with a secondary display over USB and enable its VSP driver.",
            style = MaterialTheme.typography.bodyMedium
        )
        SecondaryDisplaySectionContent(state, onIntent)
    }
}

@Composable
fun SdkCredentialsCard(
    appId: String,
    merchantId: String,
    secretKey: String,
    hasExistingSecretKey: Boolean,
    isApplying: Boolean,
    isValid: Boolean,
    onAppIdChange: (String) -> Unit,
    onMerchantIdChange: (String) -> Unit,
    onSecretKeyChange: (String) -> Unit,
    onApply: () -> Unit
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
                Text(
                    text = "Taplink SDK Parameters",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.brandEmphasis,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                OutlinedTextField(value = appId, onValueChange = onAppIdChange, label = { Text("App ID (required)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = merchantId, onValueChange = onMerchantIdChange, label = { Text("Merchant ID (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = secretKey, onValueChange = onSecretKeyChange, label = { Text("Secret Key") }, placeholder = { if (hasExistingSecretKey && secretKey.isEmpty()) Text("••••••••") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), supportingText = { Text(if (hasExistingSecretKey && secretKey.isEmpty()) "Existing key hidden." else "Can be empty for some environments") })
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = rememberDebouncedClick(onClick = onApply), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = isValid && !isApplying) {
                    if (isApplying) { CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.onPrimary); Spacer(modifier = Modifier.width(8.dp)) }
                    Text("Save & Apply SDK Params")
                }
            }
        }
    }
}

@Composable
fun AppToAppConfiguration(
    appToAppMode: ConnectionPreferences.AppToAppMode,
    onAppToAppModeChange: (ConnectionPreferences.AppToAppMode) -> Unit,
    legacy: Boolean = false
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isTaproInstalled = remember {
        try {
            context.packageManager.getPackageInfo("com.sunmi.tapro", 0) != null
        } catch (_: Exception) {
            false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (legacy) "Install Tapro on this device. Choose On-Device for new integrations."
            else "Install Tapro on this device.",
            style = MaterialTheme.typography.bodyMedium
        )
        Surface(
            color = if (isTaproInstalled) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isTaproInstalled) Icons.Default.CheckCircle else Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isTaproInstalled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
                Text(
                    text = if (isTaproInstalled) "Tapro is installed (com.sunmi.tapro)"
                        else "Tapro app not detected on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isTaproInstalled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
        SettingsRadioRow(
            label = "CUSTOM · Tapro foreground payment screen",
            selected = appToAppMode == ConnectionPreferences.AppToAppMode.CUSTOM
        ) { onAppToAppModeChange(ConnectionPreferences.AppToAppMode.CUSTOM) }
    }
}

@Composable
fun CableConfiguration(
    cableProtocol: ConnectionPreferences.CableProtocol,
    onCableProtocolChange: (ConnectionPreferences.CableProtocol) -> Unit
) {
    Column {
        Text("Cable protocol", style = MaterialTheme.typography.labelLarge)
        ConnectionPreferences.CableProtocol.values().forEach { protocol ->
            SettingsRadioRow(getCableProtocolLabel(protocol), cableProtocol == protocol) {
                onCableProtocolChange(protocol)
            }
        }
    }
}

@Composable
private fun LanAddressList(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    // ConnectedDevicesSection polls the same directory while this screen is visible.
    val directory by com.sunmi.tapro.taplink.demo.di.DependencyProvider.terminalDirectory.state.collectAsStateWithLifecycle()
    val connection by DependencyProvider.connectionManager.connectionState.collectAsStateWithLifecycle()
    LanAddressListContent(state, directory, connection, onIntent)
}

@Composable
internal fun LanAddressListContent(
    state: SettingsState,
    directory: TerminalDirectoryState,
    connection: ConnectionState,
    onIntent: (SettingsIntent) -> Unit
) {
    val rows = state.lanEndpoints()
    fun update(index: Int, endpoint: LanEndpoint) {
        if (index == 0) {
            val legacy = state.selectedMode == ConnectionMode.LAN
            if (endpoint.ip != rows.first().ip) onIntent(if (legacy) SettingsIntent.UpdateIpAddress(endpoint.ip)
                else SettingsIntent.UpdateCrossDeviceIpAddress(endpoint.ip))
            if (endpoint.port != rows.first().port) onIntent(if (legacy) SettingsIntent.UpdatePort(endpoint.port)
                else SettingsIntent.UpdateCrossDevicePort(endpoint.port))
        } else {
            val extra = state.additionalEndpoints.toMutableList()
            extra[index - 1] = endpoint
            onIntent(SettingsIntent.UpdateAdditionalEndpoints(extra))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Use the same LAN as the payment terminal.", style = MaterialTheme.typography.bodySmall)
        rows.forEachIndexed { index, endpoint ->
            val key = endpoint.normalized()
            val endpointStatus = directory.lanStatus(endpoint, connection)
            val terminal = endpointStatus.terminal
            val editable = !endpointStatus.hasConnection && !state.isTesting
            Column {
                val ipField: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedTextField(value = endpoint.ip, onValueChange = { update(index, endpoint.copy(ip = it.trim())) },
                        label = { Text("IP address") }, singleLine = true, readOnly = !editable, enabled = !state.isTesting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier)
                }
                val portField: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedTextField(value = endpoint.port, onValueChange = { update(index, endpoint.copy(port = it)) },
                        label = { Text("Port") }, singleLine = true, readOnly = !editable, enabled = !state.isTesting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)
                }
                val removeButton: @Composable () -> Unit = {
                    if (index > 0) {
                        IconButton(enabled = editable, onClick = {
                            onIntent(SettingsIntent.UpdateAdditionalEndpoints(state.additionalEndpoints.filterIndexed { i, _ -> i != index - 1 }))
                        }) { Icon(Icons.Default.Close, contentDescription = "Remove terminal ${index + 1}") }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth / LocalDensity.current.fontScale < 400.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ipField(Modifier.fillMaxWidth())
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                portField(Modifier.weight(1f))
                                removeButton()
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ipField(Modifier.weight(1.7f))
                            portField(Modifier.weight(1f))
                            removeButton()
                        }
                    }
                }
                val status = when {
                    state.connectingEndpoint == key -> "Connecting…"
                    directory.error != null -> "Status unavailable: ${directory.error}"
                    terminal != null -> "${terminal.state} · ${terminal.availability} · ${terminal.modes.joinToString()}"
                    endpointStatus.connectedWithoutDetails -> "Connected"
                    else -> "Disconnected"
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(status, style = MaterialTheme.typography.bodySmall)
                        terminal?.let { Text("Network: ${it.networkStatus}", style = MaterialTheme.typography.bodySmall) }
                        state.endpointErrors[key]?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error) }
                        directory.endpointSerials[key]?.let { Text("SN: $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (endpointStatus.hasConnection) {
                        TextButton(enabled = !state.isTesting, onClick = { onIntent(SettingsIntent.DisconnectEndpoint(endpoint)) }) {
                            Text(if (endpointStatus.connectedWithoutDetails) "Disconnect all" else "Disconnect")
                        }
                    } else {
                        TextButton(enabled = !state.isTesting && state.isValidIpAddress(endpoint.ip) && endpoint.isValidPort(),
                            onClick = { onIntent(SettingsIntent.ConnectEndpoint(endpoint)) }) { Text("Connect") }
                    }
                }
            }
        }
        TextButton(enabled = !state.isTesting, onClick = {
            onIntent(SettingsIntent.UpdateAdditionalEndpoints(state.additionalEndpoints + LanEndpoint()))
        }) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Add terminal")
        }
    }
    if (state.lanBatchStatus.isNotEmpty()) {
        Text(state.lanBatchStatus, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun LanConfiguration(
    autoReconnect: Boolean,
    isAutoDiscovering: Boolean,
    isQrScanning: Boolean,
    onAutoReconnectChange: (Boolean) -> Unit,
    onAutoDiscover: () -> Unit,
    onScanQr: () -> Unit,
    addressList: @Composable () -> Unit
) {
    Column {
        addressList()
        LanAutoReconnectSetting(
            enabled = autoReconnect,
            onEnabledChange = onAutoReconnectChange
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ── New SDK features: auto-discover & QR scan connect ──────────────────
        val actionInProgress = isAutoDiscovering || isQrScanning
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = rememberDebouncedClick(onClick = onAutoDiscover),
                enabled = !actionInProgress,
                modifier = Modifier.weight(1f)
            ) {
                if (isAutoDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Auto Discover")
            }
            OutlinedButton(
                onClick = rememberDebouncedClick(onClick = onScanQr),
                enabled = !actionInProgress,
                modifier = Modifier.weight(1f)
            ) {
                if (isQrScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan terminal QR")
            }
        }
    }
}

@Composable
private fun LanAutoReconnectSetting(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    SettingsSwitchRow(
        label = "Auto reconnect",
        description = "Controls LAN discovery fallback, monitoring and reconnection. Reconnect to apply.",
        checked = enabled,
        onCheckedChange = onEnabledChange
    )
}

@Composable
fun CrossDeviceConfiguration(
    strategy: ConnectionPreferences.CrossDeviceStrategy,
    ipAddress: String,
    port: String,
    cableProtocol: ConnectionPreferences.CableProtocol,
    autoPreferLan: Boolean,
    onStrategyChange: (ConnectionPreferences.CrossDeviceStrategy) -> Unit,
    onIpAddressChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onCableProtocolChange: (ConnectionPreferences.CableProtocol) -> Unit
) {
    Column {
        TransportOptions(strategy, onStrategyChange)
        Spacer(modifier = Modifier.height(12.dp))

        // LAN host/port required for LAN strategy.
        if (strategy == ConnectionPreferences.CrossDeviceStrategy.LAN) {
            OutlinedTextField(
                value = ipAddress,
                onValueChange = onIpAddressChange,
                label = { Text("Terminal IP address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = port,
                onValueChange = onPortChange,
                label = { Text("Port") },
                placeholder = { Text("8443") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("Port number (8443-8463)") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Cable protocol is required for CABLE strategy.
        if (strategy == ConnectionPreferences.CrossDeviceStrategy.CABLE) {
            CableConfiguration(cableProtocol, onCableProtocolChange)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudConfiguration(
    state: SettingsState,
    onValueChange: (String, String) -> Unit,
    onAddOption: (String, String) -> Unit,
    onPushToTerminalChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CloudDropdownField("API Key", state.cloudApiKey, state.cloudApiKeyOptions,
            "apiKey", onValueChange, onAddOption, isMasked = true, required = true)
        CloudDropdownField("Base URL", state.cloudBaseUrl, state.cloudBaseUrlOptions,
            "baseUrl", onValueChange, onAddOption, required = true)
        CloudDropdownField("Cloud App ID", state.cloudAppId, state.cloudAppIdOptions,
            "appId", onValueChange, onAddOption, required = true)
        CloudDropdownField("Terminal SN", state.cloudTerminalSn, state.cloudTerminalSnOptions,
            "terminalSn", onValueChange, onAddOption)
        CloudDropdownField("Merchant ID", state.cloudMerchantId, state.cloudMerchantIdOptions,
            "merchantId", onValueChange, onAddOption, supportingText = "Leave blank to use the SDK Merchant ID.")
        CloudDropdownField("Transaction notify URL", state.cloudNotifyUrl, state.cloudNotifyUrlOptions,
            "notifyUrl", onValueChange, onAddOption)
        CloudDropdownField("Terminal event notify URL", state.cloudTerminalEventNotifyUrl, state.cloudTerminalEventNotifyUrlOptions,
            "terminalEventNotifyUrl", onValueChange, onAddOption)
        SettingsSwitchRow(
            label = "Push to Terminal",
            checked = state.cloudPushToTerminal,
            onCheckedChange = onPushToTerminalChange
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudDropdownField(
    label: String,
    value: String,
    options: List<CloudPreferences.LabeledOption>,
    fieldName: String,
    onValueChange: (String, String) -> Unit,
    onAddOption: (String, String) -> Unit,
    isMasked: Boolean = false,
    required: Boolean = false,
    supportingText: String = ""
) {
    var expanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var fieldVisible by remember { mutableStateOf(!isMasked) }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(fieldName, it) },
            label = { Text(if (required) "$label (required)" else label) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
            singleLine = true,
            readOnly = false,
            visualTransformation = if (isMasked && !fieldVisible) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = {
                Row {
                    if (isMasked) {
                        IconButton(onClick = { fieldVisible = !fieldVisible }) {
                            Icon(imageVector = if (fieldVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = if (fieldVisible) "Hide API key" else "Show API key")
                        }
                    }
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            supportingText = if (supportingText.isNotEmpty()) ({ Text(supportingText) }) else null
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(if (isMasked) maskValue(option.label) else option.label, maxLines = 1) },
                    onClick = rememberDebouncedClick { onValueChange(fieldName, option.value); expanded = false },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add new...", color = MaterialTheme.colorScheme.primary)
                    }
                },
                onClick = { expanded = false; showAddDialog = true },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
            )
        }
    }

    if (showAddDialog) {
        AddCloudOptionDialog(
            fieldLabel = label,
            isMasked = isMasked,
            onConfirm = { newValue -> onAddOption(fieldName, newValue); showAddDialog = false },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
fun AddCloudOptionDialog(
    fieldLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    isMasked: Boolean = false
) {
    var inputValue by remember { mutableStateOf("") }
    var showValue by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Add $fieldLabel",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = inputValue,
                onValueChange = { inputValue = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = fieldLabel },
                visualTransformation = if (isMasked && !showValue) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon = if (isMasked) {
                    {
                        IconButton(onClick = { showValue = !showValue }) {
                            Icon(
                                imageVector = if (showValue) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (showValue) "Hide API key" else "Show API key"
                            )
                        }
                    }
                } else null,
                singleLine = true
            )
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        confirmButton = {
            TextButton(
                onClick = rememberDebouncedClick { onConfirm(inputValue.trim()) },
                enabled = inputValue.trim().isNotEmpty()
            ) {
                Text(
                    "Add",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = rememberDebouncedClick(onClick = onDismiss)) {
                Text(
                    "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun SdkSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    var secretKeyVisible by remember { mutableStateOf(false) }

    Text("SDK environment", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SdkEnvironment.entries.forEach { environment ->
            FilterChip(
                selected = state.sdkEnvironment == environment,
                onClick = rememberDebouncedClick { onIntent(SettingsIntent.SwitchSdkEnvironment(environment)) },
                label = { Text(environment.name) }
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = state.sdkAppId,
        onValueChange = { onIntent(SettingsIntent.UpdateSdkAppId(it)) },
        label = { Text("App ID (required)") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = state.sdkMerchantId,
        onValueChange = { onIntent(SettingsIntent.UpdateSdkMerchantId(it)) },
        label = { Text("Merchant ID (optional)") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = state.sdkSecretKey,
        onValueChange = { onIntent(SettingsIntent.UpdateSdkSecretKey(it)) },
        label = { Text("Secret Key") },
        placeholder = { if (state.hasExistingSecretKey && state.sdkSecretKey.isEmpty()) Text("••••••••") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (secretKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { secretKeyVisible = !secretKeyVisible }) {
                Icon(
                    imageVector = if (secretKeyVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (secretKeyVisible) "Hide secret key" else "Show secret key"
                )
            }
        },
        supportingText = {
            Text(
                if (state.hasExistingSecretKey && state.sdkSecretKey.isEmpty()) {
                    "Existing key hidden. Enter new key to update."
                } else {
                    "Can be empty for some environments"
                }
            )
        }
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = state.sdkConfigTimeoutSeconds,
        onValueChange = { onIntent(SettingsIntent.UpdateSdkConfigTimeoutSeconds(it)) },
        label = { Text("TaplinkConfig Timeout") },
        suffix = { Text("s") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = {
            Text("Default: 180 seconds.")
        }
    )
    Spacer(modifier = Modifier.height(8.dp))
    SettingsSwitchRow(
        label = "Skip Tapro result page",
        description = "Off uses the SDK default (AUTO).",
        checked = state.sdkResultDisplaySkip,
        onCheckedChange = { onIntent(SettingsIntent.UpdateSdkResultDisplaySkip(it)) }
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = state.sdkRequestTimeoutMillis,
        onValueChange = { onIntent(SettingsIntent.UpdateSdkRequestTimeoutMillis(it)) },
        label = { Text("Per-request Timeout") },
        suffix = { Text("ms") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = {
            Text("Leave blank to use the SDK configuration timeout.")
        }
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(
        onClick = rememberDebouncedClick { onIntent(SettingsIntent.ApplySdkConfig) },
        modifier = Modifier.fillMaxWidth(),
        enabled = state.isSdkConfigValid() && !state.isApplyingSdkConfig
    ) {
        if (state.isApplyingSdkConfig) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text("Save & Apply")
    }
}
