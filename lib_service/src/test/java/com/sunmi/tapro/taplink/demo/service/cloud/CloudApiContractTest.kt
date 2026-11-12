package com.sunmi.tapro.taplink.demo.service.cloud

import com.fasterxml.jackson.databind.ObjectMapper
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.sdk.model.common.TipConfig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class CloudApiContractTest {
    private val json = ObjectMapper()
    private val service = CloudPaymentService(onMain = { it() })
    private val server = MockWebServer()
    private val results = LinkedBlockingQueue<PaymentResult>()
    private val failures = LinkedBlockingQueue<Pair<String, String>>()
    @Volatile private var response = """{"code":"0","data":{"transactionStatus":"SUCCESS"}}"""
    private val callback = object : PaymentCallback {
        override fun onSuccess(result: PaymentResult) { results.add(result) }
        override fun onFailure(code: String, message: String) { failures.add(code to message) }
    }

    @Before fun startLocalServer() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setBody(response)
        }
        server.start()
        configure("SN1")
    }

    private fun configure(sn: String) {
        service.initialize("test", server.url("/").toString().trimEnd('/'), "app", "merchant", sn)
    }

    @After fun stopLocalServer() {
        service.shutdown()
        server.shutdown()
    }

    private fun nextRequest() = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS))
    private fun nextBody(endpoint: String) = nextRequest().let {
        assertEquals("/v1/semi-integration/transaction/$endpoint", it.path)
        json.readTree(it.body.readUtf8())
    }

    @Test fun saleAlwaysCallsSaleAndMergesTheFlagIntoTheTipConfig() {
        for (enabled in listOf(true, false)) {
            service.setAllowTipAdjustment(enabled)
            service.executeSale("order", UUID.randomUUID().toString(), BigDecimal.ONE, "USD", "sale",
                tipConfig = if (enabled) null else TipConfig(useHostConfig = true), callback = callback)
            val body = nextBody("sale")
            assertEquals(enabled, body.at("/tipConfig/allowTipAdjustment").booleanValue())
            assertTrue(body.at("/tipConfig/allowTipAdjustment").isBoolean)
            if (!enabled) assertTrue(body.at("/tipConfig/useHostConfig").booleanValue())
        }
    }

    @Test fun saleCarriesSurchargeConfigWithTheSdkWireShape() {
        service.setSurchargeConfig(com.sunmi.tapro.taplink.sdk.model.common.SurchargeConfig(false, BigDecimal("3.5")))
        service.executeSale("order", UUID.randomUUID().toString(), BigDecimal.ONE, "USD", "sale", callback = callback)
        val own = nextBody("sale").at("/surchargeConfig")
        assertEquals(false, own.at("/useHostConfig").booleanValue())
        assertEquals("3.5", own.at("/surchargeRate").textValue())
        service.setSurchargeConfig(com.sunmi.tapro.taplink.sdk.model.common.SurchargeConfig(true, BigDecimal("9")))
        service.executeSale("order", UUID.randomUUID().toString(), BigDecimal.ONE, "USD", "sale", callback = callback)
        val host = nextBody("sale").at("/surchargeConfig")
        assertTrue(host.at("/useHostConfig").booleanValue())
        assertTrue(host.at("/surchargeRate").isMissingNode)
        service.setSurchargeConfig(null)
        service.executeSale("order", UUID.randomUUID().toString(), BigDecimal.ONE, "USD", "sale", callback = callback)
        assertTrue(nextBody("sale").at("/surchargeConfig").isMissingNode)
    }

    @Test fun followUpsIncludeSnExactlyWhenPushedIncludingBothRefundForms() {
        for (push in listOf(false, true)) {
            service.setPushToTerminal(push)
            val operations = listOf<Pair<String, () -> Unit>>(
                "incremental-auth" to { service.executeIncrementalAuth("order", "inc", "tx", BigDecimal.ONE, "USD", "", callback = callback) },
                "post-auth" to { service.executePostAuth("order", "post", "tx", BigDecimal.ONE, "USD", "", callback = callback) },
                "void" to { service.executeVoid("order", "void", "tx", "", "", null, callback) },
                "refund" to { service.executeRefund("order", "ref", "tx", "", BigDecimal.ONE, "USD", "", null, callback = callback) },
                "refund" to { service.executeRefund("order", "ref2", "", "", BigDecimal.ONE, "USD", "", null, callback = callback) }
            )
            for ((path, send) in operations) {
                send()
                val body = nextBody(path)
                assertEquals(push, body["pushToTerminal"].booleanValue())
                assertEquals(if (push) "SN1" else null, body["terminalSn"]?.textValue())
            }
        }
        configure("")
        service.executeVoid("order", "void", "tx", "", "", null, callback)
        assertEquals("CLOUD_CONFIG_ERROR", failures.poll(5, TimeUnit.SECONDS)?.first)
        assertEquals(10, server.requestCount)
    }

    @Test fun tipAdjustSubmitsWithFlagOffAndExposesServerSuccessOrRejection() {
        configure("")
        service.setAllowTipAdjustment(false)
        response = """{"code":"0","data":{"originalTransactionId":"tx","tipAmount":100}}"""
        service.executeTipAdjust("order", "tip", "tx", "req", BigDecimal.ONE, "", callback)
        val body = nextBody("tip-adjust")
        assertFalse(body.has("terminalSn"))
        assertFalse(body.has("pushToTerminal"))
        assertEquals("tx", body["originalTransactionId"].asText())
        assertTrue(results.poll(5, TimeUnit.SECONDS)!!.isSuccess())

        response = """{"code":"C16","msg":"Tip adjustment disabled for original sale"}"""
        service.executeTipAdjust("order", "tip2", "", "req", BigDecimal.ONE, "", callback)
        assertEquals("req", nextBody("tip-adjust")["originalTransactionRequestId"].asText())
        assertEquals("C16" to "Tip adjustment disabled for original sale", failures.poll(5, TimeUnit.SECONDS))
    }

    @Test fun listKeepsOffsetsRepeatedTypesAndOpaqueCursorIntact() = runBlocking {
        val cursor = "+/a=b&c%"
        val request = CloudQueryRequest(startTime = "2026-09-01T00:00:00+08:00",
            endTime = "2026-09-08T00:00:00+08:00", status = "SUCCESS", transactionTypes = "SALE, REFUND")
        response = """{"code":"0","data":{"records":[{"transactionId":"tx"}],"nextToken":"+ /"}}"""
        val first = service.queryList(request, null)
        assertEquals("+ /", first.nextToken)
        assertEquals("tx", json.readTree(first.records.single())["transactionId"].asText())
        assertFalse(nextRequest().requestUrl!!.encodedQuery!!.contains("nextToken"))
        service.queryList(request, cursor)
        val uri = nextRequest().requestUrl!!
        assertEquals("/v1/transaction/list", uri.encodedPath)
        val params = uri.encodedQuery!!.split('&').map { URLDecoder.decode(it, "UTF-8") }
        assertTrue(params.containsAll(listOf("txnTypeArray=SALE", "txnTypeArray=REFUND", "nextToken=$cursor",
            "startTime=2026-09-01T00:00:00+08:00", "txnStatus=SUCCESS", "size=100")))
    }

    @Test fun transactionModesAndQueryBoundsUseOnlyApplicableFilters() {
        fun params(r: CloudQueryRequest) = r.parameters(json.createObjectNode().put("appId", "app").put("merchantId", "merchant"), null)
        val batch = CloudQueryRequest(byBatch = true, batchNo = "1", startTime = "previous", size = "200")
        assertFalse(params(batch.copy(size = "")).has("size"))
        assertFalse(params(batch).has("startTime"))
        assertEquals("1", params(batch)["batchNo"].asText())
        val first = "2026-09-01T00:00:00Z"
        listOf(batch.copy(size = "201"), batch.copy(batchNo = ""),
            batch.copy(byBatch = false, startTime = first, endTime = ""),
            batch.copy(byBatch = false, startTime = first, endTime = "2026-09-08T00:00:01Z"),
            batch.copy(type = CloudQueryType.PENDING_BATCHES),
            batch.copy(type = CloudQueryType.CLOSED_BATCHES, terminalSn = "SN1", startTime = first, endTime = "2026-10-02T00:00:00Z")
        ).forEach { assertThrows(IllegalArgumentException::class.java) { params(it) } }
    }

    @Test fun transactionListsQueryAllMerchantTerminalsForBothModesAndPages() = runBlocking {
        response = """{"code":"0","data":{"records":[{"transactionId":"tx1","terminalSn":"SN1"},{"transactionId":"tx2","terminalSn":"SN2"}],"nextToken":"next-page"}}"""
        val dateRequest = CloudQueryRequest(startTime = "2026-09-01T00:00:00Z",
            endTime = "2026-09-02T00:00:00Z", terminalSn = "SN1")
        for (request in listOf(dateRequest, dateRequest.copy(byBatch = true, batchNo = "1"))) {
            var nextToken: String? = null
            repeat(2) {
                val page = service.queryList(request, nextToken)
                val recorded = nextRequest()
                val uri = recorded.requestUrl!!
                assertEquals("GET", recorded.method)
                assertEquals("/v1/transaction/list", uri.encodedPath)
                assertFalse(uri.queryParameterNames.contains("terminalSn"))
                assertEquals("app", uri.queryParameter("appId"))
                assertEquals("merchant", uri.queryParameter("merchantId"))
                assertEquals(nextToken, uri.queryParameter("nextToken"))
                if (request.byBatch) {
                    assertEquals("1", uri.queryParameter("batchNo"))
                    assertNull(uri.queryParameter("startTime"))
                } else {
                    assertEquals(request.startTime, uri.queryParameter("startTime"))
                    assertEquals(request.endTime, uri.queryParameter("endTime"))
                    assertNull(uri.queryParameter("batchNo"))
                }
                assertEquals(listOf("SN1", "SN2"), page.records.map { json.readTree(it)["terminalSn"].asText() })
                nextToken = page.nextToken
            }
        }
    }

    @Test fun transactionListsIncludeSelectedTerminalForBothModesAndPages() = runBlocking {
        response = """{"code":"0","data":{"records":[],"nextToken":"next-page"}}"""
        val dateRequest = CloudQueryRequest(startTime = "2026-09-01T00:00:00Z",
            endTime = "2026-09-02T00:00:00Z", terminalSn = " SN2 ", filterByTerminal = true)
        for (request in listOf(dateRequest, dateRequest.copy(byBatch = true, batchNo = "1"))) {
            for (token in listOf(null, "next-page")) {
                service.queryList(request, token)
                val uri = nextRequest().requestUrl!!
                assertEquals("SN2", uri.queryParameter("terminalSn"))
                assertEquals("merchant", uri.queryParameter("merchantId"))
                assertEquals(token, uri.queryParameter("nextToken"))
                assertEquals(if (request.byBatch) "1" else null, uri.queryParameter("batchNo"))
                assertEquals(if (request.byBatch) null else request.startTime, uri.queryParameter("startTime"))
            }
            service.queryList(request.copy(filterByTerminal = false), null)
            assertFalse(nextRequest().requestUrl!!.queryParameterNames.contains("terminalSn"))
        }
    }

    @Test fun terminalFilteredTransactionsRejectBlankSnBeforeDispatch() = runBlocking {
        response = """{"code":"0","data":{"records":[]}}"""
        for (sn in listOf("", "   ")) {
            for (byBatch in listOf(false, true)) {
                val request = CloudQueryRequest(startTime = "2026-09-01T00:00:00Z",
                    endTime = "2026-09-02T00:00:00Z", byBatch = byBatch, batchNo = "1",
                    terminalSn = sn, filterByTerminal = true)
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { service.queryList(request, null) }
                }
                service.queryList(request.copy(filterByTerminal = false), null)
                assertFalse(nextRequest().requestUrl!!.queryParameterNames.contains("terminalSn"))
            }
        }
        assertEquals(4, server.requestCount)
    }

    @Test fun bothBatchListsRetainEveryReturnedCountAmountAndCurrency() = runBlocking {
        val stats = """{"saleCount":0,"saleAmount":0,"postAuthCount":1,"postAuthAmount":510,"forceAuthCount":1,"forceAuthAmount":30,"refundCount":2,"refundAmount":700,"voidCount":1,"voidAmount":10,"priceCurrency":"USD"}"""
        for ((type, key) in listOf(CloudQueryType.PENDING_BATCHES to "batchList", CloudQueryType.CLOSED_BATCHES to "batchCloseList")) {
            response = """{"code":"0","data":{"$key":[$stats]}}"""
            val page = service.queryList(CloudQueryRequest(type = type, terminalSn = "SN1"), null)
            assertEquals(json.readTree(stats), json.readTree(page.records.single()))
            val request = nextRequest().requestUrl!!
            assertEquals(type.path, request.encodedPath)
            assertTrue(request.query!!.contains("terminalSn=SN1"))
        }
    }

    @Test fun originalCloudOrderUsesItsOwnTerminalForFollowUpWithoutChangingCheckout() {
        service.forTerminal("ORIGINAL-SN").executeVoid("order", "void-scoped", "tx", "", "", null, callback)
        val body = nextBody("void")
        assertEquals("ORIGINAL-SN", body["terminalSn"].asText())
        assertEquals("SN1", service.getConnectedDeviceId())
        assertTrue(results.poll(5, TimeUnit.SECONDS)!!.isSuccess())
    }

    @Test fun terminalProfileUsesMerchantCredentialsAndCanPageWithoutATerminalSn() = runBlocking {
        val url = server.url("/").toString().trimEnd('/')
        response = """{"code":"0","data":{"records":[{"terminalId":"T1","sn":"SN1","vendor":"SUNMI","model":"P3","createTime":"2026-09-04","tidList":[{"channelCode":"TSYS","channelName":"TSYS","tid":"123"}]}],"nextToken":"p+/="}}"""
        val page = queryMerchantTerminalProfiles("profile-key", url, "other-app", "other-merchant", null)
        val request = nextRequest()
        val uri = request.requestUrl!!
        assertEquals("GET", request.method)
        assertEquals("/v2/merchant/terminals/query", uri.encodedPath)
        assertEquals("Bearer profile-key", request.getHeader("Authorization"))
        assertEquals(setOf("appId", "merchantId", "size"), uri.queryParameterNames)
        assertEquals("other-app", uri.queryParameter("appId"))
        assertEquals("other-merchant", uri.queryParameter("merchantId"))
        assertEquals("100", uri.queryParameter("size"))
        val terminal = page.records.single()
        assertEquals("SN1", terminal.sn)
        assertEquals("T1", terminal.terminalId)
        assertEquals("P3", terminal.model)
        assertEquals("123", terminal.tidList.single().tid)

        response = """{"code":"0","data":{"records":[]}}"""
        val last = queryMerchantTerminalProfiles("profile-key", url, "other-app", "other-merchant", page.nextToken)
        val next = nextRequest().requestUrl!!
        assertEquals("p+/=", next.queryParameter("nextToken"))
        assertNull(last.nextToken)
        assertTrue(last.records.isEmpty())
    }

    @Test fun terminalV2KeepsPerProcessorTidsAndEndsOnAnEmptyCursor() = runBlocking {
        response = """{"code":"0","data":{"records":[{"sn":"SN1","tidList":[{"channelCode":"TSYS","tid":"123"}]}],"nextToken":""}}"""
        val page = service.queryList(CloudQueryRequest(type = CloudQueryType.MERCHANT_TERMINALS), null)
        val uri = nextRequest().requestUrl!!
        assertEquals("/v2/merchant/terminals/query", uri.encodedPath)
        assertFalse(uri.query!!.contains("terminalSn"))
        assertEquals("123", json.readTree(page.records.single()).at("/tidList/0/tid").asText())
        assertNull(page.nextToken)
    }
}
