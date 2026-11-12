package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import java.math.BigDecimal

/**
 * QueryResultDialog
 *
 * Full-detail modal dialog displaying all available fields returned from a transaction query.
 */
@Composable
fun QueryResultDialog(
    result: PaymentResult,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when {
        result.isSuccess() -> Color(0xFF2E7D32)
        result.isProcessing() -> Color(0xFFED6C02)
        else -> Color(0xFFD32F2F)
    }

    val statusIcon = when {
        result.isSuccess() -> Icons.Default.CheckCircle
        result.isProcessing() -> Icons.Default.Info
        else -> Icons.Default.Error
    }

    val statusTitle = when {
        result.isSuccess() -> "Transaction Found (Approved)"
        result.isProcessing() -> "Transaction Processing"
        else -> "Transaction Failed / Declined"
    }

    PosDialog(
        onDismissRequest = onDismiss,
        title = "Transaction Details",
        subtitle = "Full query record from terminal / cloud",
        icon = Icons.Default.Receipt,
        confirmText = "Close",
        dismissText = null,
        onConfirm = onDismiss,
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.1f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.transactionStatus ?: statusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    val resultMessage = result.transactionResultMsg ?: result.message
                    if (resultMessage.isNotBlank()) {
                        Text(
                            text = resultMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 1: Identifiers
            DetailSection(title = "Identifiers") {
                DetailRow("Transaction ID", result.transactionId)
                DetailRow("Request ID", result.transactionRequestId)
                DetailRow("Reference Order ID", result.referenceOrderId)
                DetailRow("Trace ID", result.traceId)
                DetailRow("Original Tx ID", result.originalTransactionId)
                DetailRow("Original Request ID", result.originalTransactionRequestId)
            }

            // Section 2: Amounts
            val currency = result.amount?.priceCurrency ?: "USD"
            val hasAmounts = result.amount != null || result.tipAmount != null || result.totalAuthorizedAmount != null
            if (hasAmounts) {
                DetailSection(title = "Amounts") {
                    val total = result.amount?.transAmount ?: result.amount?.orderAmount
                    total?.let { DetailRow("Total Amount", "$currency ${formatAmount(it)}") }
                    result.amount?.orderAmount?.let { DetailRow("Order Amount", "$currency ${formatAmount(it)}") }
                    val tip = result.tipAmount ?: result.amount?.tipAmount
                    tip?.let { DetailRow("Tip Amount", "$currency ${formatAmount(it)}") }
                    result.amount?.taxAmount?.let { DetailRow("Tax Amount", "$currency ${formatAmount(it)}") }
                    result.amount?.serviceFee?.let { DetailRow("Service Fee", "$currency ${formatAmount(it)}") }
                    result.amount?.cashbackAmount?.let { DetailRow("Cashback", "$currency ${formatAmount(it)}") }
                    result.totalAuthorizedAmount?.let { DetailRow("Total Authorized", "$currency ${formatAmount(it)}") }
                }
            }

            // Section 3: Payment & Card
            val hasCardOrType = result.transactionType != null || result.cardInfo != null || result.authCode != null
            if (hasCardOrType) {
                DetailSection(title = "Payment & Card") {
                    DetailRow("Transaction Type", result.transactionType)
                    DetailRow("Auth Code", result.authCode)
                    result.cardInfo?.let { card ->
                        DetailRow("Card Number", card.maskedPan)
                        DetailRow("Network / Brand", card.cardNetworkType)
                        DetailRow("Cardholder Name", card.cardholderName)
                        DetailRow("Entry Mode", card.entryMode)
                        DetailRow("Expiry Date", card.expiryDate)
                        DetailRow("Payment Method ID", card.paymentMethodId)
                        DetailRow("Sub Payment Method", card.subPaymentMethodId)
                        DetailRow("Auth Method", card.authenticationMethod)
                    }
                }
            }

            // Section 4: Batch & Settlement
            val hasBatchInfo = result.batchNo != null || result.voucherNo != null ||
                result.stan != null || result.rrn != null || result.transactionBatchStatus != null
            if (hasBatchInfo) {
                DetailSection(title = "Batch & Settlement") {
                    DetailRow("Batch No", result.batchNo?.toString())
                    DetailRow("Voucher No", result.voucherNo)
                    DetailRow("STAN", result.stan)
                    DetailRow("RRN", result.rrn)
                    DetailRow("Batch Status", result.transactionBatchStatus)
                    DetailRow("Related Status", result.relatedTransactionStatus)
                    DetailRow("Merchant Refund No", result.merchantRefundNo)
                }
            }

            // Section 5: Store-and-Forward (SAF) & Timestamps
            DetailSection(title = "Audit & Timestamps") {
                DetailRow("Create Time", result.createTime)
                DetailRow("Complete Time", result.completeTime)
                if (result.offlineApproved) {
                    DetailRow("Offline Approved", "Yes")
                }
                result.safStatus?.let { DetailRow("SAF Status", it.name) }
                DetailRow("SAF Detail", result.safDetail)
            }

            // Section 6: Additional Info
            val hasAdditional = !result.description.isNullOrBlank() || !result.attach.isNullOrBlank() ||
                result.transactionResultCode != null
            if (hasAdditional) {
                DetailSection(title = "Additional Info") {
                    DetailRow("Result Code", result.transactionResultCode ?: result.code)
                    DetailRow("Result Message", result.transactionResultMsg ?: result.message)
                    DetailRow("Description", result.description)
                    DetailRow("Attach", result.attach)
                }
            }
            
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            thickness = 1.dp
        )
        content()
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String?
) {
    if (value.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}

private fun formatAmount(amount: BigDecimal): String {
    return amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
}
