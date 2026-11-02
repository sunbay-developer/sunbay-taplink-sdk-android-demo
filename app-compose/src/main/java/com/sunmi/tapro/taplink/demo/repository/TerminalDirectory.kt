package com.sunmi.tapro.taplink.demo.repository

import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.service.PaymentService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

data class TerminalDirectoryState(
    val terminals: List<DemoTerminal> = emptyList(),
    val selectedSn: String? = null,
    val error: String? = null
) {
    fun refreshed(devices: List<DemoTerminal>) = copy(
        terminals = devices,
        selectedSn = selectedSn?.takeIf { sn -> devices.any { it.terminalSn == sn } }
            ?: devices.firstOrNull()?.terminalSn,
        error = null
    )
}

/** Shared checkout selection; submitted transactions store their own immutable SN. */
class TerminalDirectory(private val service: PaymentService) {
    private val generation = AtomicInteger()
    private val mutableState = MutableStateFlow(TerminalDirectoryState())
    val state = mutableState.asStateFlow()

    fun select(sn: String) {
        mutableState.update { old ->
            if (old.terminals.any { it.terminalSn == sn }) old.copy(selectedSn = sn) else old
        }
    }

    fun refresh() {
        val request = generation.incrementAndGet()
        service.getConnectedTerminals({ devices ->
            if (request == generation.get()) mutableState.update { it.refreshed(devices) }
        }, { code, message ->
            if (request == generation.get()) mutableState.update { it.copy(error = "$code: $message") }
        })
    }

    fun disconnect(sn: String) {
        generation.incrementAndGet()
        service.disconnectTerminal(sn)
        refresh()
    }

    fun disconnectAll() {
        generation.incrementAndGet()
        service.disconnect()
        refresh()
    }

    // An empty registry includes legacy App-to-App/Cable connections. The SDK owns that default route.
    fun targetForNewTransaction(): String? = state.value.selectedSn

    fun beginCheckout() {
        mutableState.update { it.copy(selectedSn = it.terminals.firstOrNull()?.terminalSn) }
    }
}
