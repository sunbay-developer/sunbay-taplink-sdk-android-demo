package com.sunmi.tapro.taplink.saf.ui.screens.connection

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sunmi.tapro.taplink.demo.service.ConnectionListener
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import com.sunmi.tapro.taplink.sdk.config.ConnectionConfig
import com.sunmi.tapro.taplink.sdk.enums.CableProtocol
import com.sunmi.tapro.taplink.sdk.enums.ConnectionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Connection modes supported by the standalone SAF demo. */
enum class SafConnectionMode { APP_TO_APP, LAN, CABLE }

enum class SafConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

data class ConnectionUiState(
    val status: SafConnectionStatus = SafConnectionStatus.DISCONNECTED,
    val selectedMode: SafConnectionMode = SafConnectionMode.APP_TO_APP,
    val host: String = "",
    val port: String = "",
    val deviceId: String? = null,
    val version: String? = null,
    val errorMessage: String? = null,
)

/**
 * Minimal connection controller for the SAF demo. Establishes a Taplink connection so the
 * SAF screen can talk to the terminal. Only the modes SAF cares about are exposed.
 */
class ConnectionViewModel(application: Application) : AndroidViewModel(application) {

    private val paymentService = SafDependencies.paymentService

    private val _state = MutableStateFlow(ConnectionUiState())
    val state: StateFlow<ConnectionUiState> = _state.asStateFlow()

    fun selectMode(mode: SafConnectionMode) {
        _state.update { it.copy(selectedMode = mode) }
    }

    fun setHost(value: String) = _state.update { it.copy(host = value) }
    fun setPort(value: String) = _state.update { it.copy(port = value) }
    fun dismissError() = _state.update { it.copy(errorMessage = null) }

    fun connect() {
        val current = _state.value
        val config = when (current.selectedMode) {
            SafConnectionMode.APP_TO_APP ->
                ConnectionConfig().setConnectionMode(ConnectionMode.APP_TO_APP)

            SafConnectionMode.LAN -> {
                val port = current.port.trim().toIntOrNull()
                if (current.host.isBlank() || port == null) {
                    _state.update {
                        it.copy(
                            status = SafConnectionStatus.ERROR,
                            errorMessage = "Enter a valid host and port for LAN mode."
                        )
                    }
                    return
                }
                ConnectionConfig()
                    .setConnectionMode(ConnectionMode.LAN)
                    .setHost(current.host.trim())
                    .setPort(port)
            }

            SafConnectionMode.CABLE ->
                ConnectionConfig()
                    .setConnectionMode(ConnectionMode.CABLE)
                    .setCableProtocol(CableProtocol.USB_VSP)
        }

        _state.update { it.copy(status = SafConnectionStatus.CONNECTING, errorMessage = null) }
        paymentService.connect(config, object : ConnectionListener {
            override fun onConnected(deviceId: String, taproVersion: String) {
                _state.update {
                    it.copy(
                        status = SafConnectionStatus.CONNECTED,
                        deviceId = deviceId,
                        version = taproVersion,
                        errorMessage = null
                    )
                }
            }

            override fun onDisconnected(reason: String) {
                _state.update {
                    it.copy(status = SafConnectionStatus.DISCONNECTED, deviceId = null, version = null)
                }
            }

            override fun onError(code: String, message: String) {
                _state.update {
                    it.copy(
                        status = SafConnectionStatus.ERROR,
                        errorMessage = "$code: $message"
                    )
                }
            }
        })
    }

    fun disconnect() {
        paymentService.disconnect()
        _state.update {
            it.copy(status = SafConnectionStatus.DISCONNECTED, deviceId = null, version = null)
        }
    }
}
