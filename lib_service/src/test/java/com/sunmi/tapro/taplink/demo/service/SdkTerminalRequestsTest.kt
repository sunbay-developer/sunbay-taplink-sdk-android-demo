package com.sunmi.tapro.taplink.demo.service

import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class SdkTerminalRequestsTest {
    @Test fun directedSaleKeepsCentsAndOriginalRequestIdentity() {
        val request = SdkTerminalRequests.sale("SN-A", "new-request-123", 1234, "USD", PrintReceipt.values().first())
        assertEquals("SN-A", request.terminalSn)
        assertEquals("new-request-123", request.transactionRequestId)
        assertEquals(BigDecimal("1234"), request.amount.orderAmount)
    }
    @Test fun eachAdditionalConnectionKeepsItsOwnEndpoint() {
        val a = SdkTerminalRequests.connection("192.168.1.10", 8443)
        val b = SdkTerminalRequests.connection("192.168.1.11", 8444)
        assertEquals("192.168.1.10", a.host)
        assertEquals(8443, a.port)
        assertEquals("192.168.1.11", b.host)
    }
}
