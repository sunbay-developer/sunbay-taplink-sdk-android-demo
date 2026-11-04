package com.sunmi.tapro.taplink.saf.ui.screens.usb

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsbDeviceScreen(
    onNavigateBack: () -> Unit,
    viewModel: UsbDeviceViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.handleIntent(UsbDeviceIntent.Refresh)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("USB Devices") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.handleIntent(UsbDeviceIntent.Refresh) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh USB devices")
                    }
                },
            )
        },
    ) { contentPadding ->
        when {
            state.errorMessage != null -> UsbDeviceMessage(
                message = "Failed to read USB devices\n${state.errorMessage}",
                modifier = Modifier.padding(contentPadding),
            )

            state.devices.isEmpty() -> UsbDeviceMessage(
                message = "No USB devices found",
                modifier = Modifier.padding(contentPadding),
                onRefresh = { viewModel.handleIntent(UsbDeviceIntent.Refresh) },
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = "Product Name is read directly from UsbDevice.productName.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(state.devices, key = UsbDeviceInfo::deviceId) { device ->
                    UsbDeviceCard(device)
                }
            }
        }
    }
}

@Composable
private fun UsbDeviceMessage(
    message: String,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Default.Usb,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = message,
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        onRefresh?.let {
            OutlinedButton(onClick = it, modifier = Modifier.padding(top = 12.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Text("Refresh", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun UsbDeviceCard(device: UsbDeviceInfo) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = device.productName ?: "<ProductName unavailable>",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            DeviceInfoRow("Device ID", device.deviceId.toString())
            DeviceInfoRow("Device path", device.deviceName)
            DeviceInfoRow("Manufacturer", device.manufacturerName ?: "<unavailable>")
            DeviceInfoRow("VID / PID", "${device.vendorId} / ${device.productId}")
            DeviceInfoRow(
                "Device class / subclass / protocol",
                "${device.deviceClass.toUsbHex()} / ${device.deviceSubclass.toUsbHex()} / ${device.deviceProtocol.toUsbHex()}",
            )
            DeviceInfoRow("Version", device.version ?: "<unavailable>")
            DeviceInfoRow(
                "Serial number",
                device.serialNumber ?: if (device.hasPermission) "<unavailable>" else "<permission required>",
            )
            DeviceInfoRow("Interfaces", device.interfaceCount.toString())
            DeviceInfoRow("Configurations", device.configurations.size.toString())
            DeviceInfoRow("USB permission", if (device.hasPermission) "Granted" else "Not granted")

            device.configurations.forEachIndexed { configurationIndex, configuration ->
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Configuration ${configurationIndex + 1}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                DeviceInfoRow("ID", configuration.id.toString())
                DeviceInfoRow("Name", configuration.name ?: "<unavailable>")
                DeviceInfoRow(
                    "Self powered / remote wakeup",
                    "${configuration.selfPowered} / ${configuration.remoteWakeup}",
                )
                DeviceInfoRow("Max power", "${configuration.maxPower} mA")

                configuration.interfaces.forEachIndexed { interfaceIndex, usbInterface ->
                    Text(
                        text = "Interface ${interfaceIndex + 1}",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    DeviceInfoRow("ID / alternate setting", "${usbInterface.id} / ${usbInterface.alternateSetting}")
                    DeviceInfoRow("Name", usbInterface.name ?: "<unavailable>")
                    DeviceInfoRow(
                        "Class / subclass / protocol",
                        "${usbInterface.interfaceClass.toUsbHex()} / ${usbInterface.interfaceSubclass.toUsbHex()} / ${usbInterface.interfaceProtocol.toUsbHex()}",
                    )
                    DeviceInfoRow("Endpoints", usbInterface.endpoints.size.toString())

                    usbInterface.endpoints.forEachIndexed { endpointIndex, endpoint ->
                        Text(
                            text = "Endpoint ${endpointIndex + 1}",
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        DeviceInfoRow("Address / number", "${endpoint.address.toUsbHex()} / ${endpoint.endpointNumber}")
                        DeviceInfoRow(
                            "Direction / type",
                            "${endpoint.direction.toUsbDirection()} / ${endpoint.type.toUsbTransferType()}",
                        )
                        DeviceInfoRow(
                            "Attributes / max packet size / interval",
                            "${endpoint.attributes.toUsbHex()} / ${endpoint.maxPacketSize} / ${endpoint.interval}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.35f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.65f),
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
        )
    }
}

private fun Int.toUsbHex(): String = "0x%02X".format(this)

private fun Int.toUsbDirection(): String = when (this) {
    0 -> "OUT (0)"
    0x80 -> "IN (128)"
    else -> "Unknown ($this)"
}

private fun Int.toUsbTransferType(): String = when (this and 0x03) {
    0 -> "Control (0)"
    1 -> "Isochronous (1)"
    2 -> "Bulk (2)"
    3 -> "Interrupt (3)"
    else -> "Unknown ($this)"
}
