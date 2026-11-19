package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.service.MerchantMid
import com.sunmi.tapro.taplink.demo.service.Terminal
import com.sunmi.tapro.taplink.demo.service.TerminalInfo
import com.sunmi.tapro.taplink.demo.service.TerminalTid
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryPage
import com.sunmi.tapro.taplink.demo.service.cloud.CloudTerminalProfile
import com.sunmi.tapro.taplink.demo.ui.components.ConnectedDevicesSection
import com.sunmi.tapro.taplink.demo.ui.components.observeTerminals
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import java.util.Locale

@Composable
internal fun ProfileSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    if (state.selectedMode == ConnectionMode.CLOUD) {
        CloudProfileSection(state, onIntent)
        return
    }
    val terminals = observeTerminals().terminals
    LocalProfileContent(
        state = state,
        terminals = terminals,
        onIntent = onIntent
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalProfileContent(
    state: SettingsState,
    terminals: List<DemoTerminal>,
    onIntent: (SettingsIntent) -> Unit
) {
    var selectedSn by rememberSaveable { mutableStateOf<String?>(null) }
    val targetSn = selectedSn?.takeIf { sn -> terminals.any { it.terminalSn == sn } }
        ?: terminals.firstOrNull()?.terminalSn
    val activeInfo = state.profileFor(targetSn)
    val activeError = targetSn?.let { state.profileErrors[it] }
    val isTargetLoading = state.isProfileLoading && (targetSn == null || state.loadingProfileSn == targetSn)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ConnectedDevicesSection(
            selectedSn = targetSn,
            onSelectTerminal = { sn ->
                selectedSn = sn
                if (state.profileFor(sn) == null && !state.isProfileLoading) {
                    onIntent(SettingsIntent.RefreshProfile(sn))
                }
            }
        )

        TerminalDirectoryHeaderCard(
            terminals = terminals,
            selectedSn = targetSn,
            state = state,
            onSelectTerminal = { sn ->
                selectedSn = sn
                if (state.profileFor(sn) == null && !state.isProfileLoading) {
                    onIntent(SettingsIntent.RefreshProfile(sn))
                }
            },
            onRefreshSelected = { onIntent(SettingsIntent.RefreshProfile(targetSn)) },
            onRefreshAll = {
                onIntent(SettingsIntent.RefreshAllProfiles(terminals.map { it.terminalSn }))
            }
        )

        if (isTargetLoading && activeInfo == null) {
            LoadingProfileCard(
                label = targetSn?.let { "Querying $it..." } ?: "Querying terminal profile..."
            )
        }

        if (activeError != null) {
            ProfileErrorBanner(
                message = activeError,
                enabled = !state.isProfileLoading,
                onRetry = { onIntent(SettingsIntent.RefreshProfile(targetSn)) }
            )
        }

        if (activeInfo != null) {
            MerchantProfileCard(activeInfo)
            DeviceProfileCard(activeInfo, isRefreshing = isTargetLoading)
        } else if (!isTargetLoading && activeError == null) {
            EmptyProfileCard(
                icon = Icons.Outlined.PointOfSale,
                text = if (terminals.isEmpty()) {
                    "Connect to Tapro and refresh to load the profile."
                } else {
                    "Select a terminal or refresh to load its profile."
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TerminalDirectoryHeaderCard(
    terminals: List<DemoTerminal>,
    selectedSn: String?,
    state: SettingsState,
    onSelectTerminal: (String) -> Unit,
    onRefreshSelected: () -> Unit,
    onRefreshAll: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Surface(color = colors.brandSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Devices,
                        contentDescription = null,
                        tint = colors.brandEmphasis,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Terminal profile",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.brandEmphasis
                    )
                    if (terminals.size > 1) {
                        val loadedCount = terminals.count { state.profileFor(it.terminalSn) != null }
                        StatusPill(
                            text = "$loadedCount/${terminals.size} loaded",
                            containerColor = colors.surface.copy(alpha = 0.85f),
                            contentColor = colors.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (terminals.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        terminals.forEach { terminal ->
                            val isSelected = selectedSn == terminal.terminalSn
                            val isLoaded = state.profileFor(terminal.terminalSn) != null
                            val hasError = state.profileErrors.containsKey(terminal.terminalSn)
                            val isItemLoading = state.isProfileLoading && state.loadingProfileSn == terminal.terminalSn
                            TerminalSelectorChip(
                                serial = terminal.terminalSn,
                                modeLabel = formatModes(terminal.modes),
                                selected = isSelected,
                                isLoaded = isLoaded,
                                hasError = hasError,
                                isLoading = isItemLoading,
                                onClick = { onSelectTerminal(terminal.terminalSn) }
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isSingleLoading = state.isProfileLoading &&
                        (terminals.size <= 1 || state.loadingProfileSn == selectedSn)
                    Button(
                        onClick = rememberDebouncedClick(onClick = onRefreshSelected),
                        enabled = !state.isProfileLoading,
                        modifier = Modifier
                            .then(if (terminals.size <= 1) Modifier.fillMaxWidth() else Modifier)
                            .heightIn(min = if (terminals.size <= 1) 52.dp else 48.dp)
                    ) {
                        if (isSingleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Refreshing...")
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (terminals.size > 1) "Refresh selected" else "Refresh Profile")
                        }
                    }

                    if (terminals.size > 1) {
                        OutlinedButton(
                            onClick = rememberDebouncedClick(onClick = onRefreshAll),
                            enabled = !state.isProfileLoading,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            if (state.isProfileLoading && state.loadingProfileSn != null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Querying ${state.loadingProfileSn}...")
                            } else {
                                Text("Refresh all (${terminals.size})")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalSelectorChip(
    serial: String,
    modeLabel: String,
    selected: Boolean,
    isLoaded: Boolean,
    hasError: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (selected) colors.primaryContainer else colors.surface
    val borderColor = when {
        selected -> colors.primary
        hasError -> colors.error.copy(alpha = 0.6f)
        else -> colors.outlineVariant
    }
    val contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = buildString {
                    append("Terminal ")
                    append(serial)
                    if (selected) append(", selected")
                    if (isLoaded) append(", profile loaded")
                    if (hasError) append(", query error")
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                isLoading -> CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = colors.primary
                )
                selected -> Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.brandEmphasis
                )
                hasError -> Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.error
                )
                isLoaded -> Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colors.tertiary
                )
            }
            Column {
                Text(
                    text = serial,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
                if (modeLabel.isNotBlank()) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloudProfileSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val page = state.cloudProfilePage
    val records = page?.records.orEmpty()
    var selectedSn by rememberSaveable(records.map { it.sn }) {
        mutableStateOf(state.cloudTerminalSn.takeIf { sn -> records.any { it.sn == sn } } ?: records.firstOrNull()?.sn)
    }
    val terminal = records.firstOrNull { it.sn == selectedSn } ?: records.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Column {
                Surface(color = colors.brandSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudQueue,
                            contentDescription = null,
                            tint = colors.brandEmphasis,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Cloud terminals",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.brandEmphasis
                        )
                        if (records.isNotEmpty()) {
                            val suffix = if (page?.nextToken != null) "+" else ""
                            StatusPill(
                                text = "${records.size}$suffix found",
                                containerColor = colors.surface.copy(alpha = 0.85f),
                                contentColor = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (records.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            records.forEach { row ->
                                val isSelected = terminal?.sn == row.sn
                                val isActivePaymentTerminal = row.sn == state.cloudTerminalSn && state.cloudTerminalSn.isNotBlank()
                                TerminalSelectorChip(
                                    serial = row.sn,
                                    modeLabel = listOfNotNull(
                                        row.model?.takeIf { it.isNotBlank() },
                                        if (isActivePaymentTerminal) "Active" else null
                                    ).joinToString(" · "),
                                    selected = isSelected,
                                    isLoaded = isActivePaymentTerminal,
                                    hasError = false,
                                    isLoading = false,
                                    onClick = { selectedSn = row.sn }
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !state.isProfileLoading && !state.isLoadingMoreCloudProfiles,
                            onClick = rememberDebouncedClick { onIntent(SettingsIntent.RefreshProfile(null)) },
                            modifier = Modifier
                                .then(if (page?.nextToken == null) Modifier.fillMaxWidth() else Modifier)
                                .heightIn(min = 48.dp)
                        ) {
                            if (state.isProfileLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = colors.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Refreshing...")
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Refresh")
                            }
                        }

                        if (page?.nextToken != null) {
                            OutlinedButton(
                                enabled = !state.isProfileLoading && !state.isLoadingMoreCloudProfiles,
                                onClick = { onIntent(SettingsIntent.NextProfilePage) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                if (state.isLoadingMoreCloudProfiles) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Loading more...")
                                } else {
                                    Text("Load more")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.isProfileLoading && page == null) {
            LoadingProfileCard("Querying merchant terminals...")
        } else if (page != null && records.isEmpty()) {
            EmptyProfileCard(
                icon = Icons.Outlined.CloudQueue,
                text = "No cloud terminals found for this merchant."
            )
        } else if (page == null) {
            EmptyProfileCard(
                icon = Icons.Outlined.CloudQueue,
                text = "Refresh to discover terminals under this merchant."
            )
        }

        terminal?.let { device ->
            val isActive = device.sn == state.cloudTerminalSn && state.cloudTerminalSn.isNotBlank()
            ProfileCard(
                title = device.model?.takeIf { it.isNotBlank() } ?: device.sn,
                icon = Icons.Outlined.PointOfSale,
                badge = if (isActive) {
                    {
                        StatusPill(
                            text = "Active for payments",
                            containerColor = colors.tertiary.copy(alpha = 0.12f),
                            contentColor = colors.tertiary
                        )
                    }
                } else null
            ) {
                ProfileField("Serial Number", device.sn, monospace = true)
                device.terminalId?.takeIf { it.isNotBlank() }?.let { ProfileField("Terminal ID", it, monospace = true) }
                device.vendor?.takeIf { it.isNotBlank() }?.let { ProfileField("Vendor", it) }
                device.createTime?.takeIf { it.isNotBlank() }?.let { ProfileField("Created", it) }
                if (device.tidList.isNotEmpty()) {
                    IdentifierList(
                        title = "Processor TIDs",
                        identifiers = device.tidList,
                        valueOf = { it.tid },
                        labelOf = { it.channelName.ifBlank { it.channelCode } }
                    )
                }
                if (!isActive) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        enabled = !state.isProfileLoading,
                        onClick = { onIntent(SettingsIntent.UseCloudTerminal(device.sn)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text("Use for payments")
                    }
                }
            }
        }
    }
}

@Composable
private fun MerchantProfileCard(info: TerminalInfo) {
    val colors = MaterialTheme.colorScheme
    ProfileCard(
        title = "Merchant Information",
        icon = Icons.Outlined.Storefront,
        badge = info.mcc?.takeIf { it.isNotBlank() }?.let { mcc ->
            {
                StatusPill(
                    text = "MCC $mcc",
                    containerColor = colors.surface.copy(alpha = 0.85f),
                    contentColor = colors.onSurfaceVariant
                )
            }
        }
    ) {
        ProfileField("DBA Name", info.dbaName, emphasize = true)
        ProfileField("Merchant ID", info.merchantId, monospace = true)
        val address = listOfNotNull(
            info.street?.takeIf { it.isNotBlank() },
            info.detailAddress?.takeIf { it.isNotBlank() },
            info.cityName?.takeIf { it.isNotBlank() },
            info.stateName?.takeIf { it.isNotBlank() },
            info.zipCode?.takeIf { it.isNotBlank() },
            info.country?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        ProfileField("Address", address)
        IdentifierList(
            title = "Merchant IDs",
            identifiers = info.midList,
            valueOf = { it.mid },
            labelOf = { it.channelName.ifBlank { it.channelCode } }
        )
    }
}

@Composable
private fun DeviceProfileCard(info: TerminalInfo, isRefreshing: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    ProfileCard(
        title = "Device Information",
        icon = Icons.Outlined.PointOfSale,
        badge = {
            if (isRefreshing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                StatusPill(
                    text = "Loaded",
                    containerColor = colors.tertiary.copy(alpha = 0.12f),
                    contentColor = colors.tertiary
                )
            }
        }
    ) {
        ProfileField("Serial Number", info.terminal.sn, emphasize = true, monospace = true)
        ProfileField("Vendor", info.terminal.vendor)
        ProfileField("Model", info.terminal.model)
        IdentifierList(
            title = "Terminal IDs",
            identifiers = info.terminal.tidList,
            valueOf = { it.tid },
            labelOf = { it.channelName.ifBlank { it.channelCode } }
        )
    }
}

@Composable
private fun ProfileCard(
    title: String,
    icon: ImageVector,
    badge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Surface(color = colors.brandSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.brandEmphasis,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.brandEmphasis
                    )
                    badge?.invoke()
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String?,
    emphasize: Boolean = false,
    monospace: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val displayValue = value?.takeIf { it.isNotBlank() } ?: "Not available"
    val isMissing = value.isNullOrBlank()
    val valueStyle = if (emphasize) {
        MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif
        )
    } else {
        MaterialTheme.typography.bodyMedium.copy(
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        val stacked = maxWidth / LocalDensity.current.fontScale < 280.dp
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = displayValue,
                    style = valueStyle,
                    color = if (isMissing) colors.onSurfaceVariant else colors.onSurface
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = label,
                    modifier = Modifier.width(108.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = displayValue,
                    modifier = Modifier.weight(1f),
                    style = valueStyle,
                    color = if (isMissing) colors.onSurfaceVariant else colors.onSurface
                )
            }
        }
    }
}

@Composable
private fun <T> IdentifierList(
    title: String,
    identifiers: List<T>,
    valueOf: (T) -> String,
    labelOf: (T) -> String
) {
    val colors = MaterialTheme.colorScheme
    Spacer(modifier = Modifier.height(10.dp))
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = colors.onSurface
    )
    Spacer(modifier = Modifier.height(6.dp))
    if (identifiers.isEmpty()) {
        Text(
            text = "Not available",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        identifiers.forEach { identifier ->
            val channel = labelOf(identifier).ifBlank { "Channel" }
            val value = valueOf(identifier).ifBlank { "Not available" }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = channel,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun LoadingProfileCard(label: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyProfileCard(icon: ImageVector, text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProfileErrorBanner(
    message: String,
    enabled: Boolean,
    onRetry: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(
                onClick = onRetry,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Retry", fontWeight = FontWeight.SemiBold, color = colors.onErrorContainer)
            }
        }
    }
}

private fun formatModes(modes: List<String>): String =
    modes.distinct().joinToString(" · ") { mode ->
        when (mode.uppercase(Locale.ROOT)) {
            "LAN" -> "LAN"
            "CABLE", "USB" -> "USB"
            "APP_TO_APP" -> "App-to-app"
            else -> mode.lowercase(Locale.ROOT).replace('_', ' ')
                .replaceFirstChar { it.titlecase(Locale.ROOT) }
        }
    }

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun LocalMultiDeviceProfilePreview() {
    val infoA = TerminalInfo(
        merchantId = "MCH-8840291",
        dbaName = "Sunmi Flagship Coffee",
        mcc = "5814",
        country = "US",
        stateName = "CA",
        cityName = "San Jose",
        street = "120 Market St",
        detailAddress = "Suite 200",
        zipCode = "95113",
        midList = listOf(MerchantMid("TSYS", "TSYS", "MID-99001234")),
        terminal = Terminal(
            sn = "P3-SN12345",
            vendor = "SUNMI",
            model = "P3 MIX",
            tidList = listOf(TerminalTid("TSYS", "TSYS", "TID-12345678"))
        )
    )
    val terminals = listOf(
        DemoTerminal("P3-SN12345", "CONNECTED", "READY", listOf("LAN"), "ONLINE"),
        DemoTerminal("P2-SN67890", "CONNECTED", "READY", listOf("USB"), "ONLINE")
    )
    TaplinkTheme {
        Column(Modifier.padding(16.dp)) {
            LocalProfileContent(
                state = SettingsState(
                    terminalInfo = infoA,
                    terminalProfiles = mapOf("P3-SN12345" to infoA)
                ),
                terminals = terminals,
                onIntent = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun CloudProfilePreview() {
    TaplinkTheme {
        Column(Modifier.padding(16.dp)) {
            CloudProfileSection(
                SettingsState(
                    selectedMode = ConnectionMode.CLOUD,
                    cloudTerminalSn = "P3-SN12345",
                    cloudProfilePage = CloudQueryPage(
                        records = listOf(
                            CloudTerminalProfile(
                                "P3-SN12345", "T00012346", "SUNMI", "P3", "2026-11-05T09:00:00Z",
                                listOf(TerminalTid("TSYS", "TSYS", "12345678"))
                            ),
                            CloudTerminalProfile(
                                "P2-SN67890", "T00012399", "SUNMI", "P2", "2026-11-06T11:30:00Z",
                                listOf(TerminalTid("FD", "First Data", "87654321"))
                            )
                        ),
                        nextToken = "next-page-token"
                    )
                ),
                {}
            )
        }
    }
}
