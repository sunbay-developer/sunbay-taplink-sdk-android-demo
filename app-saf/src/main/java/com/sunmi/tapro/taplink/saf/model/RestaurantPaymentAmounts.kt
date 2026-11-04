package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.TransactionAmount
import java.math.BigDecimal
import java.math.RoundingMode

data class RestaurantPaymentAmounts(
    val orderAmountCents: Long?,
    val taxAmountCents: Long?,
    val tipAmountCents: Long?,
    val transactionAmountCents: Long?,
)

fun TransactionAmount.toRestaurantPaymentAmounts(
    fallbackTipAmount: BigDecimal? = null,
): RestaurantPaymentAmounts {
    val resolvedTipAmount = tipAmount ?: fallbackTipAmount
    val orderCents = orderAmount?.dollarsToCentsExactOrNull()
    val taxCents = taxAmount?.dollarsToCentsExactOrNull()
    val tipCents = resolvedTipAmount?.dollarsToCentsExactOrNull()
    val transactionCents = transAmount
        ?.takeIf { it.signum() > 0 }
        ?.dollarsToCentsExactOrNull()
        ?: listOf(
            orderAmount,
            taxAmount,
            serviceFee,
            resolvedTipAmount,
            cashbackAmount,
        ).filterNotNull()
            .takeIf(List<BigDecimal>::isNotEmpty)
            ?.fold(BigDecimal.ZERO, BigDecimal::add)
            ?.dollarsToCentsExactOrNull()

    return RestaurantPaymentAmounts(
        orderAmountCents = orderCents,
        taxAmountCents = taxCents,
        tipAmountCents = tipCents,
        transactionAmountCents = transactionCents,
    )
}

fun BigDecimal.dollarsToCentsExactOrNull(): Long? = runCatching {
    movePointRight(2)
        .setScale(0, RoundingMode.UNNECESSARY)
        .longValueExact()
}.getOrNull()
