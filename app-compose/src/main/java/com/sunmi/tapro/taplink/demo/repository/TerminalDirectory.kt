package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.service.PaymentService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

data class TerminalDirectoryState(
    val terminals: List<DemoTerminal> = emptyList(),
    val selectedSn: String? = null,
    val endpointSerials: Map<LanEndpoint, String> = emptyMap(),
    val error: String? = null
) {
    fun bound(endpoint: LanEndpoint, sn: String): TerminalDirectoryState {
        if (sn.isBlank() || sn.equals("unknown", ignoreCase = true)) return this
        return copy(endpointSerials = endpointSerials.filterValues { it != sn } + (endpoint.normalized() to sn))
    }

    fun terminalAt(endpoint: LanEndpoint): DemoTerminal? {
        val sn = endpointSerials[endpoint.normalized()] ?: return null
        return terminals.firstOrNull { it.terminalSn == sn && it.modes.any { mode -> mode.contains("LAN", ignoreCase = true) } }
    }

    fun endpointFor(sn: String): LanEndpoint? =
        endpointSerials.entries.firstOrNull { it.value == sn }?.key

    fun refreshed(devices: List<DemoTerminal>) = copy(
        terminals = devices,
        selectedSn = selectedSn?.takeIf { sn -> devices.any { it.terminalSn == sn } }
            ?: devices.firstOrNull()?.terminalSn,
        error = null
    )
}

/** Shared checkout selection; submitted transactions store their own immutable SN. */
class TerminalDirectory(
    private val service: PaymentService,
    private val logChange: (String) -> Unit = {},
    private val onTerminalsRemoved: (Set<String>, List<DemoTerminal>, (String) -> LanEndpoint?) -> Unit = { _, _, _ -> }
) {
    private val generation = AtomicInteger()
    private val pendingDisconnected = mutableSetOf<String>()
    private val mutableState = MutableStateFlow(TerminalDirectoryState())
    val state = mutableState.asStateFlow()

    fun bind(endpoint: LanEndpoint, sn: String) {
        mutableState.update { it.bound(endpoint, sn) }
    }

    fun disconnectEndpoint(endpoint: LanEndpoint) {
        state.value.terminalAt(endpoint)?.let { disconnect(it.terminalSn) }
    }

    fun select(sn: String) {
        mutableState.update { old ->
            if (old.terminals.any { it.terminalSn == sn }) old.copy(selectedSn = sn) else old
        }
    }

    fun refresh(manual: Boolean = false) {
        val request = generation.incrementAndGet()
        service.getConnectedTerminals({ devices ->
            applySnapshot(request, devices, null, manual)
        }, { code, message ->
            applySnapshot(request, emptyList(), "$code: $message", manual)
        }, logRequest = manual)
    }

    @Synchronized
    private fun applySnapshot(request: Int, devices: List<DemoTerminal>, error: String?, manual: Boolean) {
        if (request != generation.get()) return
        val previous = state.value
        if (error != null) {
            val drained = pendingDisconnected.toSet()
            pendingDisconnected.clear()
            mutableState.update { it.copy(error = error) }
            if (!manual && error != previous.error) logChange("ERROR $error")
            if (drained.isNotEmpty()) {
                val remaining = previous.terminals.filterNot { it.terminalSn in drained }
                onTerminalsRemoved(drained, remaining, previous::endpointFor)
            }
            return
        }
        val previousSns = previous.terminals.map { it.terminalSn }.toSet()
        val currentSns = devices.map { it.terminalSn }.toSet()
        val removedSns = (previousSns - currentSns) + (pendingDisconnected - currentSns)
        pendingDisconnected.clear()
        mutableState.update { it.refreshed(devices) }
        if (removedSns.isNotEmpty()) {
            val snapshot = state.value
            onTerminalsRemoved(removedSns, devices, snapshot::endpointFor)
        }
        if (manual || previous.terminals == devices) return
        val before = previous.terminals.associateBy { it.terminalSn }
        val after = devices.associateBy { it.terminalSn }
        for (sn in before.keys + after.keys) {
            val old = before[sn]
            val new = after[sn]
            if (old == new) continue
            fun summary(device: DemoTerminal?) = device?.let {
                "${it.state}/${it.availability}/network=${it.networkStatus} (${it.modes.joinToString()})"
            } ?: "absent"
            logChange("$sn: ${summary(old)} -> ${summary(new)}")
        }
    }

    fun disconnect(sn: String) {
        generation.incrementAndGet()
        synchronized(this) { pendingDisconnected.add(sn) }
        service.disconnectTerminal(sn)
        refresh()
    }

    fun disconnectAll() {
        generation.incrementAndGet()
        service.disconnect()
        refresh()
    }

    // An empty registry includes legacy LAN/App-to-App/Cable connections. The SDK owns that default route.
    fun targetForNewTransaction(): String? = state.value.selectedSn

    fun beginCheckout(busyTerminalSns: Set<String> = emptySet()) {
        mutableState.update { state ->
            fun isIdle(t: DemoTerminal): Boolean =
                t.availability.equals("READY", ignoreCase = true) ||
                    t.availability.equals("AVAILABLE", ignoreCase = true)

            val preferred = state.terminals.firstOrNull {
                it.state.equals("CONNECTED", ignoreCase = true) &&
                    isIdle(it) &&
                    it.terminalSn !in busyTerminalSns
            } ?: state.terminals.firstOrNull {
                isIdle(it) && it.terminalSn !in busyTerminalSns
            } ?: state.terminals.firstOrNull {
                it.terminalSn !in busyTerminalSns
            } ?: state.terminals.firstOrNull()
            state.copy(selectedSn = preferred?.terminalSn)
        }
    }
}
