package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import org.junit.Assert.*
import org.junit.Test

class LanEndpointStatusTest {
    private val endpoint = LanEndpoint("192.168.188.155", "8443")
    private val connected = ConnectionState.Connected(ConnectionMode.CROSS_DEVICE, "unknown", "unknown", endpoint)

    @Test fun legacyConnectionSurvivesEmptyDeviceSnapshotsWithoutInventingAnSn() {
        val directory = TerminalDirectoryState().bound(endpoint, "unknown").refreshed(emptyList())
        val status = directory.lanStatus(endpoint, connected)
        assertTrue(status.isConnected)
        assertTrue(status.connectedWithoutDetails)
        assertNull(status.terminal)
        assertTrue(directory.endpointSerials.isEmpty())
        assertTrue(directory.terminals.isEmpty())
        assertNull(directory.selectedSn)
        assertEquals(endpoint, directory.unlistedLanEndpoint(connected))
    }

    @Test fun onlyTheActualAddressAndPortAreConnected() {
        val directory = TerminalDirectoryState()
        assertTrue(directory.lanStatus(endpoint.copy(ip = " 192.168.188.155 "), connected).isConnected)
        assertFalse(directory.lanStatus(endpoint.copy(ip = "192.168.188.156"), connected).isConnected)
        assertFalse(directory.lanStatus(endpoint.copy(port = "8444"), connected).isConnected)
        assertTrue(directory.lanStatus(endpoint, connected.copy(deviceId = "known-after-init")).isConnected)
    }

    @Test fun lostOrSupersededConnectionsDoNotLeaveLegacyRowsConnected() {
        val directory = TerminalDirectoryState()
        assertTrue(directory.lanStatus(endpoint, connected).hasConnection)
        listOf(ConnectionState.Disconnected, ConnectionState.Connecting, ConnectionState.Error("212", "Connection lost"),
            connected.copy(lanEndpoint = endpoint.copy(ip = "192.168.188.156")))
            .forEach { assertFalse(directory.lanStatus(endpoint, it).hasConnection) }
        assertNull(directory.unlistedLanEndpoint(ConnectionState.Disconnected))
    }

    @Test fun otherTransportsAndMissingAddressesCannotConnectALanRow() {
        val directory = TerminalDirectoryState()
        listOf(ConnectionMode.CLOUD, ConnectionMode.CABLE, ConnectionMode.ON_DEVICE, ConnectionMode.SUB_SCREEN)
            .forEach { assertFalse(directory.lanStatus(endpoint, connected.copy(mode = it)).hasConnection) }
        assertFalse(directory.lanStatus(endpoint, connected.copy(lanEndpoint = null)).hasConnection)
        assertTrue(directory.lanStatus(endpoint, connected.copy(mode = ConnectionMode.LAN)).isConnected)
    }

    @Test fun verifiedSnapshotsKeepRecoveryAndAvailabilityAuthoritative() {
        val terminal = DemoTerminal("A", "RECOVERING", "RECOVERING", listOf("LAN"))
        val directory = TerminalDirectoryState().bound(endpoint, "A").refreshed(listOf(terminal))
        val status = directory.lanStatus(endpoint, connected.copy(deviceId = "A"))
        assertEquals(terminal, status.terminal)
        assertFalse(status.isConnected)
        assertTrue(status.hasConnection)
        assertFalse(status.connectedWithoutDetails)
        assertNull(directory.unlistedLanEndpoint(connected.copy(deviceId = "A")))
    }

    @Test fun legacyConnectionDoesNotHideAnotherRegisteredTerminal() {
        val other = endpoint.copy(port = "8444")
        val terminal = DemoTerminal("B", "CONNECTED", "BUSY", listOf("LAN"))
        val directory = TerminalDirectoryState().bound(other, "B").refreshed(listOf(terminal))
        assertTrue(directory.lanStatus(endpoint, connected).connectedWithoutDetails)
        assertEquals(terminal, directory.lanStatus(other, connected).terminal)
        assertFalse(directory.lanStatus(other, connected).connectedWithoutDetails)
    }

    @Test fun disconnectingLastVerifiedTerminalClearsGlobalConnectedState() {
        val sn = "P339252L11100"
        val current = ConnectionState.Connected(ConnectionMode.CROSS_DEVICE, sn, "0.0.9.0", endpoint)
        val directory = TerminalDirectoryState().bound(endpoint, sn).refreshed(emptyList())
        val updated = reconcileConnectionState(current, setOf(sn), emptyList(), directory::endpointFor)
        assertEquals(ConnectionState.Disconnected, updated)
        assertFalse(directory.lanStatus(endpoint, updated).isConnected)
    }

    @Test fun disconnectingActiveVerifiedTerminalFallsBackToRemainingConnectedTerminal() {
        val other = endpoint.copy(port = "8444")
        val remaining = DemoTerminal("A", "CONNECTED", "READY", listOf("LAN"))
        val directory = TerminalDirectoryState().bound(endpoint, "A").bound(other, "B").refreshed(listOf(remaining))
        val current = ConnectionState.Connected(ConnectionMode.CROSS_DEVICE, "B", "0.0.9.0", other)
        val updated = reconcileConnectionState(current, setOf("B"), listOf(remaining), directory::endpointFor)
        assertEquals(ConnectionState.Connected(ConnectionMode.CROSS_DEVICE, "A", "", endpoint), updated)
        assertFalse(directory.lanStatus(other, updated).isConnected)
        assertTrue(directory.lanStatus(endpoint, updated).isConnected)
    }

    @Test fun disconnectingOtherTerminalKeepsLegacyAndUnrelatedConnectionsIntact() {
        val other = endpoint.copy(port = "8444")
        val directory = TerminalDirectoryState().bound(other, "B").refreshed(emptyList())
        assertEquals(connected, reconcileConnectionState(connected, setOf("B"), emptyList(), directory::endpointFor))
        val cloud = ConnectionState.Connected(ConnectionMode.CLOUD, "B", "Cloud")
        assertEquals(cloud, reconcileConnectionState(cloud, setOf("B"), emptyList(), directory::endpointFor))
        assertEquals(connected, reconcileConnectionState(connected, emptySet(), emptyList(), directory::endpointFor))
    }
}
