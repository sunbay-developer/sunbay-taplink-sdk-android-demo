package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    val title = when {
        cancelling -> "Cancelling payment"
        !connected -> PaymentStage.RECONNECTING.title
        else -> progress.stage.title
    }
    val instruction = when {
        cancelling -> "Waiting for confirmation from the terminal."
        !connected -> PaymentStage.RECONNECTING.instruction
        else -> progress.stage.instruction
    }
    val icon = when (progress.stage) {
        PaymentStage.CARD, PaymentStage.READING, PaymentStage.REMOVE_CARD -> Icons.Default.CreditCard
        PaymentStage.PIN, PaymentStage.MANUAL -> Icons.Default.Dialpad
        PaymentStage.SIGNATURE -> Icons.Default.Draw
        PaymentStage.PRINTING -> Icons.AutoMirrored.Filled.ReceiptLong
        else -> Icons.Default.Sync
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(if (progress.amountIncludesTip) "PAYMENT AMOUNT" else "TOTAL BEFORE TIP", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(RestaurantAmount.formatCents(progress.amountCents),
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(progress.referenceOrderId, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.size(104.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center)
                Text(instruction, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(if (connected) "Payment in progress" else "Restoring connection",
                    style = MaterialTheme.typography.labelLarge)
            }
            progress.notice?.let { notice ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium) {
                    Text(notice, Modifier.padding(16.dp), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            OutlinedButton(
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                onClick = onCancel,
                enabled = connected && progress.canAbort,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(if (cancelling) "Cancellation requested" else "Cancel payment") }
            if (!progress.canAbort && !cancelling) {
                Text("Follow the terminal instructions while this step completes.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (progress.canQueryResult) {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = onQuery, enabled = !progress.isQuerying && connected,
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
