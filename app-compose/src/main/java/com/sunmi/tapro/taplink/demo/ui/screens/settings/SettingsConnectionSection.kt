package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState
import com.sunmi.tapro.taplink.demo.repository.lanStatus
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.ui.components.observeTerminals
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.CloudPreferences
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import java.util.Locale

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

private fun getModeSubtitle(mode: ConnectionMode): String = when (mode) {
    ConnectionMode.ON_DEVICE -> "This device"
    ConnectionMode.CROSS_DEVICE -> "LAN or USB"
    ConnectionMode.SUB_SCREEN -> "Secondary display"
    ConnectionMode.CLOUD -> "Remote terminal"
    ConnectionMode.APP_TO_APP -> "Legacy mode"
    ConnectionMode.CABLE -> "Legacy mode"
    ConnectionMode.LAN -> "Legacy mode"
}

private fun getModeSetupTitle(mode: ConnectionMode): String = when (mode) {
    ConnectionMode.ON_DEVICE -> "On-Device Setup"
    ConnectionMode.CROSS_DEVICE -> "Cross-Device Setup"
    ConnectionMode.SUB_SCREEN -> "Sub-Screen Setup"
    ConnectionMode.CLOUD -> "Cloud Setup"
    ConnectionMode.APP_TO_APP -> "On-Device Setup (Legacy)"
    ConnectionMode.CABLE -> "Cable Setup (Legacy)"
    ConnectionMode.LAN -> "LAN Setup (Legacy)"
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

private fun getCableProtocolTitle(protocol: ConnectionPreferences.CableProtocol): String = when (protocol) {
    ConnectionPreferences.CableProtocol.USB_VSP -> "USB (VSP)"
    ConnectionPreferences.CableProtocol.USB_AOA -> "USB (AOA)"
    ConnectionPreferences.CableProtocol.RS232 -> "Serial (RS232)"
}

private fun getCableProtocolHint(protocol: ConnectionPreferences.CableProtocol): String = when (protocol) {
    ConnectionPreferences.CableProtocol.USB_VSP -> "Virtual serial port"
    ConnectionPreferences.CableProtocol.USB_AOA -> "Android Open Accessory"
    ConnectionPreferences.CableProtocol.RS232 -> "COM port cable"
}

private fun maskValue(value: String): String =
    if (value.length > 4) value.take(4) + "••••" else "••••"

private fun humanizeEnumLabel(value: String): String = value
    .lowercase(Locale.ROOT)
    .replace('_', ' ')
    .replaceFirstChar { it.titlecase(Locale.ROOT) }

private fun ConnectionMode.isLegacyMode(): Boolean =
    this == ConnectionMode.APP_TO_APP || this == ConnectionMode.CABLE || this == ConnectionMode.LAN

// ─── Section content composables ──────────────────────────────────────────────

/**
 * Connection section:
 * 1. Visual connection mode selector
 * 2. Focused mode setup card
 * 3. Connected devices overview
 * 4. Collapsible Developer & SDK settings
 */
@Composable
internal fun ConnectionSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ConnectionModeSelector(
            selectedMode = state.selectedMode,
            onSelectMode = { onIntent(SettingsIntent.SelectMode(it)) }
        )

        ModeSetupCard(
            mode = state.selectedMode
        ) {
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
        }

        AdvancedSdkSettingsCard(
            state = state,
            onIntent = onIntent
        )
    }
}

