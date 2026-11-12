package com.sunmi.tapro.taplink.demo.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class OrderGroupSequentialIdTest {

    @Test
    fun testOrderNumbersIncrementSequentiallyStartingFromOne() {
        val tx1 = createTestTransaction(
            requestId = "REQ-1",
            orderId = "ORDER-1",
            type = TransactionType.SALE,
            timestamp = 1000L
        )
        val tx2 = createTestTransaction(
            requestId = "REQ-2",
            orderId = "ORDER-2",
            type = TransactionType.SALE,
            timestamp = 2000L
        )
        val tx3 = createTestTransaction(
            requestId = "REQ-3",
            orderId = "ORDER-3",
            type = TransactionType.SALE,
            timestamp = 3000L
        )

        val groups = groupTransactionsByOrder(listOf(tx1, tx2, tx3))

        // Display list is sorted by latest timestamp descending (newest first: 3, 2, 1)
        assertEquals(3, groups.size)
        assertEquals("3", groups[0].getOrderNumber())
        assertEquals("ORDER-3", groups[0].orderId)

        assertEquals("2", groups[1].getOrderNumber())
        assertEquals("ORDER-2", groups[1].orderId)

        assertEquals("1", groups[2].getOrderNumber())
        assertEquals("ORDER-1", groups[2].orderId)
    }

    @Test
    fun testSingleOrderWithMultipleRelatedTransactionsKeepsSequentialId() {
        // Order 1 was created first at t=1000
        val sale1 = createTestTransaction(
            requestId = "REQ-SALE-1",
            orderId = "ORDER-1",
            type = TransactionType.SALE,
            timestamp = 1000L
        )
        // Order 2 was created second at t=2000
        val sale2 = createTestTransaction(
            requestId = "REQ-SALE-2",
            orderId = "ORDER-2",
            type = TransactionType.SALE,
            timestamp = 2000L
        )
        // Order 1 has a follow-up refund at t=3000
        val refund1 = createTestTransaction(
            requestId = "REQ-REFUND-1",
            orderId = "ORDER-1",
            type = TransactionType.REFUND,
            timestamp = 3000L
        )

        val groups = groupTransactionsByOrder(listOf(sale1, sale2, refund1))

        assertEquals(2, groups.size)

        // ORDER-1 has latest timestamp 3000, so it appears first
        val order1Group = groups.first { it.orderId == "ORDER-1" }
        assertEquals("1", order1Group.getOrderNumber())
        assertEquals(2, order1Group.transactions.size)
        assertTrue(order1Group.transactions.any { it.type == TransactionType.SALE })
        assertTrue(order1Group.transactions.any { it.type == TransactionType.REFUND })

        // ORDER-2 was created second, keeps #2
        val order2Group = groups.first { it.orderId == "ORDER-2" }
        assertEquals("2", order2Group.getOrderNumber())
        assertEquals(1, order2Group.transactions.size)
    }

    @Test
    fun testOrderNumbersResetStartingFromOneAfterBatchClose() {
        // Batch 1: Order 1 (t=1000), Order 2 (t=2000)
        val order1 = createTestTransaction(requestId = "REQ-1", orderId = "ORDER-1", type = TransactionType.SALE, timestamp = 1000L)
        val order2 = createTestTransaction(requestId = "REQ-2", orderId = "ORDER-2", type = TransactionType.SALE, timestamp = 2000L)

        // Batch Close executed at t=3000
        val batchClose = createTestTransaction(requestId = "REQ-BATCH", orderId = "BATCH-3000", type = TransactionType.BATCH_CLOSE, timestamp = 3000L)

        // Batch 2: Order 3 (t=4000), Order 4 (t=5000)
        val order3 = createTestTransaction(requestId = "REQ-3", orderId = "ORDER-3", type = TransactionType.SALE, timestamp = 4000L)
        val order4 = createTestTransaction(requestId = "REQ-4", orderId = "ORDER-4", type = TransactionType.SALE, timestamp = 5000L)

        val groups = groupTransactionsByOrder(listOf(order1, order2, batchClose, order3, order4))

        // In batch 2 (after batch close):
        val order3Group = groups.first { it.orderId == "ORDER-3" }
        val order4Group = groups.first { it.orderId == "ORDER-4" }
        assertEquals("1", order3Group.getOrderNumber())
        assertEquals("2", order4Group.getOrderNumber())

        // In batch 1 (before batch close):
        val order1Group = groups.first { it.orderId == "ORDER-1" }
        val order2Group = groups.first { it.orderId == "ORDER-2" }
        assertEquals("1", order1Group.getOrderNumber())
        assertEquals("2", order2Group.getOrderNumber())
    }

    private fun createTestTransaction(
        requestId: String,
        orderId: String,
        type: TransactionType,
        timestamp: Long
    ): Transaction {
        return Transaction(
            transactionRequestId = requestId,
            referenceOrderId = orderId,
            type = type,
            amount = BigDecimal("10.00"),
            currency = "USD",
            status = TransactionStatus.SUCCESS,
            timestamp = timestamp
        )
    }
}
