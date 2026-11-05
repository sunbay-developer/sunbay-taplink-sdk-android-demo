package com.sunmi.tapro.taplink.demo.service.cloud

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class CloudHistoryRecordTest {
    private val json = ObjectMapper()

    @Test fun queryingASyncedOrderKeepsLargeAmountsAndZeroTips() {
        val data = json.readTree("""{"transactionStatus":"SUCCESS","amount":{"transAmount":3000000000,"tipAmount":0}}""")
            as com.fasterxml.jackson.databind.node.ObjectNode
        val result = CloudResponseMapper.mapToPaymentResult(CloudResponse("0", "", null, data), "QUERY")
        assertEquals(BigDecimal("30000000.00"), result.amount?.transAmount)
        assertEquals(BigDecimal("0.00"), result.amount?.tipAmount)
    }

    @Test fun orderKeepsTheServerIdentifiersStatusTerminalAndMinorUnits() {
        val row = readCloudHistoryRecord(CloudQueryType.TRANSACTIONS, json.readTree("""
            {"transactionId":"tx1","transactionRequestId":"req1","referenceOrderId":"order1",
             "transactionType":"AUTH","transactionStatus":"PROCESSING","terminalSn":"SN1",
             "amount":{"priceCurrency":"USD","transAmount":3000000000}}
        """)) as CloudOrderSummary
        assertEquals("tx1", row.transactionId)
        assertEquals("req1", row.requestId)
        assertEquals("SN1", row.terminalSn)
        assertEquals("PROCESSING", row.status)
        assertEquals(BigDecimal("3000000000"), row.amount)
    }

    @Test fun batchRowsPreserveZeroAndOmittedPerTypeStatistics() {
        for (type in listOf(CloudQueryType.PENDING_BATCHES, CloudQueryType.CLOSED_BATCHES)) {
            val row = readCloudHistoryRecord(type, json.readTree("""
                {"batchNo":"1","channelCode":"TSYS","priceCurrency":"USD","totalCount":2,"netAmount":800,
                 "saleCount":0,"saleAmount":0,"postAuthCount":2,"postAuthAmount":800}
            """)) as CloudBatchSummary
            assertEquals("1", row.batchNo)
            assertEquals(listOf("Total", "Sale", "Post-auth"), row.statistics.map { it.label })
            assertEquals(BigDecimal.ZERO, row.statistics[1].amount)
            assertEquals(BigDecimal("2"), row.statistics[0].count)
            assertEquals(BigDecimal("800"), row.statistics[2].amount)
        }
    }

    @Test fun absentAmountAndStatusStayAbsent() {
        val row = readCloudHistoryRecord(CloudQueryType.TRANSACTIONS,
            json.readTree("""{"transactionId":"tx2"}""")) as CloudOrderSummary
        assertNull(row.amount)
        assertNull(row.status)
        assertThrows(IllegalStateException::class.java) {
            readCloudHistoryRecord(CloudQueryType.TRANSACTIONS, json.readTree("{}"))
        }
    }
}
