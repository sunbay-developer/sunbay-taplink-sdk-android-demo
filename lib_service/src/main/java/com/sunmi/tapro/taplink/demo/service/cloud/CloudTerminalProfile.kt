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
            val sn = row.path("terminalSn").takeIf { !it.isMissingNode && !it.isNull }?.asText()?.takeIf { it.isNotBlank() }
                ?: row.path("sn").takeIf { !it.isMissingNode && !it.isNull }?.asText()?.takeIf { it.isNotBlank() }
            check(!sn.isNullOrBlank()) { "Terminal record is missing its serial number." }
            CloudTerminalProfile(
                sn = sn,
                terminalId = row.path("terminalId").takeIf { !it.isMissingNode && !it.isNull }?.asText(),
                vendor = row.path("vendor").takeIf { !it.isMissingNode && !it.isNull }?.asText(),
                model = row.path("model").takeIf { !it.isMissingNode && !it.isNull }?.asText(),
                createTime = row.path("createTime").takeIf { !it.isMissingNode && !it.isNull }?.asText(),
                tidList = row.path("tidList").map { tid ->
                    TerminalTid(tid.path("channelCode").asText(""), tid.path("channelName").asText(""), tid.path("tid").asText(""))
                }
            )
        }
    }
}
