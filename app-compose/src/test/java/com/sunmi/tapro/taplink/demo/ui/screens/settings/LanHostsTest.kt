package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import org.junit.Assert.*
import org.junit.Test

class LanHostsTest {
    private val lan = SettingsState(selectedMode = ConnectionMode.CROSS_DEVICE,
        crossDeviceStrategy = ConnectionPreferences.CrossDeviceStrategy.LAN,
        crossDeviceIpAddress = "192.168.1.10")

    @Test fun primaryComesFirstAndAdditionalAddressesKeepInputOrder() {
        val state = lan.copy(additionalLanIps = " 192.168.1.12,192.168.1.10\n192.168.1.11\n")
        assertEquals(listOf("192.168.1.10", "192.168.1.12", "192.168.1.11"), state.lanHosts())
        assertEquals(listOf("192.168.1.10"), lan.lanHosts())
        assertFalse(lan.isValidIpAddress("192.168.1.256"))
    }

    @Test fun legacyLanUsesItsOwnPrimaryAndCableIgnoresSavedAddresses() {
        val state = lan.copy(selectedMode = ConnectionMode.LAN, ipAddress = "10.0.0.1", additionalLanIps = "10.0.0.2")
        assertEquals(listOf("10.0.0.1", "10.0.0.2"), state.lanHosts())
        assertTrue(lan.copy(crossDeviceStrategy = ConnectionPreferences.CrossDeviceStrategy.CABLE).lanHosts().isEmpty())
    }
}
