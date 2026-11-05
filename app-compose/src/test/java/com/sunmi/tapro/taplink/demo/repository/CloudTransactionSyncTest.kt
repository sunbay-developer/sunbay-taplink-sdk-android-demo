package com.sunmi.tapro.taplink.demo.repository

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.sunmi.tapro.taplink.demo.model.*
import com.sunmi.tapro.taplink.demo.service.cloud.*
import com.sunmi.tapro.taplink.demo.ui.screens.list.TransactionListState
import com.sunmi.tapro.taplink.demo.ui.screens.list.getDisplayList
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class CloudTransactionSyncTest {
    private val mapper = jacksonObjectMapper().disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
    private fun record(): CloudOrderSummary = readCloudHistoryRecord(
        CloudQueryType.TRANSACTIONS,
        mapper.readTree("""{"transactionId":"tx1","transactionRequestId":"req1","referenceOrderId":"order1",
            "transactionType":"SALE","transactionStatus":"SUCCESS","terminalSn":"SN1",
            "createTime":"2026-11-05T10:00:00Z","amount":{"priceCurrency":"USD","orderAmount":1000,"transAmount":1250,"tipAmount":0}
            ,"batchNo":"123","transactionBatchStatus":"C","relatedTransactionStatus":"PART_REFUNDED"
            } """)
    ) as CloudOrderSummary

    private fun local(mode: ConnectionMode? = ConnectionMode.CLOUD) = Transaction(
        transactionRequestId = "req1", type = TransactionType.SALE, amount = BigDecimal.TEN,
        currency = "USD", status = TransactionStatus.PROCESSING, timestamp = 1L,
        connectionMode = mode, description = "Local basket", receiptJson = "receipt", tipAmount = BigDecimal.ONE
    )

    @Test fun syncUpdatesExistingOrderByRequestIdAndPreservesLocalDetails() {
        val updated = mergeCloudTransactions(listOf(local().copy(referenceOrderId = "local-basket")), listOf(record()), "app", "merchant").single()
        assertEquals("tx1", updated.transactionId)
        assertEquals("req1", updated.transactionRequestId)
        assertEquals(TransactionStatus.SUCCESS, updated.status)
        assertEquals(BigDecimal("12.50"), updated.totalAmount)
        assertEquals(BigDecimal("0.00"), updated.tipAmount)
        assertEquals("Local basket", updated.description)
        assertEquals("local-basket", updated.referenceOrderId)
        assertEquals("receipt", updated.receiptJson)
        assertEquals("SN1", updated.terminalSn)
        assertEquals("C", updated.transactionBatchStatus)
        assertEquals("PART_REFUNDED", updated.relatedTransactionStatus)
        assertEquals("merchant", updated.cloudMerchantId)
    }

    @Test fun repeatedAndOverlappingPagesAreIdempotentIncludingMissingRequestIds() {
        val noRequestId = record().copy(requestId = null)
        val first = mergeCloudTransactions(emptyList(), listOf(noRequestId, noRequestId), "app", "merchant")
        val second = mergeCloudTransactions(first, listOf(record()), "app", "merchant")
        assertEquals(1, second.size)
        assertEquals(first.single().transactionRequestId, second.single().transactionRequestId)
        assertEquals(ConnectionMode.CLOUD, second.single().connectionMode)
        assertEquals(second, mergeCloudTransactions(second, listOf(record()), "app", "merchant"))
    }

    @Test fun syncPreservesKnownSdkOriginsLegacyModeAndOtherMerchantData() {
        val lan = local(ConnectionMode.LAN)
        assertEquals(listOf(lan), mergeCloudTransactions(listOf(lan), listOf(record()), "app", "merchant"))
        val otherMerchant = local().copy(cloudMerchantId = "other")
        assertEquals(listOf(otherMerchant), mergeCloudTransactions(listOf(otherMerchant), listOf(record()), "app", "merchant"))
        val legacy = mergeCloudTransactions(listOf(local(null)), listOf(record()), "app", "merchant").single()
        assertNull(legacy.connectionMode)
        assertEquals(TransactionStatus.SUCCESS, legacy.status)
    }

    @Test fun invalidPageLeavesTheInputUntouchedAndOmittedFieldsPreserveExistingData() {
        val before = listOf(local())
        assertThrows(IllegalArgumentException::class.java) {
            mergeCloudTransactions(listOf(local().copy(transactionId = "other")), listOf(record()), "app", "merchant")
        }
        assertThrows(IllegalArgumentException::class.java) {
            mergeCloudTransactions(before, listOf(record(), record().copy(transactionId = "bad", requestId = "bad", type = null)), "app", "merchant")
        }
        assertEquals(TransactionStatus.PROCESSING, before.single().status)
        val minimal = readCloudHistoryRecord(CloudQueryType.TRANSACTIONS,
            mapper.readTree("""{"transactionId":"tx1","transactionRequestId":"req1"}""")) as CloudOrderSummary
        val updated = mergeCloudTransactions(before, listOf(minimal), "app", "merchant").single()
        assertEquals(BigDecimal.ONE, updated.tipAmount)
        assertEquals(TransactionStatus.PROCESSING, updated.status)
    }

    @Test fun modeAndBatchFiltersWorkWithPersistedAndLegacyTransactions() {
        val cloud = mergeCloudTransactions(emptyList(), listOf(record()), "app", "merchant").single()
        val lan = local(ConnectionMode.LAN).copy(transactionRequestId = "lan", referenceOrderId = "lan")
        val legacy = local(null).copy(transactionRequestId = "legacy", referenceOrderId = "legacy")
        val state = TransactionListState(transactions = listOf(cloud, lan, legacy))
        assertEquals(3, state.getDisplayList().size)
        assertEquals(listOf(cloud), state.copy(connectionModeFilter = ConnectionMode.CLOUD).getDisplayList().flatMap { it.transactions })
        assertEquals(listOf(legacy), state.copy(unknownModeOnly = true).getDisplayList().flatMap { it.transactions })
        assertTrue(state.copy(cloudBatchFilter = "other").getDisplayList().isEmpty())
        assertEquals(1, state.copy(cloudBatchFilter = "123").getDisplayList().size)
        val restored = mapper.readValue<Transaction>(mapper.writeValueAsString(cloud))
        assertEquals(ConnectionMode.CLOUD, restored.connectionMode)
        assertEquals("merchant", restored.cloudMerchantId)
        val oldJson = mapper.valueToTree<com.fasterxml.jackson.databind.node.ObjectNode>(legacy)
        oldJson.remove("connectionMode")
        assertNull(mapper.readValue<Transaction>(oldJson.toString()).connectionMode)
    }
}
