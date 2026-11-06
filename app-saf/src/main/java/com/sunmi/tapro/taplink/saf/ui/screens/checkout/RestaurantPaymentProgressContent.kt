package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.components.PaymentProgressPresentation
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount

@Composable
fun RestaurantPaymentProgressContent(
    progress: RestaurantPaymentProgress,
    connected: Boolean,
    onCancel: () -> Unit,
    onQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cancelling = progress.abortState != AbortState.IDLE
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        PaymentProgressPresentation(
            formattedAmount = RestaurantAmount.formatCents(progress.amountCents),
            amountLabel = if (progress.amountIncludesTip) "Payment amount" else "Total before tip",
            referenceOrderId = progress.referenceOrderId,
            stage = progress.stage,
            connected = connected,
            cancelling = cancelling,
            notice = progress.notice,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalDivider()
            if (!cancelling || !progress.canQueryResult) OutlinedButton(
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                onClick = onCancel,
                enabled = connected && progress.canAbort,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(if (cancelling) "Cancellation requested" else "Cancel payment") }
            if (progress.canQueryResult) {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    onClick = onQuery, enabled = !progress.isQuerying && connected,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (progress.isQuerying) "Checking result…" else "Check transaction result")
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Card / portrait", widthDp = 360, heightDp = 640)
@androidx.compose.ui.tooling.preview.Preview(name = "Card / landscape", widthDp = 800, heightDp = 480)
@Composable
private fun PaymentProgressPreview() {
    com.sunmi.tapro.taplink.saf.ui.theme.SafDemoTheme {
        Surface {
            RestaurantPaymentProgressContent(
                progress = RestaurantPaymentProgress("preview-request", "ORDER 1042", 2495, "preview-terminal")
                    .onProgress("WAITING_CARD"),
                connected = true, onCancel = {}, onQuery = {},
            )
        }
    }
}
