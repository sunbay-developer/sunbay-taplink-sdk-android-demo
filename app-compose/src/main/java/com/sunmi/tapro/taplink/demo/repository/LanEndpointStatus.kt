package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal

internal data class LanEndpointStatus(
    val terminal: DemoTerminal?,
    val connectedWithoutDetails: Boolean = false
) {
    val isConnected: Boolean get() = terminal?.state == "CONNECTED" || connectedWithoutDetails
    val hasConnection: Boolean get() = terminal != null || connectedWithoutDetails
}

internal fun TerminalDirectoryState.lanStatus(
    endpoint: LanEndpoint,
    connection: ConnectionState
): LanEndpointStatus {
    val terminal = terminalAt(endpoint)
    val active = connection as? ConnectionState.Connected
    // Legacy peers can connect without joining the SDK's verified-terminal registry.
    // Match the address captured by the callback, never the currently edited settings.
    val sameAddress = active != null &&
        active.mode in setOf(ConnectionMode.LAN, ConnectionMode.CROSS_DEVICE) &&
        active.lanEndpoint?.normalized() == endpoint.normalized()
    return LanEndpointStatus(terminal, connectedWithoutDetails = terminal == null && sameAddress)
}

internal fun TerminalDirectoryState.unlistedLanEndpoint(connection: ConnectionState): LanEndpoint? =
    (connection as? ConnectionState.Connected)?.lanEndpoint?.normalized()
        ?.takeIf { lanStatus(it, connection).connectedWithoutDetails }
