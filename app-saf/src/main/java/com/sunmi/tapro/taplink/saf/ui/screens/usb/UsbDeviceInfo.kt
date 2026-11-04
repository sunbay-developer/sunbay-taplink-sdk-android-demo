package com.sunmi.tapro.taplink.saf.ui.screens.usb

/** USB host 枚举到的设备及其完整描述符信息。 */
data class UsbDeviceInfo(
    val deviceId: Int,
    val deviceName: String,
    val productName: String?,
    val manufacturerName: String?,
    val vendorId: String,
    val productId: String,
    val deviceClass: Int,
    val deviceSubclass: Int,
    val deviceProtocol: Int,
    val version: String?,
    val serialNumber: String?,
    val interfaceCount: Int,
    val configurations: List<UsbConfigurationInfo>,
    val hasPermission: Boolean,
)

data class UsbConfigurationInfo(
    val id: Int,
    val name: String?,
    val selfPowered: Boolean,
    val remoteWakeup: Boolean,
    val maxPower: Int,
    val interfaces: List<UsbInterfaceInfo>,
)

data class UsbInterfaceInfo(
    val id: Int,
    val alternateSetting: Int,
    val name: String?,
    val interfaceClass: Int,
    val interfaceSubclass: Int,
    val interfaceProtocol: Int,
    val endpoints: List<UsbEndpointInfo>,
)

data class UsbEndpointInfo(
    val address: Int,
    val attributes: Int,
    val direction: Int,
    val endpointNumber: Int,
    val type: Int,
    val maxPacketSize: Int,
    val interval: Int,
)
