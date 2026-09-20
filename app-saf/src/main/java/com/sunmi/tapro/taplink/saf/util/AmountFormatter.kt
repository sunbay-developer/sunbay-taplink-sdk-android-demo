package com.sunmi.tapro.taplink.saf.util

import java.math.BigDecimal
import java.text.DecimalFormat

/** Formats monetary amounts with a `$` prefix for the SAF demo UI. */
object AmountFormatter {

    private val formatter = DecimalFormat("$#,##0.00")

    fun format(amount: BigDecimal?): String =
        if (amount != null) formatter.format(amount) else "$0.00"
}
