package com.sunmi.tapro.taplink.saf.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestaurantAmountTest {

    @Test
    fun parseUsdToCents_usesSmallestCurrencyUnit() {
        assertEquals(1_234L, RestaurantAmount.parseUsdToCents("12.34"))
        assertEquals(1_200L, RestaurantAmount.parseUsdToCents("12"))
        assertEquals(0L, RestaurantAmount.parseUsdToCents("0.00"))
    }

    @Test
    fun parseUsdToCents_rejectsInvalidAmounts() {
        assertNull(RestaurantAmount.parseUsdToCents("-1.00"))
        assertNull(RestaurantAmount.parseUsdToCents("1.234"))
        assertNull(RestaurantAmount.parseUsdToCents("not-an-amount"))
        assertNull(RestaurantAmount.parseUsdToCents(""))
    }

    @Test
    fun centsToDollars_matchesPaymentServiceInputContract() {
        assertEquals("12.34", RestaurantAmount.centsToDollars(1_234).toPlainString())
        assertEquals("0.05", RestaurantAmount.centsToDollars(5).toPlainString())
    }
}
