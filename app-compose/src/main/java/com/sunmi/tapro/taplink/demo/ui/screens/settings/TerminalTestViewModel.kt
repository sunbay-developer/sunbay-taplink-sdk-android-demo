package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.ConnectionListener
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TerminalTestState(
    val host: String = "", val port: String = "8443", val selectedSn: String? = null,
    val amountCents: String = "100", val currency: String = "USD",
    val terminals: List<DemoTerminal> = emptyList(), val connecting: Boolean = false,
    val activeRequestId: String? = null, val originalSn: String? = null,
    val originalRequestId: String = "", val requiresQuery: Boolean = false, val events: List<String> = emptyList(),
) {
    fun beginPayment(id: String, sn: String) = copy(activeRequestId = id, originalRequestId = id,
        originalSn = sn, requiresQuery = true)
    fun event(text: String) = copy(events = (events + text).takeLast(12))
}

sealed interface TerminalTestIntent {
    data class Host(val value: String) : TerminalTestIntent
    data class Port(val value: String) : TerminalTestIntent
    data class Select(val sn: String?) : TerminalTestIntent
    data class Amount(val value: String) : TerminalTestIntent
    data class Currency(val value: String) : TerminalTestIntent
    data class Disconnect(val sn: String) : TerminalTestIntent
    data object Connect : TerminalTestIntent
    data object Refresh : TerminalTestIntent
    data object Sale : TerminalTestIntent
    data object QueryOriginal : TerminalTestIntent
}

class TerminalTestViewModel : ViewModel() {
    private val service get() = DependencyProvider.taplinkPaymentService
    private val _state = MutableStateFlow(TerminalTestState())
    val state = _state.asStateFlow()
    private var generation = 0L
    private var refreshGeneration = 0L
    private var connectionGeneration = 0L

    init {
        viewModelScope.launch {
            while (isActive) { refresh(); delay(1000) }
        }
    }

    fun onIntent(intent: TerminalTestIntent) {
        when (intent) {
            is TerminalTestIntent.Host -> _state.update { it.copy(host = intent.value) }
            is TerminalTestIntent.Port -> _state.update { it.copy(port = intent.value) }
            is TerminalTestIntent.Select -> _state.update { it.copy(selectedSn = intent.sn) }
            is TerminalTestIntent.Amount -> _state.update { it.copy(amountCents = intent.value) }
            is TerminalTestIntent.Currency -> _state.update { it.copy(currency = intent.value) }
            is TerminalTestIntent.Disconnect -> { service.disconnectTerminal(intent.sn); refresh() }
            TerminalTestIntent.Refresh -> refresh()
            TerminalTestIntent.Connect -> connect()
            TerminalTestIntent.Sale -> sale()
            TerminalTestIntent.QueryOriginal -> queryOriginal()
        }
    }

    private fun refresh() {
        val captured = ++refreshGeneration
        service.getConnectedTerminals({ terminals ->
            viewModelScope.launch {
                if (captured == refreshGeneration) _state.update { it.copy(terminals = terminals) }
            }
        }, { code, message ->
            viewModelScope.launch {
                if (captured == refreshGeneration) _state.update {
                    val text = "Terminal list: $code — $message"
                    if (it.events.lastOrNull() == text) it else it.event(text)
                }
            }
        })
    }

    private fun connect() {
        val snapshot = _state.value
        val port = snapshot.port.toIntOrNull()
        if (snapshot.connecting || snapshot.host.isBlank() || port == null || port !in 1..65535) return
        val captured = ++connectionGeneration
        _state.update { it.copy(connecting = true).event("Connecting to ${snapshot.host}:$port") }
        service.connectAdditionalTerminal(snapshot.host.trim(), port, object : ConnectionListener {
            override fun onConnected(deviceId: String, taproVersion: String) = report("Connected: $deviceId ($taproVersion)")
            override fun onDisconnected(reason: String) = report("Disconnected: $reason")
            override fun onError(code: String, message: String) = report("Connection failed: $code — $message")
            private fun report(message: String) {
                viewModelScope.launch {
                    if (captured != connectionGeneration) return@launch
                    _state.update { it.copy(connecting = false).event(message) }
                    refresh()
                }
            }
        })
    }

    private fun sale() {
        val snapshot = _state.value
        val cents = snapshot.amountCents.toLongOrNull() ?: return
        if (snapshot.activeRequestId != null || snapshot.requiresQuery || cents <= 0 || snapshot.currency.length != 3) return
        val requestId = UUID.randomUUID().toString().replace("-", "")
        val captured = ++generation
        // Freeze the selected terminal and retain it for reconciliation after a timeout.
        val sn = snapshot.selectedSn ?: service.getDefaultTerminalSn()?.takeUnless { it == "unknown" }
        if (sn.isNullOrBlank()) {
            _state.update { it.event("Connect a verified terminal before starting a payment") }
            return
        }
        _state.update { it.beginPayment(requestId, sn)
            .event("SALE $requestId / ${sn ?: "SDK default"} / $cents ${snapshot.currency} cents") }
        service.executeTerminalSale(sn, requestId, cents, snapshot.currency, callback(captured, requestId))
    }

    private fun queryOriginal() {
        val snapshot = _state.value
        if (snapshot.originalRequestId.isBlank() || snapshot.activeRequestId != null) return
        val captured = ++generation
        _state.update { it.copy(activeRequestId = snapshot.originalRequestId).event("Query original: ${snapshot.originalRequestId}") }
        service.executeQuery(snapshot.originalRequestId, snapshot.originalSn, callback(captured, snapshot.originalRequestId))
    }

    private fun callback(captured: Long, requestId: String) = object : PaymentCallback {
        override fun onSuccess(result: PaymentResult) {
            viewModelScope.launch {
                if (captured == generation) _state.update { it.copy(requiresQuery = !result.isTerminal()) }
            }
            report("$requestId: ${result.transactionStatus} / ${result.code}", true)
        }
        override fun onFailure(code: String, message: String) = report("$requestId: $code — $message" +
            if (code == "306") "; query original before any new payment" else "", true)
        override fun onProgress(status: String, message: String) = report("$requestId: $status", false)
        private fun report(message: String, terminal: Boolean) {
            viewModelScope.launch {
                if (captured != generation) return@launch
                _state.update { it.copy(activeRequestId = if (terminal) null else it.activeRequestId).event(message) }
                refresh()
            }
        }
    }

    override fun onCleared() {
        generation++; refreshGeneration++; connectionGeneration++
        // Connections belong to the application; its existing shutdown disconnects all terminals.
        super.onCleared()
    }
}
