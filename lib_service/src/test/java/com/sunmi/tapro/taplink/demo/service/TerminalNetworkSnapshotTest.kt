package com.sunmi.tapro.taplink.demo.service

import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalNetworkSnapshotTest {
    @Test fun selectsOnlyTheRequestedTerminalAndPreservesUnknown() {
        val terminals = listOf(
            DemoTerminal("A", "CONNECTED", "BUSY", listOf("CABLE"), "ONLINE"),
            DemoTerminal("B", "CONNECTED", "READY", listOf("LAN"), "OFFLINE"),
            DemoTerminal("C", "RECOVERING", "RECOVERING", listOf("LAN")),
        )
        assertEquals("ONLINE", terminals.networkStatusFor("A"))
        assertEquals("OFFLINE", terminals.networkStatusFor("B"))
        assertEquals("UNKNOWN", terminals.networkStatusFor("C"))
        assertEquals("UNKNOWN", terminals.networkStatusFor("missing"))
        assertEquals("UNKNOWN", terminals.networkStatusFor(null))
        assertEquals("UNKNOWN", emptyList<DemoTerminal>().networkStatusFor("A"))
    }
}
