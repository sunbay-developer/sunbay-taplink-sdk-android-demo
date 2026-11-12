package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RestaurantCheckoutState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentChecksSequentialTest {

    @Test
    fun testRecentOrdersSequentialOrderNumberMapping() {
        val order1 = createOrder(requestId = "REQ-1", createdAt = 1000L)
        val order2 = createOrder(requestId = "REQ-2", createdAt = 2000L)
        val order3 = createOrder(requestId = "REQ-3", createdAt = 3000L)

        // When orders are stored or listed
        val orders = listOf(order3, order2, order1) // newest first

        // Chronological map starts from 1
        val orderNumberMap = orders.sortedBy { it.createdAt }
            .mapIndexed { index, order -> order.transactionRequestId to (index + 1) }
            .toMap()

        assertEquals(1, orderNumberMap["REQ-1"])
        assertEquals(2, orderNumberMap["REQ-2"])
        assertEquals(3, orderNumberMap["REQ-3"])
    }

    @Test
    fun testOrderWithMultipleRelatedTransactions() {
        val refund = RestaurantRelatedTransaction(
            transactionRequestId = "REQ-REF-1",
            originalTransactionRequestId = "REQ-1",
            type = RestaurantRelatedTransactionType.REFUND,
            status = RestaurantPaymentStatus.APPROVED,
            createdAt = 1500L,
            updatedAt = 1500L,
            amountCents = 500L
        )

        val void = RestaurantRelatedTransaction(
            transactionRequestId = "REQ-VOID-1",
            originalTransactionRequestId = "REQ-1",
            type = RestaurantRelatedTransactionType.VOID,
            status = RestaurantPaymentStatus.VOIDED,
            createdAt = 2000L,
            updatedAt = 2000L,
            amountCents = 1000L
        )

        val order = createOrder(
            requestId = "REQ-1",
            createdAt = 1000L,
            relatedTransactions = listOf(refund, void)
        )

        assertEquals(2, order.relatedTransactions.size)
        val totalTransactions = 1 + order.relatedTransactions.size
        assertEquals(3, totalTransactions)
    }

    @Test
    fun testStateQueryResultInitialState() {
        val state = RestaurantCheckoutState()
        assertNull(state.queriedPaymentResult)
        assertEquals(false, state.showQueryDialog)
        assertEquals(false, state.isQuerying)
    }

    private fun createOrder(
        requestId: String,
        createdAt: Long,
        relatedTransactions: List<RestaurantRelatedTransaction> = emptyList()
    ): RestaurantOrderRecord {
        return RestaurantOrderRecord(
            referenceOrderId = "ORD-$requestId",
            transactionRequestId = requestId,
            tableName = "Table 1",
            diningMode = DiningMode.DINE_IN,
            lineSummary = "1x Burger",
            subtotalCents = 1000L,
            taxCents = 0L,
            estimatedTotalCents = 1000L,
            saleMode = RestaurantSaleMode.AUTO,
            status = RestaurantPaymentStatus.APPROVED,
            createdAt = createdAt,
            updatedAt = createdAt,
            relatedTransactions = relatedTransactions
        )
    }
}
