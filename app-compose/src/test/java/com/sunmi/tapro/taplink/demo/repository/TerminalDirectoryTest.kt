package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.service.*
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy

class TerminalDirectoryTest {
    private fun device(sn: String) = DemoTerminal(sn, "CONNECTED", "READY", listOf("LAN"))

    @Test fun rowsMatchTheVerifiedSnAndPortRegardlessOfSnapshotOrder() {
        val a = com.sunmi.tapro.taplink.demo.model.LanEndpoint("10.0.0.1", "8443")
        val b = a.copy(port = "8444")
        val second = device("B").copy(state = "RECOVERING", availability = "RECOVERING")
        val state = TerminalDirectoryState().bound(a, "A").bound(b, "B")
            .refreshed(listOf(second, device("A").copy(availability = "BUSY")))
        assertEquals("BUSY", state.terminalAt(a)?.availability)
        assertEquals(second, state.terminalAt(b))
        val afterDisconnect = state.refreshed(listOf(second))
        assertNull(afterDisconnect.terminalAt(a))
        assertEquals(second, afterDisconnect.terminalAt(b))
        assertNull(state.bound(b, "A").terminalAt(a))
    }

    @Test fun firstDeviceIsDefaultAndAddingAnotherPreservesChoice() {
        val initial = TerminalDirectoryState().refreshed(listOf(device("A"), device("B")))
        assertEquals("A", initial.selectedSn)
        val chosen = initial.copy(selectedSn = "B")
        assertEquals("B", chosen.refreshed(listOf(device("A"), device("B"), device("C"))).selectedSn)
        assertEquals("A", chosen.refreshed(listOf(device("A"))).selectedSn)
        assertNull(chosen.refreshed(emptyList()).selectedSn)
    }

    @Test fun disconnectOneKeepsOtherAndLateListCannotRestoreDisconnectedDevice() {
        val pending = mutableListOf<(List<DemoTerminal>) -> Unit>()
        val disconnected = mutableListOf<String>()
        val service = Proxy.newProxyInstance(PaymentService::class.java.classLoader, arrayOf(PaymentService::class.java)) { _, method, args ->
            when (method.name) {
                "getConnectedTerminals" -> { @Suppress("UNCHECKED_CAST") pending.add(args[0] as (List<DemoTerminal>) -> Unit); Unit }
                "disconnectTerminal" -> { disconnected.add(args[0] as String); Unit }
                "disconnect" -> { disconnected.add("ALL"); Unit }
                "getDefaultTerminalSn" -> "B"
                else -> null
            }
        } as PaymentService
        val directory = TerminalDirectory(service)
        directory.refresh()
        pending[0](listOf(device("A"), device("B")))
        val originalTarget = directory.targetForNewTransaction()
        directory.select("B")
        assertEquals("A", originalTarget)
        assertEquals("B", directory.targetForNewTransaction())
        directory.beginCheckout()
        assertEquals("A", directory.targetForNewTransaction())
        directory.select("B")
        directory.refresh() // Delayed pre-disconnect response.
        val endpoint = com.sunmi.tapro.taplink.demo.model.LanEndpoint("10.0.0.1")
        directory.bind(endpoint, "A")
        directory.disconnectEndpoint(endpoint)
        pending[2](listOf(device("B")))
        pending[1](listOf(device("A"), device("B")))
        assertEquals(listOf("A"), disconnected)
        assertEquals(listOf("B"), directory.state.value.terminals.map { it.terminalSn })
        directory.disconnectAll()
        pending[3](emptyList())
        assertEquals(listOf("A", "ALL"), disconnected)
        assertTrue(directory.state.value.terminals.isEmpty())
        // Legacy endpoints can expose a device ID without supporting directed requests.
        assertNull(directory.targetForNewTransaction())
    }
}
