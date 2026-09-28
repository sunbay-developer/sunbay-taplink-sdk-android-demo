package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.TransactionAmount
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class RestaurantPaymentAmountsTest {

    @Test
    fun queryAmounts_convertPaymentServiceDollarsToCents() {
        val amounts = TransactionAmount(
            priceCurrency = "USD",
            transAmount = BigDecimal("9.94"),
            orderAmount = BigDecimal("7.95"),
            taxAmount = null,
            serviceFee = null,
            tipAmount = BigDecimal("1.99"),
            cashbackAmount = null,
        ).toRestaurantPaymentAmounts()

        assertEquals(795L, amounts.orderAmountCents)
        assertEquals(199L, amounts.tipAmountCents)
        assertEquals(994L, amounts.transactionAmountCents)
    }

    @Test
    fun zeroTransactionAmount_fallsBackToAmountComponents() {
        val amounts = TransactionAmount(
            priceCurrency = "USD",
            transAmount = BigDecimal.ZERO,
            orderAmount = BigDecimal("21.90"),
            taxAmount = null,
            serviceFee = null,
            tipAmount = BigDecimal("5.48"),
            cashbackAmount = null,
        ).toRestaurantPaymentAmounts()

        assertEquals(2_190L, amounts.orderAmountCents)
        assertEquals(548L, amounts.tipAmountCents)
        assertEquals(2_738L, amounts.transactionAmountCents)
    }

    @Test
    fun topLevelTip_fillsMissingNestedTip() {
        val amounts = TransactionAmount(
            priceCurrency = "USD",
            transAmount = BigDecimal.ZERO,
            orderAmount = BigDecimal("21.90"),
            taxAmount = null,
            serviceFee = null,
            tipAmount = null,
            cashbackAmount = null,
        ).toRestaurantPaymentAmounts(fallbackTipAmount = BigDecimal("5.48"))

        assertEquals(548L, amounts.tipAmountCents)
        assertEquals(2_738L, amounts.transactionAmountCents)
    }
}
