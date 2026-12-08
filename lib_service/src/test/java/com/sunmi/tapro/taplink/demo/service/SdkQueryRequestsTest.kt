package com.sunmi.tapro.taplink.demo.service

import org.junit.Assert.assertEquals
import org.junit.Test

/** Approved core N01/N02: query metadata must reach the public SDK query unchanged. */
class SdkQueryRequestsTest {
    @Test fun `query retains original request ID`() {
        val request = SdkQueryRequests.create("original-request", null)
        assertEquals("original-request", request.transactionRequestId)
    }
    @Test fun `dual ID query preserves both IDs for backend fallback`() {
        val request = SdkQueryRequests.create("original", null, "gateway")
        assertEquals("original", request.transactionRequestId)
        assertEquals("gateway", request.transactionId)
    }
}
