package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import java.math.BigDecimal

fun SafUploadSummary.resolvedBaseAmount(): BigDecimal? =
    baseAmount?.takeIf { it.signum() >= 0 }
        ?: amount?.takeIf { it.signum() >= 0 }

fun SafUploadSummary.resolvedTransactionAmount(): BigDecimal? {
    totalAmount?.takeIf { it.signum() > 0 }?.let { return it }

    val base = baseAmount?.takeIf { it.signum() >= 0 }
    if (base != null) {
        return base + (tipAmount?.takeIf { it.signum() > 0 } ?: BigDecimal.ZERO)
    }

    return amount?.takeIf { it.signum() >= 0 }
}
