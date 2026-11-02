package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SdkQueryTestIntent {
    data class ExplicitTerminal(val enabled: Boolean) : SdkQueryTestIntent
    data class TerminalSn(val value: String) : SdkQueryTestIntent
    data class RequestId(val value: String) : SdkQueryTestIntent
    data object Query : SdkQueryTestIntent
    data object Clear : SdkQueryTestIntent
}

/** Read-only SDK probe. It never reconnects, reinitializes, retries, or submits a payment. */
class SdkQueryTestViewModel : ViewModel() {
    private val _state = MutableStateFlow(SdkQueryTestState())
    val state = _state.asStateFlow()

    fun onIntent(intent: SdkQueryTestIntent) {
        when (intent) {
            is SdkQueryTestIntent.ExplicitTerminal -> _state.update { it.copy(explicitTerminal = intent.enabled) }
            is SdkQueryTestIntent.TerminalSn -> _state.update { it.copy(terminalSn = intent.value) }
            is SdkQueryTestIntent.RequestId -> _state.update { it.copy(requestId = intent.value) }
            SdkQueryTestIntent.Clear -> _state.update {
                it.copy(generation = it.generation + 1, request = null, running = false,
                    terminalCallbackCount = 0, events = emptyList())
            }
            SdkQueryTestIntent.Query -> query()
        }
    }

    private fun query() {
        if (_state.value.running || _state.value.requestId.isBlank()) return
        val run = _state.value.begin()
        _state.value = run
        val request = requireNotNull(run.request)
        val callback = object : PaymentCallback {
            override fun onSuccess(result: PaymentResult) = record(
                run.generation,
                "Result: status=${result.transactionStatus}, code=${result.code}, transactionResultCode=${result.transactionResultCode}",
                terminal = true,
            )
            override fun onFailure(code: String, message: String) =
                record(run.generation, "Failure: $code — $message", terminal = true)
            override fun onProgress(status: String, message: String) =
                record(run.generation, "Progress: $status", terminal = false)
        }
        // Keep the already initialized transport and original SDK admission behavior intact.
        runCatching {
            DependencyProvider.taplinkPaymentService.executeQuery(
                request.transactionRequestId, request.terminalSn, callback,
            )
        }.onFailure { error ->
            record(run.generation, "Invocation error: ${error.javaClass.simpleName}", terminal = true)
        }
    }

    private fun record(generation: Long, message: String, terminal: Boolean) {
        viewModelScope.launch {
            _state.update { it.record(generation, message, terminal) }
        }
    }
}
