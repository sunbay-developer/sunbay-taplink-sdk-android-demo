package com.sunmi.tapro.taplink.saf.util

import java.math.BigDecimal
import java.math.RoundingMode

/** Converts SDK smallest-unit amounts to the USD values shown by the SAF demo UI. */
object SafAmountFormatter {

    fun centsToUsd(cents: BigDecimal?): String = cents
        ?.movePointLeft(2)
        ?.setScale(2, RoundingMode.UNNECESSARY)
        ?.toPlainString()
        ?: ""

    fun centsToUsdCurrency(cents: BigDecimal?): String =
        AmountFormatter.format(cents?.movePointLeft(2))

    /** Parses a USD input and converts it to an integer smallest-unit amount. */
    fun usdToCents(value: String): BigDecimal? = value
        .trim()
        .takeIf(String::isNotEmpty)
        ?.toBigDecimalOrNull()
        ?.takeIf { it.signum() > 0 && it.scale() <= 2 }
        ?.movePointRight(2)
        ?.setScale(0, RoundingMode.UNNECESSARY)
}
