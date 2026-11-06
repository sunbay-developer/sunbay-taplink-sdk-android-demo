package com.sunmi.tapro.taplink.demo.service

import com.sunmi.tapro.taplink.sdk.api.TaplinkApi
import com.sunmi.tapro.taplink.sdk.config.ConnectionConfig
import com.sunmi.tapro.taplink.sdk.enums.ConnectionMode
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import com.sunmi.tapro.taplink.sdk.model.request.QueryRequest
import com.sunmi.tapro.taplink.sdk.model.request.transaction.*
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.math.BigDecimal

class NormalSdkFlowTest {
    private val callback = object : PaymentCallback {
        override fun onSuccess(result: PaymentResult) = Unit
        override fun onFailure(code: String, message: String) = Unit
    }

    @Test fun dualIdQueryKeepsBothIdentifiersOnTheSelectedTerminal() {
        val sent = mutableListOf<Any>()
        val target = TaplinkPaymentService(dispatch = { request, _ -> sent += request }).forTerminal("B")
        target.executeQueryWithIds("REQ-A", "TX-A", callback)
        val query = sent.single() as QueryRequest
        assertEquals("B", query.terminalSn)
        assertEquals("REQ-A", query.transactionRequestId)
        assertEquals("TX-A", query.transactionId)
    }

    @Test fun detailOverrideTargetsAnotherTerminalWithOriginalOrderReferences() {
        val sent = mutableListOf<Any>()
        val target = TaplinkPaymentService(dispatch = { request, _ -> sent += request }).forTerminal("B")
        target.executeQuery("REQ-A", callback)
        target.executeRefund("ORDER-A", "REFUND-B", "TX-A", "REQ-A", BigDecimal.ONE,
            "USD", "Refund", null, callback = callback)
        val query = sent[0] as QueryRequest
        assertEquals("B", query.terminalSn)
        assertEquals("REQ-A", query.transactionRequestId)
        val refund = sent[1] as RefundRequest
        assertEquals("B", refund.terminalSn)
        assertEquals("TX-A", refund.originalTransactionId)
        assertNull(refund.originalTransactionRequestId)
    }

    @Test fun terminalInfoRoutesToSelectedSnOrUsesLegacyOverload() {
        val targets = mutableListOf<String?>()
        val sdk = Proxy.newProxyInstance(TaplinkApi::class.java.classLoader, arrayOf(TaplinkApi::class.java)) { _, method, args ->
            assertEquals("getTerminalInfo", method.name)
            targets.add(if (args.size == 2) args[0] as String else null)
            null
        } as TaplinkApi
        val service = TaplinkPaymentService(sdkProvider = { sdk })
        val listener = object : TerminalInfoCallback {
            override fun onSuccess(info: TerminalInfo) = Unit
            override fun onFailure(code: String, message: String) = Unit
        }
        service.forTerminal("B").getTerminalInfo(listener)
        service.forTerminal("A").getTerminalInfo(listener)
        service.getTerminalInfo(listener)
        assertEquals(listOf("B", "A", null), targets)
    }

    @Test fun normalSaleQueryAbortStayOnOriginalTerminalAfterAnotherCheckout() {
        val sent = mutableListOf<Pair<String, Any>>()
        val root = TaplinkPaymentService(dispatch = { request, _ -> sent += request.javaClass.simpleName to request })
        root.setRequestTimeoutMillis(20000)
        root.setPrintReceipt(PrintReceipt.NONE)
        val original = root.forTerminal("A")
        original.executeSale("ORDER-A", "REQ-A", BigDecimal("12.34"), "USD", "sale", callback = callback)
        root.forTerminal("B").executeSale("ORDER-B", "REQ-B", BigDecimal("5.00"), "USD", "sale", callback = callback)
        original.executeQuery("REQ-A", callback)
        original.executeAbort(null, "REQ-A", "cancel original", callback)
        val sale = sent[0].second as SaleRequest
        assertEquals("A", sale.terminalSn)
        assertEquals(BigDecimal("1234"), sale.amount.orderAmount)
        assertEquals(20000L, sale.requestTimeout)
        assertEquals(PrintReceipt.NONE, sale.printReceipt)
        assertEquals("B", (sent[1].second as SaleRequest).terminalSn)
        assertEquals("A", (sent[2].second as QueryRequest).terminalSn)
        assertEquals("REQ-A", (sent[2].second as QueryRequest).transactionRequestId)
        assertEquals("A", (sent[3].second as AbortRequest).terminalSn)
        assertEquals("REQ-A", (sent[3].second as AbortRequest).originalTransactionRequestId)
    }

