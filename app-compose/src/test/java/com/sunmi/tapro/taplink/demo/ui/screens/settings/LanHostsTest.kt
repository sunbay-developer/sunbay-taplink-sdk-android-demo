package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import org.junit.Assert.*
import org.junit.Test

class LanHostsTest {
    private val lan = SettingsState(selectedMode = ConnectionMode.CROSS_DEVICE,
        crossDeviceStrategy = ConnectionPreferences.CrossDeviceStrategy.LAN)

    @Test fun freshListAndAddedRowDefaultTo8443() {
        assertEquals(listOf(LanEndpoint("", "8443")), lan.lanEndpoints())
        val state = lan.copy(crossDeviceIpAddress = "10.0.0.1", crossDevicePort = "9000",
            additionalEndpoints = listOf(LanEndpoint()))
        assertEquals(listOf(LanEndpoint("10.0.0.1", "9000"), LanEndpoint("", "8443")), state.lanEndpoints())
    }

    @Test fun sameIpOnDifferentPortsRetainsBothTargetsInOrder() {
        val second = LanEndpoint("10.0.0.1", "9001")
        val state = lan.copy(crossDeviceIpAddress = second.ip, additionalEndpoints = listOf(second, second))
        assertEquals(listOf(LanEndpoint(second.ip, "8443"), second), state.uniqueLanEndpoints())
        assertTrue(second.isValidPort())
        assertFalse(second.copy(port = "65536").isValidPort())
        assertFalse(second.copy(port = "").isValidPort())
    }

    @Test fun legacyLanUsesSavedFirstRowAndCableIgnoresLanList() {
        val state = lan.copy(selectedMode = ConnectionMode.LAN, ipAddress = "10.0.0.1", port = "8444")
        assertEquals(listOf(LanEndpoint("10.0.0.1", "8444")), state.lanEndpoints())
        assertTrue(lan.copy(crossDeviceStrategy = ConnectionPreferences.CrossDeviceStrategy.CABLE).lanEndpoints().isEmpty())
    }
}
