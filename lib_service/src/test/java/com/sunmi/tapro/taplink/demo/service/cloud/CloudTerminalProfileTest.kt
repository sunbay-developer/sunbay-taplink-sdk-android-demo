package com.sunmi.tapro.taplink.demo.service.cloud

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class CloudTerminalProfileTest {
    private val server = MockWebServer()
    @Volatile private var responseBody: String = ""

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse().setBody(responseBody)
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun queryMerchantTerminalProfilesParsesTerminalSnSuccessfully() = runBlocking {
        responseBody = """
            {
                "code": "0",
                "msg": "Success",
                "data": {
                    "records": [
                        {
                            "terminalId": "T1264013001",
                            "terminalSn": "P312E46510219",
                            "vendor": "SUNMI",
                            "model": "P3H",
                            "createTime": "2026-09-28T01:35Z",
                            "tidList": [
                                {
                                    "channelCode": "C12609",
                                    "channelName": "Fiserv-Nashville",
                                    "tid": "4934660"
                                }
                            ]
                        }
                    ]
                },
                "traceId": "7526282d17fad42fb0ac75c0a1c1aac4"
            }
        """.trimIndent()

        val page = queryMerchantTerminalProfiles(
            apiKey = "testApiKey",
            baseUrl = server.url("/").toString().trimEnd('/'),
            appId = "app123",
            merchantId = "M123",
            nextToken = null
        )

        assertNotNull(page)
        assertEquals(1, page.records.size)
        val terminal = page.records[0]
        assertEquals("P312E46510219", terminal.sn)
        assertEquals("T1264013001", terminal.terminalId)
        assertEquals("SUNMI", terminal.vendor)
        assertEquals("P3H", terminal.model)
        assertEquals("2026-09-28T01:35Z", terminal.createTime)
        assertEquals(1, terminal.tidList.size)
        assertEquals("C12609", terminal.tidList[0].channelCode)
        assertEquals("Fiserv-Nashville", terminal.tidList[0].channelName)
        assertEquals("4934660", terminal.tidList[0].tid)
    }

    @Test
    fun queryMerchantTerminalProfilesFallsBackToSnIfTerminalSnIsMissing() = runBlocking {
        responseBody = """
            {
                "code": "0",
                "msg": "Success",
                "data": {
                    "records": [
                        {
                            "sn": "LEGACY_SN_123",
                            "terminalId": "T999",
                            "vendor": "SUNMI",
                            "model": "V2s"
                        }
                    ]
                }
            }
        """.trimIndent()

        val page = queryMerchantTerminalProfiles(
            apiKey = "testApiKey",
            baseUrl = server.url("/").toString().trimEnd('/'),
            appId = "app123",
            merchantId = "M123",
            nextToken = null
        )

        assertEquals(1, page.records.size)
        assertEquals("LEGACY_SN_123", page.records[0].sn)
    }
}
