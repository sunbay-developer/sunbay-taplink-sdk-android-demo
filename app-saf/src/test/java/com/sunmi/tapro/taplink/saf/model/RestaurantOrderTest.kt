package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestaurantOrderTest {

    @Test
    fun autoMode_omitsSafMode() {
        assertNull(RestaurantSaleMode.AUTO.safMode)
        assertEquals(SafModeOption.ONLINE_ONLY, RestaurantSaleMode.ONLINE_ONLY.safMode)
        assertEquals(SafModeOption.OFFLINE_ONLY, RestaurantSaleMode.OFFLINE_ONLY.safMode)
    }

    @Test
    fun safStatus_doesNotTreatPendingAsApproved() {
        assertEquals(
            RestaurantPaymentStatus.LOCALLY_ACCEPTED,
            resolveRestaurantSafStatus(SafStatusOption.PENDING),
        )
        assertEquals(
            RestaurantPaymentStatus.LOCALLY_ACCEPTED,
            resolveRestaurantSafStatus(SafStatusOption.PROCESSING),
        )
        assertEquals(
            RestaurantPaymentStatus.APPROVED,
            resolveRestaurantSafStatus(SafStatusOption.APPROVED),
        )
        assertEquals(
            RestaurantPaymentStatus.DECLINED,
            resolveRestaurantSafStatus(SafStatusOption.DECLINED),
        )
    }
}
