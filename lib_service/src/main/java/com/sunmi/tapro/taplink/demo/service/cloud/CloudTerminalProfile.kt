package com.sunmi.tapro.taplink.demo.service.cloud

import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.sunmi.tapro.taplink.demo.service.TerminalTid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CloudTerminalProfile(
    val sn: String,
    val terminalId: String?,
    val vendor: String?,
    val model: String?,
    val createTime: String?,
    val tidList: List<TerminalTid>
)

/** Discovery uses the selected merchant credentials, even before a payment terminal is configured. */
suspend fun queryMerchantTerminalProfiles(
    apiKey: String,
    baseUrl: String,
    appId: String,
    merchantId: String,
    nextToken: String?
): CloudQueryPage<CloudTerminalProfile> = withContext(Dispatchers.IO) {
    val type = CloudQueryType.MERCHANT_TERMINALS
    val merchant = JsonNodeFactory.instance.objectNode().put("appId", appId.trim()).put("merchantId", merchantId.trim())
    val params = CloudQueryRequest(type = type).parameters(merchant, nextToken)
    CloudHttpClient(apiKey.trim(), baseUrl.trim().trimEnd('/')).use { client ->
        type.readPage(client.get(type.path, params)) { row ->
            val sn = row.path("sn").textValue()
            check(!sn.isNullOrBlank()) { "Terminal record is missing its serial number." }
            CloudTerminalProfile(
                sn = sn,
                terminalId = row.path("terminalId").textValue(),
                vendor = row.path("vendor").textValue(),
                model = row.path("model").textValue(),
                createTime = row.path("createTime").textValue(),
                tidList = row.path("tidList").map { tid ->
                    TerminalTid(tid.path("channelCode").asText(""), tid.path("channelName").asText(""), tid.path("tid").asText(""))
                }
            )
        }
    }
}
