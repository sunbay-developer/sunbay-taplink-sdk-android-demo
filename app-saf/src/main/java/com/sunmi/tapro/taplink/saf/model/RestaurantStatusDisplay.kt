package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption

data class RestaurantStatusDisplay(
    val status: RestaurantPaymentStatus,
    val title: String,
    val safBadge: SafStatusOption?,
    val guidance: String?,
)

fun restaurantStatusDisplay(
    orderStatus: RestaurantPaymentStatus?,
    safStatus: SafStatusOption?,
    transactionStatus: String? = null,
): RestaurantStatusDisplay {
    val returnedStatus = resolveRestaurantSafStatus(safStatus, transactionStatus?.uppercase())
    val status = when {
        orderStatus == RestaurantPaymentStatus.VOIDED -> orderStatus
        returnedStatus.isConfirmed -> returnedStatus
        orderStatus?.isConfirmed == true -> orderStatus
        returnedStatus != RestaurantPaymentStatus.NEEDS_REVIEW -> returnedStatus
        else -> orderStatus ?: returnedStatus
    }
    return RestaurantStatusDisplay(
        status = status,
        title = status.displayText(),
        safBadge = when {
            safStatus == SafStatusOption.VOIDED -> safStatus
            status == RestaurantPaymentStatus.LOCALLY_ACCEPTED -> safStatus
            else -> null
        },
        guidance = when (status) {
            RestaurantPaymentStatus.LOCALLY_ACCEPTED -> "Final approval is pending."
            RestaurantPaymentStatus.NEEDS_REVIEW -> "Query this request before attempting another payment."
            else -> null
        },
    )
}

private val RestaurantPaymentStatus.isConfirmed: Boolean
    get() = this == RestaurantPaymentStatus.APPROVED || this == RestaurantPaymentStatus.DECLINED ||
        this == RestaurantPaymentStatus.CANCELLED || this == RestaurantPaymentStatus.VOIDED
