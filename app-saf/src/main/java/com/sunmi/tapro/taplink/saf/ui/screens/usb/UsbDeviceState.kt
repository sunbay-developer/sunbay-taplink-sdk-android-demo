package com.sunmi.tapro.taplink.saf.ui.screens.usb

data class UsbDeviceState(
    val devices: List<UsbDeviceInfo> = emptyList(),
    val errorMessage: String? = null,
)

sealed interface UsbDeviceIntent {
    data object Refresh : UsbDeviceIntent
}
