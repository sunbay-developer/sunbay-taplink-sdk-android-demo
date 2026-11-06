package com.sunmi.tapro.taplink.demo.ui.components

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Scrollable progress body. Each caller keeps its own fixed actions and cancellation rules. */
@Composable
fun PaymentProgressPresentation(
    formattedAmount: String,
    stage: PaymentStage,
    modifier: Modifier = Modifier,
    amountLabel: String = "Payment amount",
    referenceOrderId: String? = null,
    connected: Boolean = true,
    cancelling: Boolean = false,
    instructionOverride: String? = null,
    notice: String? = null,
) {
    val displayedStage = if (connected) stage else PaymentStage.RECONNECTING
    val title = if (cancelling) "Cancelling payment" else displayedStage.title
    val instruction = when {
        cancelling -> "Waiting for confirmation from the terminal."
        !connected -> displayedStage.instruction
        else -> instructionOverride?.takeIf { it.isNotBlank() } ?: stage.instruction
    }
    val icon = if (cancelling) Icons.Default.Sync else when (displayedStage) {
        PaymentStage.CARD, PaymentStage.READING, PaymentStage.REMOVE_CARD -> Icons.Default.CreditCard
        PaymentStage.PIN, PaymentStage.MANUAL -> Icons.Default.Dialpad
        PaymentStage.SIGNATURE -> Icons.Default.Draw
        PaymentStage.PRINTING -> Icons.AutoMirrored.Filled.ReceiptLong
        else -> Icons.Default.Sync
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val compact = maxHeight < 340.dp && LocalDensity.current.fontScale <= 1.3f
        val gap = if (compact) 10.dp else 16.dp
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            if (compact) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(amountLabel, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formattedAmount, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.brandEmphasis)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(amountLabel, style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formattedAmount, style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.brandEmphasis)
                    referenceOrderId?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
            val symbol: @Composable () -> Unit = {
                Box(Modifier.size(if (compact) 64.dp else 104.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(if (compact) 32.dp else 48.dp),
                        tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
            val guidance: @Composable () -> Unit = {
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold, textAlign = if (compact) TextAlign.Start else TextAlign.Center)
                    Text(instruction, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        textAlign = if (compact) TextAlign.Start else TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    symbol()
                    Box(Modifier.weight(1f)) { guidance() }
                }
            } else {
                symbol()
                guidance()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(if (connected) "Payment in progress" else "Restoring connection",
                    style = MaterialTheme.typography.labelLarge)
            }
            notice?.let {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                    Text(it, Modifier.padding(16.dp), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
