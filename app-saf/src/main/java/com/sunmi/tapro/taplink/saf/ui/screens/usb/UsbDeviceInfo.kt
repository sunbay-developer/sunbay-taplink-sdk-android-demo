package com.sunmi.tapro.taplink.saf.ui.screens.usb

/** USB host 枚举到的设备信息，仅用于 ProductName 验证页面。 */
data class UsbDeviceInfo(
    val deviceId: Int,
    val deviceName: String,
    val productName: String?,
    val manufacturerName: String?,
    val vendorId: String,
    val productId: String,
    val interfaceCount: Int,
    val hasPermission: Boolean,
)
