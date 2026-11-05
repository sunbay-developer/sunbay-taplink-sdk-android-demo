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
import com.sunmi.tapro.taplink.demo.service.cloud.CloudHistoryRecord
import com.sunmi.tapro.taplink.demo.service.cloud.CloudOrderSummary
import com.sunmi.tapro.taplink.demo.service.cloud.readCloudHistoryRecord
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

internal data class CloudHistoryState(
    val request: CloudQueryRequest,
    val loading: Boolean = false,
    val page: CloudQueryPage<CloudHistoryRecord>? = null,
    val error: String? = null,
    val recentWindow: Boolean = true
)

internal sealed interface CloudHistoryIntent {
    data class Select(val type: CloudQueryType) : CloudHistoryIntent
    data class Edit(val request: CloudQueryRequest) : CloudHistoryIntent
    data object Search : CloudHistoryIntent
    data object NextPage : CloudHistoryIntent
    data class BatchOrders(val batchNo: String) : CloudHistoryIntent
}

internal class CloudHistoryViewModel : ViewModel() {
    private val manager = DependencyProvider.connectionManager
    private val service = DependencyProvider.cloudPaymentService
    private val session = manager.connectionGeneration
    private val _state = MutableStateFlow(CloudHistoryState(defaultRequest(CloudQueryType.TRANSACTIONS)))
    val state = _state.asStateFlow()
    private var query: Job? = null

    init { search(null) }

    fun handle(intent: CloudHistoryIntent) {
        when (intent) {
            is CloudHistoryIntent.Select -> {
                reset(defaultRequest(intent.type))
                search(null)
            }
            is CloudHistoryIntent.BatchOrders -> {
                reset(defaultRequest(CloudQueryType.TRANSACTIONS).copy(byBatch = true, batchNo = intent.batchNo,
                    terminalSn = service.getConnectedDeviceId().orEmpty()))
                search(null)
            }
            is CloudHistoryIntent.Edit -> {
                reset(intent.request)
                _state.update { it.copy(recentWindow = false) }
            }
            CloudHistoryIntent.Search -> search(null)
            CloudHistoryIntent.NextPage -> _state.value.page?.nextToken?.let(::search)
        }
    }

    private fun reset(request: CloudQueryRequest) {
        query?.cancel()
        _state.value = CloudHistoryState(request)
    }

    private fun defaultRequest(type: CloudQueryType): CloudQueryRequest {
        val request = CloudQueryRequest(type = type, terminalSn = service.getConnectedDeviceId().orEmpty())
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
        CloudHistoryState(request, error = "Reconnect to refresh orders.")

    private fun search(token: String?) {
        var current = _state.value
        if (current.loading) return
        if (!connected()) {
            _state.value = disconnected(current.request)
            return
        }
        val previousPage = current.page.takeIf { token != null }
        if (token == null && current.recentWindow && current.request.type == CloudQueryType.TRANSACTIONS && !current.request.byBatch) {
            val recent = defaultRequest(CloudQueryType.TRANSACTIONS)
            current = current.copy(request = current.request.copy(startTime = recent.startTime, endTime = recent.endTime))
        }
        _state.value = current.copy(loading = true, page = previousPage, error = null)
        val appId = service.getAppId()
        val merchantId = service.getMerchantId()
        query = viewModelScope.launch {
            val result = try {
                val page = service.queryList(current.request, token) {
                    readCloudHistoryRecord(current.request.type, it)
                }
                if (!connected()) {
                    _state.value = disconnected(current.request)
                    return@launch
                }
                if (current.request.type == CloudQueryType.TRANSACTIONS) {
                    DependencyProvider.transactionRepository.syncCloudTransactions(
                        page.records.filterIsInstance<CloudOrderSummary>(), appId, merchantId
                    )
                }
                current.copy(loading = false, page = page, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = if (e is CloudBusinessException) "${e.code} · ${e.message}" else e.localizedMessage
                current.copy(loading = false, page = previousPage, error = message ?: "Unable to load records.")
            }
            _state.value = if (connected()) result else disconnected(current.request)
        }
    }
}