@Composable
private fun ConnectionModeSelector(
    selectedMode: ConnectionMode,
    onSelectMode: (ConnectionMode) -> Unit
) {
    val primaryModes = listOf(
        ConnectionMode.ON_DEVICE,
        ConnectionMode.CROSS_DEVICE,
        ConnectionMode.SUB_SCREEN,
        ConnectionMode.CLOUD
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (selectedMode.isLegacyMode()) {
            LegacyModeBanner(mode = selectedMode)
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val effectiveWidth = maxWidth / LocalDensity.current.fontScale
            val singleColumn = effectiveWidth < 280.dp
            if (singleColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    primaryModes.forEach { mode ->
                        ConnectionModeTile(
                            mode = mode,
                            selected = selectedMode == mode,
                            onClick = { onSelectMode(mode) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    primaryModes.chunked(2).forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowModes.forEach { mode ->
                                ConnectionModeTile(
                                    mode = mode,
                                    selected = selectedMode == mode,
                                    onClick = { onSelectMode(mode) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyModeBanner(mode: ConnectionMode) {
    val colors = MaterialTheme.colorScheme
    val warningColor = if (colors.surface.luminance() > 0.5f) Color(0xFF805008) else Color(0xFFEFC078)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = warningColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, warningColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = "Using ${getModeName(mode)}. Select a mode below to switch.",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = warningColor
        )
    }
}

@Composable
private fun ConnectionModeTile(
    mode: ConnectionMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (selected) colors.primaryContainer else colors.surface
    val borderColor = if (selected) colors.primary else colors.outlineVariant
    val borderWidth = if (selected) 1.5.dp else 1.dp
    val titleColor = if (selected) colors.onPrimaryContainer else colors.onSurface
    val subtitleColor = if (selected) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant
    val iconColor = if (selected) colors.brandEmphasis else colors.onSurfaceVariant

    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = rememberDebouncedClick(onClick = onClick)
            ),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = getModeIcon(mode),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = colors.brandEmphasis,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = getModeName(mode),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = getModeSubtitle(mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ModeSetupCard(
    mode: ConnectionMode,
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
                        imageVector = getModeIcon(mode),
                        contentDescription = null,
                        tint = colors.brandEmphasis,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = getModeSetupTitle(mode),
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
                content = content
            )
        }
    }
}

@Composable
private fun InlineStatusPill(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = accentColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = accentColor
        )
    }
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
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun SettingsRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = rememberDebouncedClick(onClick = onClick)
            )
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
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ConnectionPreferences.CrossDeviceStrategy.entries.forEach { strategy ->
            val isSelected = selected == strategy
            val icon = when (strategy) {
                ConnectionPreferences.CrossDeviceStrategy.LAN -> Icons.Default.Wifi
                ConnectionPreferences.CrossDeviceStrategy.CABLE -> Icons.Default.Cable
            }
            val label = when (strategy) {
                ConnectionPreferences.CrossDeviceStrategy.LAN -> "LAN"
                ConnectionPreferences.CrossDeviceStrategy.CABLE -> "USB / Cable"
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = rememberDebouncedClick { onChange(strategy) }
                    ),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) colors.primary else colors.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (isSelected) colors.brandEmphasis else colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CrossDeviceConfiguration(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TransportOptions(state.crossDeviceStrategy) {
            onIntent(SettingsIntent.UpdateCrossDeviceStrategy(it))
        }
        if (state.crossDeviceStrategy == ConnectionPreferences.CrossDeviceStrategy.LAN) {
            LanAddressList(state, onIntent)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LanAutoReconnectSetting(
                enabled = state.lanAutoReconnect,
                onEnabledChange = { onIntent(SettingsIntent.UpdateLanAutoReconnect(it)) }
            )
        } else {
            CableConfiguration(state.crossDeviceCableProtocol) {
                onIntent(SettingsIntent.UpdateCrossDeviceCableProtocol(it))
            }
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
            text = "Connect a secondary-display terminal over USB to mirror order details and ads.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                OutlinedTextField(
                    value = appId,
                    onValueChange = onAppIdChange,
                    label = { Text("App ID (required)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = merchantId,
                    onValueChange = onMerchantIdChange,
                    label = { Text("Merchant ID (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = secretKey,
                    onValueChange = onSecretKeyChange,
                    label = { Text("Secret Key") },
                    placeholder = { if (hasExistingSecretKey && secretKey.isEmpty()) Text("••••••••") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    supportingText = {
                        Text(
                            if (hasExistingSecretKey && secretKey.isEmpty()) "Existing key hidden."
                            else "Optional in some environments"
                        )
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = rememberDebouncedClick(onClick = onApply),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    enabled = isValid && !isApplying
                ) {
                    if (isApplying) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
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
    // Keep callback signature compatible; CUSTOM is currently the single foreground flow.
    @Suppress("UNUSED_VARIABLE")
    val ignoredMode = appToAppMode
    @Suppress("UNUSED_VARIABLE")
    val ignoredCallback = onAppToAppModeChange

    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isTaproInstalled = remember {
        try {
            context.packageManager.getPackageInfo("com.sunmi.tapro", 0) != null
        } catch (_: Exception) {
            false
        }
    }
    val statusColor = if (isTaproInstalled) colors.tertiary else colors.error
    val statusBg = if (isTaproInstalled) colors.tertiaryContainer else colors.errorContainer

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(statusBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTaproInstalled) Icons.Default.CheckCircle else Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = statusColor
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isTaproInstalled) "Tapro is ready" else "Tapro not installed",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    text = when {
                        !isTaproInstalled -> "Install Tapro on this device to accept payments."
                        legacy -> "Payments open directly in Tapro on this device. Switch to On-Device for new setups."
                        else -> "Payments open directly in Tapro on this device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CableConfiguration(
    cableProtocol: ConnectionPreferences.CableProtocol,
    onCableProtocolChange: (ConnectionPreferences.CableProtocol) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val protocols = listOf(
        ConnectionPreferences.CableProtocol.USB_VSP,
        ConnectionPreferences.CableProtocol.USB_AOA,
        ConnectionPreferences.CableProtocol.RS232
    )
    Column {
        Text(
            text = "Cable type",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        protocols.forEachIndexed { index, protocol ->
            val selected = cableProtocol == protocol
            if (index > 0) {
                HorizontalDivider(color = colors.outlineVariant)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = rememberDebouncedClick { onCableProtocolChange(protocol) }
                    )
                    .heightIn(min = 52.dp)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RadioButton(selected = selected, onClick = null)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = getCableProtocolTitle(protocol),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = colors.onSurface
                    )
                    Text(
                        text = getCableProtocolHint(protocol),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LanAddressList(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val directory = observeTerminals(pollAvailability = true)
    val connection by DependencyProvider.connectionManager.connectionState.collectAsStateWithLifecycle()
    LanAddressListContent(state, directory, connection, onIntent)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LanAddressListContent(
    state: SettingsState,
    directory: TerminalDirectoryState,
    connection: ConnectionState,
    onIntent: (SettingsIntent) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val rows = state.lanEndpoints()
    val connectedCount = rows.count { directory.lanStatus(it, connection).hasConnection }
    val summaryLabel = when {
        rows.size == 1 -> "Terminal address"
        connectedCount > 0 -> "Terminals ($connectedCount/${rows.size} connected)"
        else -> "Terminals (${rows.size})"
    }

    fun update(index: Int, endpoint: LanEndpoint) {
        if (index == 0) {
            val legacy = state.selectedMode == ConnectionMode.LAN
            if (endpoint.ip != rows.first().ip) {
                onIntent(
                    if (legacy) SettingsIntent.UpdateIpAddress(endpoint.ip)
                    else SettingsIntent.UpdateCrossDeviceIpAddress(endpoint.ip)
                )
            }
            if (endpoint.port != rows.first().port) {
                onIntent(
                    if (legacy) SettingsIntent.UpdatePort(endpoint.port)
                    else SettingsIntent.UpdateCrossDevicePort(endpoint.port)
                )
            }
        } else {
            val extra = state.additionalEndpoints.toMutableList()
            extra[index - 1] = endpoint
            onIntent(SettingsIntent.UpdateAdditionalEndpoints(extra))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summaryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    text = "Connect terminals on the same local network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            TextButton(
                enabled = !state.isTesting,
                onClick = rememberDebouncedClick {
                    onIntent(SettingsIntent.UpdateAdditionalEndpoints(state.additionalEndpoints + LanEndpoint()))
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        directory.error?.let { err ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.errorContainer
            ) {
                Text(
                    text = "Status unavailable: $err",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onErrorContainer
                )
            }
        }

        rows.forEachIndexed { index, endpoint ->
            LanEndpointItemCard(
                index = index,
                showIndexLabel = rows.size > 1,
                endpoint = endpoint,
                state = state,
                directory = directory,
                connection = connection,
                onEndpointChange = { updated -> update(index, updated) },
                onRemove = if (index > 0) {
                    {
                        onIntent(
                            SettingsIntent.UpdateAdditionalEndpoints(
                                state.additionalEndpoints.filterIndexed { i, _ -> i != index - 1 }
                            )
                        )
                    }
                } else null,
                onConnect = { onIntent(SettingsIntent.ConnectEndpoint(endpoint)) },
                onDisconnect = { onIntent(SettingsIntent.DisconnectEndpoint(endpoint)) }
            )
        }

        if (state.lanBatchStatus.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceContainerLow
            ) {
                Text(
                    text = state.lanBatchStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanEndpointItemCard(
    index: Int,
    showIndexLabel: Boolean,
    endpoint: LanEndpoint,
    state: SettingsState,
    directory: TerminalDirectoryState,
    connection: ConnectionState,
    onEndpointChange: (LanEndpoint) -> Unit,
    onRemove: (() -> Unit)?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val warningColor = if (colors.surface.luminance() > 0.5f) Color(0xFF805008) else Color(0xFFEFC078)
    val tabularBody = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
    val key = endpoint.normalized()
    val endpointStatus = directory.lanStatus(endpoint, connection)
    val terminal = endpointStatus.terminal
    val isConnecting = state.connectingEndpoint == key
    val editable = !endpointStatus.hasConnection && !state.isTesting && !isConnecting
    val canConnect = !state.isTesting && !isConnecting && state.isValidIpAddress(endpoint.ip) && endpoint.isValidPort()

    val (badgeLabel, badgeColor) = when {
        isConnecting -> "Connecting…" to colors.brandEmphasis
        directory.error != null -> "Status unavailable" to colors.error
        terminal != null -> {
            val availabilityLabel = humanizeEnumLabel(terminal.availability)
            val color = when (terminal.availability) {
                "READY" -> colors.tertiary
                "BUSY", "RECOVERING", "NOT_READY" -> warningColor
                else -> colors.onSurfaceVariant
            }
            availabilityLabel to color
        }
        endpointStatus.connectedWithoutDetails -> "Connected" to colors.tertiary
        else -> "Disconnected" to colors.onSurfaceVariant
    }

    val containerColor = if (endpointStatus.hasConnection) colors.brandSurface else colors.surfaceContainerLow
    val borderColor = if (endpointStatus.hasConnection) colors.primary.copy(alpha = 0.35f) else colors.outlineVariant

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card header: terminal label + status pill + optional remove action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (showIndexLabel) {
                        Text(
                            text = "Terminal ${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                    InlineStatusPill(
                        label = badgeLabel,
                        accentColor = badgeColor,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }

                if (onRemove != null) {
                    IconButton(
                        enabled = editable,
                        onClick = rememberDebouncedClick(onClick = onRemove),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove terminal ${index + 1}",
                            modifier = Modifier.size(18.dp),
                            tint = if (editable) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }
                }
            }

            // Address display: compact read-only summary when connected; editable inputs otherwise
            if (endpointStatus.hasConnection) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = endpoint.ip,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = ":${endpoint.port}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.onSurfaceVariant
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        directory.endpointSerials[key]?.let { sn ->
                            Text(
                                text = "SN $sn",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                        terminal?.let {
                            Row(
                                modifier = Modifier.align(Alignment.CenterVertically),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = colors.onSurfaceVariant
                                )
                                Text(
                                    text = "Internet ${humanizeEnumLabel(it.networkStatus).lowercase(Locale.ROOT)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                val ipField: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedTextField(
                        value = endpoint.ip,
                        onValueChange = { onEndpointChange(endpoint.copy(ip = it.trim())) },
                        label = { Text("IP address") },
                        placeholder = { Text("192.168.1.100") },
                        textStyle = tabularBody,
                        singleLine = true,
                        readOnly = !editable,
                        enabled = !state.isTesting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = MaterialTheme.shapes.medium,
                        modifier = modifier
                    )
                }
                val portField: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedTextField(
                        value = endpoint.port,
                        onValueChange = { onEndpointChange(endpoint.copy(port = it)) },
                        label = { Text("Port") },
                        textStyle = tabularBody,
                        singleLine = true,
                        readOnly = !editable,
                        enabled = !state.isTesting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = MaterialTheme.shapes.medium,
                        modifier = modifier
                    )
                }

                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth / LocalDensity.current.fontScale < 320.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ipField(Modifier.fillMaxWidth())
                            portField(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ipField(Modifier.weight(1.8f))
                            portField(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Endpoint error & action row
            val endpointError = state.endpointErrors[key]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    endpointError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }
                }

                if (endpointStatus.hasConnection) {
                    TextButton(
                        enabled = !state.isTesting,
                        onClick = rememberDebouncedClick(onClick = onDisconnect)
                    ) {
                        Text(if (endpointStatus.connectedWithoutDetails) "Disconnect all" else "Disconnect")
                    }
                } else {
                    TextButton(
                        enabled = canConnect,
                        onClick = rememberDebouncedClick(onClick = onConnect)
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Connecting…")
                        } else {
                            Text("Connect")
                        }
                    }
                }
            }
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        addressList()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LanAutoReconnectSetting(
            enabled = autoReconnect,
            onEnabledChange = onAutoReconnectChange
        )

        val actionInProgress = isAutoDiscovering || isQrScanning
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = rememberDebouncedClick(onClick = onAutoDiscover),
                enabled = !actionInProgress,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                if (isAutoDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Find Terminal")
            }
            OutlinedButton(
                onClick = rememberDebouncedClick(onClick = onScanQr),
                enabled = !actionInProgress,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                if (isQrScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan QR")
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
        description = "Automatically reconnect when the connection drops. Reconnect to apply.",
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
    @Suppress("UNUSED_VARIABLE")
    val ignoredPreferLan = autoPreferLan
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TransportOptions(strategy, onStrategyChange)

        if (strategy == ConnectionPreferences.CrossDeviceStrategy.LAN) {
            OutlinedTextField(
                value = ipAddress,
                onValueChange = onIpAddressChange,
                label = { Text("Terminal IP address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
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
        }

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
    var advancedExpanded by rememberSaveable { mutableStateOf(state.cloudBaseUrl.isBlank()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CloudDropdownField(
            label = "API Key",
            value = state.cloudApiKey,
            options = state.cloudApiKeyOptions,
            fieldName = "apiKey",
            onValueChange = onValueChange,
            onAddOption = onAddOption,
            isMasked = true,
            required = true
        )
        CloudDropdownField(
            label = "Cloud App ID",
            value = state.cloudAppId,
            options = state.cloudAppIdOptions,
            fieldName = "appId",
            onValueChange = onValueChange,
            onAddOption = onAddOption,
            required = true
        )
        CloudDropdownField(
            label = "Terminal SN",
            value = state.cloudTerminalSn,
            options = state.cloudTerminalSnOptions,
            fieldName = "terminalSn",
            onValueChange = onValueChange,
            onAddOption = onAddOption
        )
        SettingsSwitchRow(
            label = "Push to terminal",
            description = "Send payment requests directly to the selected terminal.",
            checked = state.cloudPushToTerminal,
            onCheckedChange = onPushToTerminalChange
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { advancedExpanded = !advancedExpanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Server & webhook options",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!advancedExpanded) {
                    Text(
                        text = state.cloudBaseUrl.ifBlank { "Base URL required" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.cloudBaseUrl.isBlank()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = if (advancedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (advancedExpanded) "Collapse server options" else "Expand server options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = advancedExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CloudDropdownField(
                    label = "Base URL",
                    value = state.cloudBaseUrl,
                    options = state.cloudBaseUrlOptions,
                    fieldName = "baseUrl",
                    onValueChange = onValueChange,
                    onAddOption = onAddOption,
                    required = true
                )
                CloudDropdownField(
                    label = "Merchant ID",
                    value = state.cloudMerchantId,
                    options = state.cloudMerchantIdOptions,
                    fieldName = "merchantId",
                    onValueChange = onValueChange,
                    onAddOption = onAddOption,
                    supportingText = "Optional. Uses SDK Merchant ID if left blank."
                )
                CloudDropdownField(
                    label = "Transaction notify URL",
                    value = state.cloudNotifyUrl,
                    options = state.cloudNotifyUrlOptions,
                    fieldName = "notifyUrl",
                    onValueChange = onValueChange,
                    onAddOption = onAddOption
                )
                CloudDropdownField(
                    label = "Terminal event notify URL",
                    value = state.cloudTerminalEventNotifyUrl,
                    options = state.cloudTerminalEventNotifyUrlOptions,
                    fieldName = "terminalEventNotifyUrl",
                    onValueChange = onValueChange,
                    onAddOption = onAddOption
                )
            }
        }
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
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            singleLine = true,
            readOnly = false,
            shape = MaterialTheme.shapes.medium,
            visualTransformation = if (isMasked && !fieldVisible) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = {
                Row {
                    if (isMasked) {
                        IconButton(onClick = { fieldVisible = !fieldVisible }) {
                            Icon(
                                imageVector = if (fieldVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (fieldVisible) "Hide API key" else "Show API key"
                            )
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
                    onClick = rememberDebouncedClick {
                        onValueChange(fieldName, option.value)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add new...", color = MaterialTheme.colorScheme.primary)
                    }
                },
                onClick = {
                    expanded = false
                    showAddDialog = true
                },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
            )
        }
    }

    if (showAddDialog) {
        AddCloudOptionDialog(
            fieldLabel = label,
            isMasked = isMasked,
            onConfirm = { newValue ->
                onAddOption(fieldName, newValue)
                showAddDialog = false
            },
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
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = fieldLabel },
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
private fun AdvancedSdkSettingsCard(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(!state.isSdkConfigValid()) }
    var secretKeyVisible by remember { mutableStateOf(false) }
    val summaryText = if (state.sdkAppId.isNotBlank()) {
        "${state.sdkEnvironment.name} · App ${maskValue(state.sdkAppId)}"
    } else {
        "${state.sdkEnvironment.name} · App ID required"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Developer & SDK Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.isSdkConfigValid()) colors.onSurfaceVariant else colors.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse developer settings" else "Expand developer settings",
                    tint = colors.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Environment",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SdkEnvironment.entries.forEach { environment ->
                                FilterChip(
                                    selected = state.sdkEnvironment == environment,
                                    onClick = rememberDebouncedClick {
                                        onIntent(SettingsIntent.SwitchSdkEnvironment(environment))
                                    },
                                    label = { Text(environment.name) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.sdkAppId,
                            onValueChange = { onIntent(SettingsIntent.UpdateSdkAppId(it)) },
                            label = { Text("App ID (required)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                        OutlinedTextField(
                            value = state.sdkMerchantId,
                            onValueChange = { onIntent(SettingsIntent.UpdateSdkMerchantId(it)) },
                            label = { Text("Merchant ID (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                        OutlinedTextField(
                            value = state.sdkSecretKey,
                            onValueChange = { onIntent(SettingsIntent.UpdateSdkSecretKey(it)) },
                            label = { Text("Secret Key") },
                            placeholder = {
                                if (state.hasExistingSecretKey && state.sdkSecretKey.isEmpty()) Text("••••••••")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            visualTransformation = if (secretKeyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { secretKeyVisible = !secretKeyVisible }) {
                                    Icon(
                                        imageVector = if (secretKeyVisible) {
                                            Icons.Default.Visibility
                                        } else {
                                            Icons.Default.VisibilityOff
                                        },
                                        contentDescription = if (secretKeyVisible) {
                                            "Hide secret key"
                                        } else {
                                            "Show secret key"
                                        }
                                    )
                                }
                            },
                            supportingText = {
                                Text(
                                    if (state.hasExistingSecretKey && state.sdkSecretKey.isEmpty()) {
                                        "Saved key hidden. Enter a new key to replace it."
                                    } else {
                                        "Optional in some environments"
                                    }
                                )
                            }
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        Text(
                            text = "Payment Behavior",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                        SettingsSwitchRow(
                            label = "Skip result screen on terminal",
                            description = "Configured at TaplinkSDK.init(). Off by default (AUTO shows result screen); turn on to pass SKIP and return to POS automatically.",
                            checked = state.sdkResultDisplaySkip,
                            onCheckedChange = { onIntent(SettingsIntent.UpdateSdkResultDisplaySkip(it)) }
                        )
                        OutlinedTextField(
                            value = state.sdkConfigTimeoutSeconds,
                            onValueChange = { onIntent(SettingsIntent.UpdateSdkConfigTimeoutSeconds(it)) },
                            label = { Text("Connection timeout") },
                            suffix = { Text("s") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            supportingText = { Text("Default: 180 seconds") }
                        )
                        OutlinedTextField(
                            value = state.sdkRequestTimeoutMillis,
                            onValueChange = { onIntent(SettingsIntent.UpdateSdkRequestTimeoutMillis(it)) },
                            label = { Text("Request timeout") },
                            suffix = { Text("ms") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            supportingText = { Text("Optional. Overrides default timeout.") }
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = rememberDebouncedClick { onIntent(SettingsIntent.ApplySdkConfig) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            enabled = state.isSdkConfigValid() && !state.isApplyingSdkConfig
                        ) {
                            if (state.isApplyingSdkConfig) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Apply SDK Settings")
                        }
                    }
                }
            }
        }
    }
}
