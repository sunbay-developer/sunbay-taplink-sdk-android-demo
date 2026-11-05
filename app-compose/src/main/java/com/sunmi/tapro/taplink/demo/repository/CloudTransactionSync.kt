package com.sunmi.tapro.taplink.demo.repository

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.util.StdDateFormat
import com.sunmi.tapro.taplink.demo.model.CardInfo
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.service.cloud.CloudOrderSummary
import java.math.BigDecimal

/** Merge a page atomically. Missing fields retain local data and repeated pages are idempotent. */
internal fun mergeCloudTransactions(
    local: List<Transaction>,
    records: List<CloudOrderSummary>,
    appId: String,
    merchantId: String
): List<Transaction> {
    val merged = local.toMutableList()
    for (record in records) {
        val index = merged.indexOfFirst { transaction ->
            transaction.transactionId == record.transactionId ||
                (!record.requestId.isNullOrBlank() && transaction.transactionRequestId == record.requestId)
        }
        val existing = merged.getOrNull(index)
        // Discovery can also return terminal-originated transactions already recorded through the SDK.
        if (existing?.connectionMode != null && existing.connectionMode != ConnectionMode.CLOUD) continue
        if (existing?.cloudAppId != null && existing.cloudAppId != appId) continue
        if (existing?.cloudMerchantId != null && existing.cloudMerchantId != merchantId) continue
        require(existing?.transactionId == null || existing.transactionId == record.transactionId) {
            "The request ID belongs to a different local transaction."
        }

        val row = record.details
        val amounts = row.path("amount")
        val type = record.type?.let {
            when (it) {
                "INCREMENTAL_AUTH" -> TransactionType.INCREMENT_AUTH
                "FORCE_AUTH" -> TransactionType.FORCED_AUTH
                else -> TransactionType.valueOf(it)
            }
        } ?: existing?.type
        val status = record.status?.let {
            when (it) {
                "S" -> TransactionStatus.SUCCESS
                "F", "C", "CANCELLED", "CANCELED" -> TransactionStatus.FAILED
                "P", "I" -> TransactionStatus.PROCESSING
                else -> TransactionStatus.valueOf(it)
            }
        } ?: existing?.status
        val currency = record.currency ?: existing?.currency
        val amount = amounts.money("orderAmount") ?: existing?.amount ?: record.amount?.movePointLeft(2)
        val timestamp = record.createTime?.let { StdDateFormat().withLenient(false).parse(it)?.time }
            ?: existing?.timestamp
        require(type != null && status != null && currency != null && amount != null && timestamp != null) {
            "Transaction ${record.transactionId} is missing required transaction details."
        }
        val transaction = existing ?: Transaction(
            transactionRequestId = record.requestId?.takeIf(String::isNotBlank) ?: "cloud:${record.transactionId}",
            type = type, amount = amount, currency = currency, status = status, timestamp = timestamp,
            connectionMode = ConnectionMode.CLOUD
        )
        val card = transaction.cardInfo
        val cardInfo = if (row.text("maskedPan") != null || card != null) CardInfo(
            row.text("maskedPan") ?: card?.maskedPan,
            row.text("cardNetworkType") ?: card?.cardNetworkType,
            row.text("paymentMethodId") ?: card?.paymentMethodId,
            row.text("subPaymentMethodId") ?: card?.subPaymentMethodId,
            row.text("entryMode") ?: card?.entryMode,
            row.text("authenticationMethod") ?: card?.authenticationMethod,
            card?.cardholderName, card?.expiryDate, card?.issuerBank, card?.cardBrand
        ) else null
        val updated = transaction.copy(
            transactionId = record.transactionId,
            terminalSn = record.terminalSn ?: transaction.terminalSn,
            referenceOrderId = transaction.referenceOrderId ?: record.orderId,
            type = type, status = status, currency = currency, amount = amount, timestamp = timestamp,
            totalAmount = record.amount?.movePointLeft(2) ?: transaction.totalAmount,
            tipAmount = amounts.money("tipAmount") ?: transaction.tipAmount,
            taxAmount = amounts.money("taxAmount") ?: transaction.taxAmount,
            surchargeAmount = amounts.money("surchargeAmount") ?: transaction.surchargeAmount,
            cashbackAmount = amounts.money("cashbackAmount") ?: transaction.cashbackAmount,
            completeTime = row.text("completeTime") ?: transaction.completeTime,
            authCode = row.text("authCode") ?: transaction.authCode,
            errorCode = row.text("transactionResultCode") ?: transaction.errorCode,
            errorMessage = row.text("transactionResultMsg") ?: transaction.errorMessage,
            relatedTransactionStatus = row.text("relatedTransactionStatus") ?: transaction.relatedTransactionStatus,
            transactionBatchStatus = row.text("transactionBatchStatus") ?: transaction.transactionBatchStatus,
            batchNo = row.text("batchNo")?.toIntOrNull() ?: transaction.batchNo,
            cloudBatchNumber = row.text("batchNo") ?: transaction.cloudBatchNumber,
            description = row.text("description") ?: transaction.description,
            attach = row.text("attach") ?: transaction.attach,
            cardInfo = cardInfo,
            cloudAppId = appId, cloudMerchantId = merchantId
        )
        if (index < 0) merged.add(updated) else merged[index] = updated
    }
    return merged.sortedByDescending { it.timestamp }
}

private fun JsonNode.text(field: String): String? = get(field)?.takeUnless { it.isNull }?.asText()

// Repository amounts use the existing UI representation. HTTP amounts remain integral minor units.
private fun JsonNode.money(field: String): BigDecimal? =
    get(field)?.takeIf { it.isIntegralNumber }?.decimalValue()?.movePointLeft(2)