    @Test fun existingTransactionOperationsCarryTargetAndPreserveAmountConversion() {
        val sent = mutableListOf<Pair<String, Any>>()
        val service = TaplinkPaymentService(dispatch = { request, _ -> sent += request.javaClass.simpleName to request }).forTerminal("A")
        service.executeAuth("ORDER-A", "AUTH-A", BigDecimal.TEN, "USD", "auth", callback = callback)
        service.executeForcedAuth("ORDER-A", "FORCE-A", BigDecimal.TEN, "USD", "force", callback = callback)
        service.executeRefund("ORDER-A", "REFUND-A", "TX-A", "REQ-A", BigDecimal.ONE, "USD", "refund", null, callback = callback)
        service.executeRefund("ORDER-A", "REFUND-B", "", "", BigDecimal.ONE, "USD", "refund", null, callback = callback)
        service.executeVoid(
            referenceOrderId = "ORDER-A",
            transactionRequestId = "VOID-A",
            originalTransactionId = "TX-A",
            description = "void",
            reason = null,
            callback = callback,
        )
        service.executePostAuth("ORDER-A", "POST-A", "TX-A", BigDecimal.TEN, "USD", "post", callback = callback)
        service.executeIncrementalAuth("ORDER-A", "INC-A", "TX-A", BigDecimal.ONE, "USD", "inc", callback = callback)
        service.executeTipAdjust("ORDER-A", "TIP-A", "TX-A", "REQ-A", BigDecimal.ONE, "tip", callback)
        service.executeBatchClose("BATCH-A", "batch", PrintReceipt.NONE, callback)
        assertEquals(9, sent.size)
        sent.forEach { assertEquals(it.first, "A", (it.second as BaseTransactionRequest).terminalSn) }
        assertEquals(BigDecimal("1000"), (sent[0].second as AuthRequest).amount.orderAmount)
        assertEquals("TX-A", (sent[2].second as RefundRequest).originalTransactionId)
        assertNull((sent[2].second as RefundRequest).referenceOrderId)
        assertEquals("ORDER-A", (sent[3].second as RefundRequest).referenceOrderId)
        service.executeQueryByTransactionId("TX-A", callback)
        assertEquals("A", (sent.last().second as QueryRequest).terminalSn)
    }

    @Test fun repeatedConnectDoesNotDisconnectAndCallbacksKeepTheirOwnListener() {
        val connections = mutableListOf<Pair<ConnectionConfig, com.sunmi.tapro.taplink.sdk.callback.ConnectionListener>>()
        val disconnects = mutableListOf<String>()
        val sdk = Proxy.newProxyInstance(TaplinkApi::class.java.classLoader, arrayOf(TaplinkApi::class.java)) { _, method, args ->
            when (method.name) {
                "isConnected" -> false
                "connect" -> { connections += (args[0] as ConnectionConfig) to (args[1] as com.sunmi.tapro.taplink.sdk.callback.ConnectionListener); Unit }
                "disconnect" -> { disconnects += args?.firstOrNull()?.toString() ?: "ALL"; Unit }
                else -> null
            }
        } as TaplinkApi
        val service = TaplinkPaymentService(sdkProvider = { sdk }, onMain = { it() })
        val events = mutableListOf<String>()
        fun listener(label: String) = object : ConnectionListener {
            override fun onConnected(deviceId: String, taproVersion: String) { events += "$label:$deviceId" }
            override fun onDisconnected(reason: String) { events += "$label:disconnected" }
            override fun onError(code: String, message: String) = Unit
        }
        service.connect(ConnectionConfig().setConnectionMode(ConnectionMode.LAN).setHost("192.168.1.10").setPort(8443), listener("first"))
        service.connect(ConnectionConfig().setConnectionMode(ConnectionMode.LAN).setHost("192.168.1.11").setPort(8443), listener("second"))
        connections[1].second.onConnected("B", "1.1.1")
        connections[0].second.onConnected("A", "1.1.1")
        assertEquals(listOf("second:B", "first:A"), events)
        assertTrue(disconnects.isEmpty())
        assertEquals(listOf("192.168.1.10", "192.168.1.11"), connections.map { it.first.host })
        service.disconnectTerminal("A")
        service.disconnect()
        assertEquals(listOf("A", "ALL"), disconnects)
    }

    @Test fun safSaleAndLocalVoidKeepOriginalTerminalAndNullableOutcome() {
        val sent = mutableListOf<Any>()
        val delivered = mutableListOf<PaymentResult>()
        val root = TaplinkPaymentService(dispatch = { request, cb ->
            sent += request
            cb.onSuccess(com.sunmi.tapro.taplink.sdk.model.response.PaymentResult(
                code = "100", transactionRequestId = "REQ-A", transactionStatus = null,
                safStatus = if (request is VoidRequest) com.sunmi.tapro.taplink.sdk.enums.SafStatus.VOIDED
                    else com.sunmi.tapro.taplink.sdk.enums.SafStatus.APPROVED,
                amount = com.sunmi.tapro.taplink.sdk.model.common.TransactionAmount(
                    orderAmount = BigDecimal("1000"), transAmount = BigDecimal("1234"), tipAmount = BigDecimal("234")
                )
            ))
        })
        root.setRequestTimeoutMillis(20000)
        val original = root.forTerminal("A")
        val listener = object : PaymentCallback {
            override fun onSuccess(result: PaymentResult) { delivered += result }
            override fun onFailure(code: String, message: String) { fail("$code: $message") }
        }
        original.executeSaleWithSaf("ORDER-A", "REQ-A", BigDecimal.TEN, "USD", "sale",
            safMode = SafModeOption.OFFLINE_ONLY, callback = listener)
        root.forTerminal("B")
        original.voidPendingSafTransaction("REQ-A", listener)
        val sale = sent[0] as SaleRequest
        val void = sent[1] as VoidRequest
        assertEquals("A", sale.terminalSn)
        assertEquals(20000L, sale.requestTimeout)
        assertEquals("A", void.terminalSn)
        assertEquals("REQ-A", void.originalTransactionRequestId)
        assertTrue(void.transactionRequestId.length <= 32)
        assertNotEquals("REQ-A", void.transactionRequestId)
        assertEquals(listOf(SafStatusOption.APPROVED, SafStatusOption.VOIDED), delivered.map { it.safStatus })
        assertTrue(delivered.all { it.transactionStatus == null })
        assertEquals(BigDecimal("12.34"), delivered[0].amount?.transAmount)
    }
}
