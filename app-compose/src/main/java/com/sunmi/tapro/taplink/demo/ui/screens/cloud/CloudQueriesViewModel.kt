package com.sunmi.tapro.taplink.demo.ui.screens.cloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.cloud.CloudBusinessException
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryPage
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

internal data class CloudQueriesState(
    val request: CloudQueryRequest,
    val loading: Boolean = false,
    val page: CloudQueryPage? = null,
    val error: String? = null
)

internal sealed interface CloudQueriesIntent {
    data class Select(val type: CloudQueryType) : CloudQueriesIntent
    data class Edit(val request: CloudQueryRequest) : CloudQueriesIntent
    data object Search : CloudQueriesIntent
    data object NextPage : CloudQueriesIntent
}

internal class CloudQueriesViewModel : ViewModel() {
    private val manager = DependencyProvider.connectionManager
    private val service = DependencyProvider.cloudPaymentService
    private val session = manager.connectionGeneration
    private val _state = MutableStateFlow(CloudQueriesState(defaultRequest(CloudQueryType.TRANSACTIONS)))
    val state = _state.asStateFlow()
    private var query: Job? = null

    fun handle(intent: CloudQueriesIntent) {
        when (intent) {
            is CloudQueriesIntent.Select -> reset(defaultRequest(intent.type))
            is CloudQueriesIntent.Edit -> reset(intent.request)
            CloudQueriesIntent.Search -> search(null)
            CloudQueriesIntent.NextPage -> _state.value.page?.nextToken?.let(::search)
        }
    }

    private fun reset(request: CloudQueryRequest) {
        query?.cancel()
        _state.value = CloudQueriesState(request)
    }

    private fun defaultRequest(type: CloudQueryType): CloudQueryRequest {
        val request = CloudQueryRequest(type = type)
        return when (type) {
            CloudQueryType.TRANSACTIONS -> {
                val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
                val now = System.currentTimeMillis()
                request.copy(startTime = format.format(Date(now - TimeUnit.DAYS.toMillis(1))), endTime = format.format(Date(now)))
            }
            CloudQueryType.CLOSED_BATCHES, CloudQueryType.PENDING_BATCHES ->
                request.copy(terminalSn = service.getConnectedDeviceId().orEmpty())
            CloudQueryType.MERCHANT_TERMINALS -> request
        }
    }

    private fun connected(): Boolean = manager.connectionGeneration == session &&
        (manager.connectionState.value as? ConnectionState.Connected)?.mode == ConnectionMode.CLOUD

    private fun disconnected(request: CloudQueryRequest) =
        CloudQueriesState(request, error = "Reopen Cloud queries after connecting.")

    private fun search(token: String?) {
        val current = _state.value
        if (current.loading) return
        if (!connected()) {
            _state.value = disconnected(current.request)
            return
        }
        val previousPage = current.page.takeIf { token != null }
        _state.update { it.copy(loading = true, page = previousPage, error = null) }
        query = viewModelScope.launch {
            val result = try {
                CloudQueriesState(current.request, page = service.queryList(current.request, token))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = if (e is CloudBusinessException) "${e.code} · ${e.message}" else e.localizedMessage
                CloudQueriesState(current.request, page = previousPage, error = message ?: "Cloud query failed.")
            }
            _state.value = if (connected()) result else disconnected(current.request)
        }
    }
}
