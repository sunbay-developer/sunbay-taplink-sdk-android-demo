package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.service.SurchargeRemovalInfo
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.util.AmountFormatter
import kotlinx.coroutines.delay

/**
 * POS side of the Debit surcharge removal prompt (`PaymentCallback.onSurchargeRemovalRequired`).
 * The terminal shows the same prompt; whichever answer arrives first is applied, and no answer
 * within the window cancels the sale. The dialog closes when Tapro reports the applied answer.
 */
@Composable
fun SurchargeRemovalDialog(
    info: SurchargeRemovalInfo,
    onRemoveSurcharge: () -> Unit,
    onCancelSale: () -> Unit
) {
    var remaining by remember(info.transactionRequestId) { mutableIntStateOf(info.timeoutSeconds) }
    LaunchedEffect(info.transactionRequestId) {
        while (remaining > 0) {
            delay(1_000)
            remaining -= 1
        }
    }
    PosDialog(
        // An answer is required here or on the terminal; outside taps do not dismiss.
        onDismissRequest = {},
        title = "Remove Debit surcharge?",
        icon = Icons.Default.CreditCard,
        confirmText = "Remove",
        onConfirm = onRemoveSurcharge,
        dismissText = "Cancel",
        onDismiss = onCancelSale
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountRow("Surcharge", AmountFormatter.format(info.surchargeAmount))
            AmountRow("Total with surcharge", AmountFormatter.format(info.totalAmount))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AmountRow("Total after removal", AmountFormatter.format(info.totalAmountWithoutSurcharge), emphasized = true)
            Text(
                text = "Cancel ends the sale. Answer here or on the terminal · ${remaining}s",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


@Composable
private fun AmountRow(label: String, value: String, emphasized: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = value,
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SurchargeRemovalDialogPreview() {
    TaplinkTheme {
        SurchargeRemovalDialog(
            info = SurchargeRemovalInfo(
                transactionRequestId = "TXN1",
                referenceOrderId = "ORDER1",
                surchargeAmount = java.math.BigDecimal("0.30"),
                totalAmount = java.math.BigDecimal("10.30"),
                totalAmountWithoutSurcharge = java.math.BigDecimal("10.00"),
                timeoutSeconds = 60
            ),
            onRemoveSurcharge = {},
            onCancelSale = {}
        )
    }
}
