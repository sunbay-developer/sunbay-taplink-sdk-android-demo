package com.sunmi.tapro.taplink.demo.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Approved core N01/N02: route metadata must reach the public SDK query unchanged. */
class SdkQueryRequestsTest {
    @Test fun `query retains original request ID and explicit terminal`() {
        val request = SdkQueryRequests.create("original-request", "terminal-A")
        assertEquals("original-request", request.transactionRequestId)
        assertEquals("terminal-A", request.terminalSn)
    }
    @Test fun `default and explicit blank routes remain distinct`() {
        assertNull(SdkQueryRequests.create("original", null).terminalSn)
        assertEquals("  ", SdkQueryRequests.create("original", "  ").terminalSn)
    }
}
