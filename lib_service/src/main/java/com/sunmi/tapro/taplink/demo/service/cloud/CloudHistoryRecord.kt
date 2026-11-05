package com.sunmi.tapro.taplink.demo.service.cloud

import com.fasterxml.jackson.databind.JsonNode
import java.math.BigDecimal

sealed interface CloudHistoryRecord

data class CloudOrderSummary(
    val transactionId: String,
    val requestId: String?,
    val orderId: String?,
    val terminalSn: String?,
    val type: String?,
    val status: String?,
    val currency: String?,
    val amount: BigDecimal?,
    val createTime: String?,
    val details: JsonNode
) : CloudHistoryRecord

data class CloudBatchSummary(
    val batchNo: String?,
    val channel: String?,
    val currency: String?,
    val batchTime: String?,
    val statistics: List<CloudBatchStatistic>,
    val status: String? = null
) : CloudHistoryRecord

data class CloudBatchStatistic(val label: String, val count: BigDecimal?, val amount: BigDecimal?)

fun readCloudHistoryRecord(type: CloudQueryType, row: JsonNode): CloudHistoryRecord {
    if (type == CloudQueryType.TRANSACTIONS) {
        val id = row.text("transactionId")
        check(!id.isNullOrBlank()) { "Transaction record is missing its transaction ID." }
        return CloudOrderSummary(
            id, row.text("transactionRequestId"), row.text("referenceOrderId"), row.text("terminalSn"),
            row.text("transactionType"), row.text("transactionStatus"), row.path("amount").text("priceCurrency"),
            row.path("amount").minorUnits("transAmount"), row.text("createTime"), row
        )
    }
    val categories = linkedMapOf(
        "sale" to "Sale", "forceAuth" to "Forced auth", "postAuth" to "Post-auth",
        "refund" to "Refund", "void" to "Void"
    )
    val statistics = buildList {
        val totalCount = row.minorUnits("totalCount")
        val totalAmount = row.minorUnits("netAmount")
        if (totalCount != null || totalAmount != null) add(CloudBatchStatistic("Total", totalCount, totalAmount))
        categories.forEach { (field, label) ->
            val count = row.minorUnits("${field}Count")
            val amount = row.minorUnits("${field}Amount")
            if (count != null || amount != null) add(CloudBatchStatistic(label, count, amount))
        }
        for ((field, label) in listOf("tipAmount" to "Tips", "taxAmount" to "Tax", "surchargeAmount" to "Surcharge")) {
            row.minorUnits(field)?.let { add(CloudBatchStatistic(label, null, it)) }
        }
    }
    return CloudBatchSummary(
        row.text("batchNo"), row.text("channelName") ?: row.text("channelCode"), row.text("priceCurrency"),
        row.text("batchTime") ?: row.text("startTime"), statistics, row.text("batchStatus")
    )
}

private fun JsonNode.text(name: String): String? =
    get(name)?.takeUnless { it.isNull }?.asText()

private fun JsonNode.minorUnits(name: String): BigDecimal? =
    get(name)?.takeIf { it.isIntegralNumber }?.decimalValue()
