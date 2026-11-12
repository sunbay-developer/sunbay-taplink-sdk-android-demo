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
