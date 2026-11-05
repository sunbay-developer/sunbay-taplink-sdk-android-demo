package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.FilterChip
import com.sunmi.tapro.taplink.demo.ui.components.observeTerminals
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.service.TerminalInfo
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick

@Composable
internal fun ProfileSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    if (state.selectedMode == ConnectionMode.CLOUD) {
        CloudProfileSection(state, onIntent)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val terminals = observeTerminals().terminals
        var selectedSn by rememberSaveable { mutableStateOf<String?>(null) }
        val targetSn = selectedSn?.takeIf { sn -> terminals.any { it.terminalSn == sn } }
            ?: terminals.firstOrNull()?.terminalSn
        if (terminals.isNotEmpty()) {
            Text("Terminal", style = MaterialTheme.typography.titleSmall)
            terminals.forEach { terminal ->
                FilterChip(
                    selected = targetSn == terminal.terminalSn,
                    onClick = { selectedSn = terminal.terminalSn },
                    enabled = !state.isProfileLoading,
                    label = { Text(terminal.terminalSn) }
                )
            }
        }

        Button(
            onClick = rememberDebouncedClick { onIntent(SettingsIntent.RefreshProfile(targetSn)) },
            enabled = !state.isProfileLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.isProfileLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.height(18.dp).width(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (state.isProfileLoading) "Refreshing Profile" else "Refresh Profile")
        }

        state.terminalInfo?.takeIf { targetSn == null || it.terminal.sn == targetSn }?.let { info ->
            MerchantProfileCard(info)
            DeviceProfileCard(info)
        } ?: Text(
            text = "Connect to Tapro and refresh to load the profile.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CloudProfileSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val page = state.cloudProfilePage
    var selectedSn by remember(page) { mutableStateOf(state.cloudTerminalSn) }
    var selecting by remember { mutableStateOf(false) }
    val terminal = page?.records?.firstOrNull { it.sn == selectedSn } ?: page?.records?.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !state.isProfileLoading,
                onClick = rememberDebouncedClick { onIntent(SettingsIntent.RefreshProfile(null)) }
            ) { Text("Refresh") }
            if (page?.nextToken != null) {
                OutlinedButton(enabled = !state.isProfileLoading, onClick = {
                    onIntent(SettingsIntent.NextProfilePage)
                }) { Text("Next page") }
            }
        }
        if (state.isProfileLoading) CircularProgressIndicator()
        if (page != null && page.records.isEmpty()) Text("No terminals")
        terminal?.let { device ->
            Box {
                OutlinedButton(onClick = { selecting = true }) { Text(device.sn) }
                DropdownMenu(expanded = selecting, onDismissRequest = { selecting = false }) {
                    page?.records.orEmpty().forEach { row ->
                        DropdownMenuItem(text = { Text(row.sn) }, onClick = {
                            selectedSn = row.sn
                            selecting = false
                        })
                    }
                }
            }
            ProfileCard(title = device.model ?: device.sn) {
                device.terminalId?.let { ProfileField("Terminal ID", it) }
                device.vendor?.let { ProfileField("Vendor", it) }
                device.createTime?.let { ProfileField("Created", it) }
                if (device.tidList.isNotEmpty()) {
                    IdentifierList("Processor TIDs", device.tidList, { it.tid }, { it.channelName.ifBlank { it.channelCode } })
                }
            }
            OutlinedButton(enabled = !state.isProfileLoading, onClick = { onIntent(SettingsIntent.UseCloudTerminal(device.sn)) }) {
                Text("Use for payments")
            }
        }
    }
}

@Composable
private fun MerchantProfileCard(info: TerminalInfo) {
    ProfileCard(title = "Merchant Information") {
        ProfileField("DBA Name", info.dbaName)
        ProfileField("Merchant ID", info.merchantId)
        ProfileField("MCC", info.mcc)
        ProfileField("Address", listOfNotNull(
            info.street,
            info.detailAddress,
            info.cityName,
            info.stateName,
            info.zipCode,
            info.country
        ).joinToString(", "))
        IdentifierList(
            title = "Merchant IDs",
            identifiers = info.midList,
            valueOf = { it.mid },
            labelOf = { it.channelName.ifBlank { it.channelCode } }
        )
    }
}

@Composable
private fun DeviceProfileCard(info: TerminalInfo) {
    ProfileCard(title = "Device Information") {
        ProfileField("Serial Number", info.terminal.sn)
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
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            modifier = Modifier.width(112.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value?.takeIf { it.isNotBlank() } ?: "Not available",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun <T> IdentifierList(
    title: String,
    identifiers: List<T>,
    valueOf: (T) -> String,
    labelOf: (T) -> String
) {
    Spacer(modifier = Modifier.height(6.dp))
    Text(title, style = MaterialTheme.typography.labelMedium)
    if (identifiers.isEmpty()) {
        Text(
            text = "Not available",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    identifiers.forEachIndexed { index, identifier ->
        if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        ProfileField(labelOf(identifier), valueOf(identifier))
    }
}


@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun CloudProfilePreview() {
    com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme {
        Column(Modifier.padding(16.dp)) {
            CloudProfileSection(
                SettingsState(
                    selectedMode = ConnectionMode.CLOUD,
                    cloudProfilePage = com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryPage(listOf(
                        com.sunmi.tapro.taplink.demo.service.cloud.CloudTerminalProfile(
                            "P3-SN12345", "T00012346", "SUNMI", "P3", "2026-11-05T09:00:00Z",
                            listOf(com.sunmi.tapro.taplink.demo.service.TerminalTid("TSYS", "TSYS", "12345678"))
                        )
                    ), null)
                ), {}
            )
        }
    }
}
