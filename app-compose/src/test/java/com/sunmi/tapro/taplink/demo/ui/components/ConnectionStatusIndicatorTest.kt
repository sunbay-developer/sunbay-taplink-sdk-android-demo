package com.sunmi.tapro.taplink.demo.ui.components

import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionStatusIndicatorTest {

    @Test
    fun groupsMultiModeTerminalsAndNormalizesCableToUsb() {
        val terminals = listOf(
            DemoTerminal("SN-001", "CONNECTED", "READY", listOf("LAN", "CABLE"), "ONLINE"),
            DemoTerminal("SN-002", "CONNECTED", "BUSY", listOf("LAN"), "ONLINE"),
            DemoTerminal("SN-003", "CONNECTED", "READY", listOf("USB"), "ONLINE"),
            DemoTerminal("SN-004", "RECOVERING", "RECOVERING", listOf("APP_TO_APP"), "UNKNOWN")
        )

        val groups = buildConnectedModeGroups(
            connectionState = ConnectionState.Connected(ConnectionMode.LAN, "SN-001", "1.0.0"),
            terminals = terminals,
            selectedSn = "SN-002"
        )

        assertEquals(listOf("LAN", "USB", "APP_TO_APP"), groups.map { it.modeKey })
        assertEquals(listOf("LAN", "USB", "App-to-App"), groups.map { it.label })

        val lanSns = groups[0].terminals
        assertEquals(listOf("SN-001", "SN-002"), lanSns.map { it.sn })
        assertFalse(lanSns[0].isSelected)
        assertTrue(lanSns[1].isSelected)

        val usbSns = groups[1].terminals
        assertEquals(listOf("SN-001", "SN-003"), usbSns.map { it.sn })

        val appToAppSns = groups[2].terminals
        assertEquals(listOf("SN-004"), appToAppSns.map { it.sn })
        assertEquals("RECOVERING", appToAppSns[0].availability)
    }

    @Test
    fun cloudModeUsesConnectedDeviceIdAndIgnoresLocalTerminals() {
        val groups = buildConnectedModeGroups(
            connectionState = ConnectionState.Connected(ConnectionMode.CLOUD, "SN-CLOUD-99", "1.0.0"),
            terminals = listOf(DemoTerminal("SN-LAN-01", "CONNECTED", "READY", listOf("LAN"))),
            selectedSn = "SN-LAN-01"
        )

        assertEquals(1, groups.size)
        assertEquals("CLOUD", groups[0].modeKey)
        assertEquals("Cloud", groups[0].label)
        assertEquals(listOf("SN-CLOUD-99"), groups[0].terminals.map { it.sn })
        assertTrue(groups[0].terminals[0].isSelected)
    }

    @Test
    fun legacyConnectedFallsBackToDeviceIdOrLanEndpoint() {
        val withDeviceId = buildConnectedModeGroups(
            connectionState = ConnectionState.Connected(ConnectionMode.CABLE, "SN-LEGACY-1", "1.0.0"),
            terminals = emptyList()
        )
        assertEquals("USB", withDeviceId[0].modeKey)
        assertEquals(listOf("SN-LEGACY-1"), withDeviceId[0].terminals.map { it.sn })

        val withEndpoint = buildConnectedModeGroups(
            connectionState = ConnectionState.Connected(
                mode = ConnectionMode.LAN,
                deviceId = "unknown",
                version = "1.0.0",
                lanEndpoint = LanEndpoint("192.168.1.50", "8443")
            ),
            terminals = emptyList()
        )
        assertEquals("LAN", withEndpoint[0].modeKey)
        assertEquals(listOf("192.168.1.50:8443"), withEndpoint[0].terminals.map { it.sn })
    }

    @Test
    fun disconnectedConnectingAndErrorWithoutTerminalsProduceEmptyGroups() {
        assertTrue(buildConnectedModeGroups(ConnectionState.Disconnected, emptyList()).isEmpty())
        assertTrue(buildConnectedModeGroups(ConnectionState.Connecting, emptyList()).isEmpty())
        assertTrue(buildConnectedModeGroups(ConnectionState.Error("306", "Timeout"), emptyList()).isEmpty())
    }

    @Test
    fun collapsesMultiModePillsWhenAvailablePortraitWidthIsExceeded() {
        val groups = buildConnectedModeGroups(
            connectionState = ConnectionState.Connected(ConnectionMode.LAN, "SN-001", "1.0.0"),
            terminals = listOf(
                DemoTerminal("SN-001", "CONNECTED", "READY", listOf("LAN", "CABLE"), "ONLINE"),
                DemoTerminal("SN-002", "CONNECTED", "BUSY", listOf("LAN"), "ONLINE"),
                DemoTerminal("SN-003", "CONNECTED", "READY", listOf("APP_TO_APP"), "ONLINE")
            ),
            selectedSn = "SN-003"
        )

        // Portrait inline header budget (~115dp) cannot fit LAN + USB + App-to-App side by side
        assertTrue(
            shouldCollapseModeGroups(
                modeGroups = groups,
                availableWidthDp = 115f,
                compact = true
            )
        )
        // Wide landscape header budget (~360dp) fits all mode pills on a single row without collapsing
        assertFalse(
            shouldCollapseModeGroups(
                modeGroups = groups,
                availableWidthDp = 360f,
                compact = false
            )
        )

        val primary = selectPrimaryModeGroup(groups)
        assertEquals("APP_TO_APP", primary.modeKey)
        assertEquals(
            "App-to-App +2",
            formatModeGroupPillLabel(
                group = primary,
                extraModeCount = groups.size - 1,
                includeTerminalCount = false
            )
        )
    }

    @Test
    fun singleModeNeverCollapsesEvenOnNarrowPortraitWidth() {
        val singleGroup = buildConnectedModeGroups(
            connectionState = ConnectionState.Connected(ConnectionMode.LAN, "SN-001", "1.0.0"),
            terminals = listOf(
                DemoTerminal("SN-001", "CONNECTED", "READY", listOf("LAN"), "ONLINE"),
                DemoTerminal("SN-002", "CONNECTED", "READY", listOf("LAN"), "ONLINE")
            ),
            selectedSn = "SN-001"
        )

        assertFalse(
            shouldCollapseModeGroups(
                modeGroups = singleGroup,
                availableWidthDp = 90f,
                compact = true
            )
        )
        assertEquals("LAN · 2", formatModeGroupPillLabel(singleGroup.single()))
    }
}
