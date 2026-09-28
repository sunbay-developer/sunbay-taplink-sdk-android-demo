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
                    UsbDeviceInfo(
                        deviceId = device.deviceId,
                        deviceName = device.deviceName,
                        productName = device.productName,
                        manufacturerName = device.manufacturerName,
                        vendorId = "0x%04X".format(device.vendorId),
                        productId = "0x%04X".format(device.productId),
                        interfaceCount = device.interfaceCount,
                        hasPermission = usbManager.hasPermission(device),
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
