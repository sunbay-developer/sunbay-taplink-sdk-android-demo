package com.sunmi.tapro.taplink.saf.ui.screens.usb

import android.app.Application
import android.content.Context
import android.hardware.usb.UsbManager
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class UsbDeviceViewModel(application: Application) : AndroidViewModel(application) {
    private val usbManager = application.getSystemService(Context.USB_SERVICE) as UsbManager
    private val _state = MutableStateFlow(UsbDeviceState())

    val state: StateFlow<UsbDeviceState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun handleIntent(intent: UsbDeviceIntent) {
        when (intent) {
            UsbDeviceIntent.Refresh -> refresh()
        }
    }

    private fun refresh() {
        runCatching {
            usbManager.deviceList.values
                .map { device ->
                    val hasPermission = usbManager.hasPermission(device)
                    UsbDeviceInfo(
                        deviceId = device.deviceId,
                        deviceName = device.deviceName,
                        productName = device.productName,
                        manufacturerName = device.manufacturerName,
                        vendorId = "0x%04X".format(device.vendorId),
                        productId = "0x%04X".format(device.productId),
                        deviceClass = device.deviceClass,
                        deviceSubclass = device.deviceSubclass,
                        deviceProtocol = device.deviceProtocol,
                        version = device.version,
                        serialNumber = if (hasPermission) device.serialNumber else null,
                        interfaceCount = device.interfaceCount,
                        configurations = (0 until device.configurationCount).map { index ->
                            val configuration = device.getConfiguration(index)
                            UsbConfigurationInfo(
                                id = configuration.id,
                                name = configuration.name,
                                selfPowered = configuration.isSelfPowered,
                                remoteWakeup = configuration.isRemoteWakeup,
                                maxPower = configuration.maxPower,
                                interfaces = (0 until configuration.interfaceCount).map { interfaceIndex ->
                                    val usbInterface = configuration.getInterface(interfaceIndex)
                                    UsbInterfaceInfo(
                                        id = usbInterface.id,
                                        alternateSetting = usbInterface.alternateSetting,
                                        name = usbInterface.name,
                                        interfaceClass = usbInterface.interfaceClass,
                                        interfaceSubclass = usbInterface.interfaceSubclass,
                                        interfaceProtocol = usbInterface.interfaceProtocol,
                                        endpoints = (0 until usbInterface.endpointCount).map { endpointIndex ->
                                            val endpoint = usbInterface.getEndpoint(endpointIndex)
                                            UsbEndpointInfo(
                                                address = endpoint.address,
                                                attributes = endpoint.attributes,
                                                direction = endpoint.direction,
                                                endpointNumber = endpoint.endpointNumber,
                                                type = endpoint.type,
                                                maxPacketSize = endpoint.maxPacketSize,
                                                interval = endpoint.interval,
                                            )
                                        },
                                    )
                                },
                            )
                        },
                        hasPermission = hasPermission,
                    )
                }
                .sortedWith(compareBy(UsbDeviceInfo::vendorId, UsbDeviceInfo::productId))
        }.onSuccess { devices ->
            _state.update { it.copy(devices = devices, errorMessage = null) }
        }.onFailure { error ->
            _state.update {
                it.copy(
                    devices = emptyList(),
                    errorMessage = error.message ?: error.javaClass.simpleName,
                )
            }
        }
    }
}
