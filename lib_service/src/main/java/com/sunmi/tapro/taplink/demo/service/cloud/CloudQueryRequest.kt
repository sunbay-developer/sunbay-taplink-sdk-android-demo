package com.sunmi.tapro.taplink.demo.service.cloud

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.databind.util.StdDateFormat
import java.text.ParseException
import java.util.concurrent.TimeUnit

enum class CloudQueryType(val path: String, private val rowsKey: String, val paginated: Boolean = false) {
    TRANSACTIONS("/v1/transaction/list", "records", true),
    PENDING_BATCHES("/v1/settlement/batch-query", "batchList"),
    CLOSED_BATCHES("/v1/settlement/batch-close-list", "batchCloseList"),
    MERCHANT_TERMINALS("/v2/merchant/terminals/query", "records", true);

    internal fun <T> readPage(response: CloudResponse, readRecord: (JsonNode) -> T): CloudQueryPage<T> {
        val rows = response.data?.get(rowsKey)
        check(rows != null && rows.isArray) { "Missing response array: $rowsKey" }
        // Keep optional per-type batch counts and minor-unit amounts exactly as returned.
        return CloudQueryPage(
            records = rows.map(readRecord),
            nextToken = response.data?.get("nextToken")?.textValue()?.takeIf { paginated && it.isNotEmpty() }
        )
    }
}

data class CloudQueryPage<T>(val records: List<T>, val nextToken: String?)

data class CloudQueryRequest(
    val type: CloudQueryType = CloudQueryType.TRANSACTIONS,
    val byBatch: Boolean = false,
    val batchNo: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val status: String = "",
    val transactionTypes: String = "",
    val terminalSn: String = "",
    val filterByTerminal: Boolean = false,
    val channelCode: String = "",
    val size: String = "100"
) {
    internal fun parameters(merchant: ObjectNode, nextToken: String?): ObjectNode = merchant.apply {
        require(path("appId").asText().isNotBlank() && path("merchantId").asText().isNotBlank()) {
            "Configure App ID and Merchant ID in Cloud settings."
        }
        when (type) {
            CloudQueryType.TRANSACTIONS -> {
                if (byBatch) {
                    require(batchNo.isNotBlank()) { "Enter a batch number." }
                    put("batchNo", batchNo.trim())
                } else {
                    addTimeRange(this, 7)
                }
                if (status.isNotBlank()) put("txnStatus", status.trim())
                val types = transactionTypes.split(',').map(String::trim).filter(String::isNotEmpty).distinct()
                if (types.isNotEmpty()) putArray("txnTypeArray").apply { types.forEach { add(it) } }
                if (filterByTerminal) {
                    require(terminalSn.isNotBlank()) { "Enter the terminal SN." }
                    put("terminalSn", terminalSn.trim())
                }
            }
            CloudQueryType.PENDING_BATCHES, CloudQueryType.CLOSED_BATCHES -> {
                require(terminalSn.isNotBlank()) { "Enter the terminal SN." }
                put("terminalSn", terminalSn.trim())
                if (type == CloudQueryType.CLOSED_BATCHES) {
                    if (channelCode.isNotBlank()) put("channelCode", channelCode.trim())
                    if (startTime.isNotBlank() || endTime.isNotBlank()) addTimeRange(this, 30)
                }
            }
            CloudQueryType.MERCHANT_TERMINALS -> Unit
        }
        if (type.paginated) {
            if (size.isNotBlank()) {
                val pageSize = size.trim().toIntOrNull()
                require(pageSize != null && pageSize in 1..200) { "Page size must be 1–200." }
                put("size", pageSize)
            }
            nextToken?.let { put("nextToken", it) }
        }
    }

    private fun addTimeRange(params: ObjectNode, maxDays: Long) {
        val start = startTime.trim()
        val end = endTime.trim()
        require(start.isNotEmpty() && end.isNotEmpty()) { "Enter both start and end times." }
        val span = parseTime(end) - parseTime(start)
        require(span in 0..TimeUnit.DAYS.toMillis(maxDays)) {
            "End time must be on or after start time and within $maxDays days."
        }
        params.put("startTime", start)
        params.put("endTime", end)
    }

    private fun parseTime(value: String): Long {
        val message = "Use an ISO 8601 time with an offset, e.g. 2026-09-04T12:00:00+08:00."
        require(OFFSET_DATE_TIME.matches(value)) { message }
        return try {
            requireNotNull(StdDateFormat().withLenient(false).parse(value)) { message }.time
        } catch (e: ParseException) {
            throw IllegalArgumentException(message, e)
        }
    }

    private companion object {
        val OFFSET_DATE_TIME = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?(?:Z|[+-]\d{2}:\d{2})""")
    }
}
