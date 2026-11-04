package com.sunmi.tapro.taplink.demo.model

import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafTransactionStatusMapperTest {

    @Test
    fun `offline acceptance completes payment interaction while SAF result remains pending`() {
        assertTrue(
            isSafOfflineAcceptanceComplete(
                offlineApproved = true,
                safStatus = SafStatusOption.PENDING,
            )
        )
        assertTrue(
            isSafOfflineAcceptanceComplete(
                offlineApproved = true,
                safStatus = SafStatusOption.PROCESSING,
            )
        )
    }

    @Test
    fun `final or non-offline SAF states do not use local acceptance completion`() {
        assertFalse(
            isSafOfflineAcceptanceComplete(
                offlineApproved = false,
                safStatus = SafStatusOption.PENDING,
            )
        )
        assertFalse(
            isSafOfflineAcceptanceComplete(
                offlineApproved = true,
                safStatus = SafStatusOption.APPROVED,
            )
        )
        assertFalse(
            isSafOfflineAcceptanceComplete(
                offlineApproved = true,
                safStatus = SafStatusOption.DECLINED,
            )
        )
        assertFalse(
            isSafOfflineAcceptanceComplete(
                offlineApproved = true,
                safStatus = SafStatusOption.VOIDED,
            )
        )
    }
}
