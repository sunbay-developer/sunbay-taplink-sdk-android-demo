package com.sunmi.tapro.taplink.saf.util

import java.math.BigDecimal
import java.math.RoundingMode

object RestaurantAmount {
    fun parseUsdToCents(value: String): Long? {
        val dollars = value.trim().takeIf(String::isNotEmpty)?.toBigDecimalOrNull()
            ?: return null
        if (dollars.signum() < 0 || dollars.scale() > 2) return null
        return runCatching {
            dollars.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
        }.getOrNull()
    }

    fun formatCents(cents: Long): String =
        AmountFormatter.format(BigDecimal.valueOf(cents, 2))

    fun centsToDollars(cents: Long): BigDecimal =
        BigDecimal.valueOf(cents, 2)
}
