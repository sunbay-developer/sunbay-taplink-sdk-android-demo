package com.sunmi.tapro.taplink.demo.service

import com.sunmi.tapro.taplink.sdk.config.ConnectionConfig
import com.sunmi.tapro.taplink.sdk.enums.ConnectionMode
import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import com.sunmi.tapro.taplink.sdk.model.common.AmountInfo
import com.sunmi.tapro.taplink.sdk.model.request.transaction.SaleRequest
import java.math.BigDecimal

internal object SdkTerminalRequests {
    fun connection(host: String, port: Int): ConnectionConfig =
        ConnectionConfig().setConnectionMode(ConnectionMode.LAN).setHost(host).setPort(port)

    fun sale(sn: String?, id: String, cents: Long, currency: String, receipt: PrintReceipt): SaleRequest =
        SaleRequest.builder().setTerminalSn(sn).setTransactionRequestId(id).setReferenceOrderId(id)
            .setAmount(AmountInfo(orderAmount = BigDecimal.valueOf(cents), pricingCurrency = currency))
            .setDescription("Multi-terminal Demo test").setPrintReceipt(receipt).build()
}
