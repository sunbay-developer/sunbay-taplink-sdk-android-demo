package com.sunmi.tapro.taplink.saf.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class SafAmountFormatterTest {

    @Test
    fun usdInputConvertsToCentsForValidationAndBackToDollarsForPayment() {
        val cents = SafAmountFormatter.usdToCents("12.34")

        assertEquals(BigDecimal("1234"), cents)
        assertEquals(BigDecimal("12.34"), cents?.movePointLeft(2))
    }
}
