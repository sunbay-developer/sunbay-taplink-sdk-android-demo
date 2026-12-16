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

    @Test fun automaticSnapshotsLogOnlyChangesAndNewErrorsWhileManualRefreshRequestsFullLogs() {
        val changes = mutableListOf<String>()
        val flags = mutableListOf<Boolean>()
        var devices = listOf(device("A"), device("B"))
        var error: String? = null
        val service = Proxy.newProxyInstance(PaymentService::class.java.classLoader, arrayOf(PaymentService::class.java)) { _, _, args ->
            flags += args[2] as Boolean
            @Suppress("UNCHECKED_CAST")
            val success = args[0] as (List<DemoTerminal>) -> Unit
            @Suppress("UNCHECKED_CAST")
            val failure = args[1] as (String, String) -> Unit
            error?.let { failure("T01", it) } ?: success(devices)
        } as PaymentService
        val directory = TerminalDirectory(service, changes::add)
        directory.refresh()
        assertEquals(2, changes.size)
        changes.clear()
        directory.refresh()
        devices = devices.reversed()
        directory.refresh()
        directory.refresh(manual = true)
        assertEquals(listOf(false, false, false, true), flags)
        assertTrue(changes.isEmpty())
        devices = listOf(device("A").copy(availability = "BUSY"))
        directory.refresh()
        assertTrue(changes.any { "READY" in it && "BUSY" in it })
        assertTrue(changes.any { it.startsWith("B:") && it.endsWith("absent") })
        changes.clear()
        error = "not initialized"
        repeat(3) { directory.refresh() }
        assertEquals(listOf("ERROR T01: not initialized"), changes)
        error = null
        directory.refresh()
        error = "not initialized"
        directory.refresh()
        assertEquals(2, changes.size)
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

    @Test fun disconnectAndPassiveRemovalNotifyRemovedTerminals() {
        val removedEvents = mutableListOf<Pair<Set<String>, List<String>>>()
        var devices = listOf(device("A"), device("B"))
        val service = Proxy.newProxyInstance(PaymentService::class.java.classLoader, arrayOf(PaymentService::class.java)) { _, method, args ->
            when (method.name) {
                "getConnectedTerminals" -> {
                    @Suppress("UNCHECKED_CAST")
                    (args[0] as (List<DemoTerminal>) -> Unit)(devices)
                    Unit
                }
                "disconnectTerminal" -> {
                    val sn = args[0] as String
                    devices = devices.filterNot { it.terminalSn == sn }
                    Unit
                }
                else -> null
            }
        } as PaymentService
        val directory = TerminalDirectory(
            service = service,
            onTerminalsRemoved = { removed, current, _ ->
                removedEvents += removed to current.map { it.terminalSn }
            }
        )
        directory.refresh()
        assertTrue(removedEvents.isEmpty())
        directory.disconnect("A")
        assertEquals(listOf(setOf("A") to listOf("B")), removedEvents)
        devices = emptyList()
        directory.refresh()
        assertEquals(listOf(setOf("A") to listOf("B"), setOf("B") to emptyList()), removedEvents)
    }

    @Test fun beginCheckoutPrefersIdleAndNonBusyTerminal() {
        val service = Proxy.newProxyInstance(PaymentService::class.java.classLoader, arrayOf(PaymentService::class.java)) { _, method, args ->
            if (method.name == "getConnectedTerminals") {
                @Suppress("UNCHECKED_CAST")
                val success = args[0] as (List<DemoTerminal>) -> Unit
                success(listOf(device("A"), device("B"), device("C").copy(availability = "BUSY")))
            }
            Unit
        } as PaymentService
        val directory = TerminalDirectory(service)
        directory.refresh()

        directory.beginCheckout(busyTerminalSns = setOf("A"))
        assertEquals("B", directory.targetForNewTransaction())

        directory.beginCheckout(busyTerminalSns = setOf("A", "B"))
        assertEquals("C", directory.targetForNewTransaction())

        directory.beginCheckout()
        assertEquals("A", directory.targetForNewTransaction())
    }
}
