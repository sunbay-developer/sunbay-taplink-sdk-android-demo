package com.sunmi.tapro.taplink.demo.ui.screens.detail.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunmi.tapro.taplink.demo.model.Transaction

/**
 * Card Info Section Component - Toast POS style
 * 
 * Displays card information in receipt-like format with collapsible functionality
 * Compact layout with clear visual hierarchy
 * Does not render if cardInfo is null
 */
@Composable
fun CardInfoSection(
    transaction: Transaction,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardInfo = transaction.cardInfo ?: return
    val summary = listOf(
        "Card Number" to cardInfo.maskedPan,
        "Card Brand" to cardInfo.paymentMethodId
    )
    val details = listOf(
        "Card Network Type" to cardInfo.cardNetworkType,
        "Cardholder" to cardInfo.cardholderName,
        "Expiry" to cardInfo.expiryDate,
        "Entry Mode" to cardInfo.entryMode,
        "Auth Method" to cardInfo.authenticationMethod,
        "Issuer" to cardInfo.issuerBank
    )
    val hasDetails = details.any { !it.second.isNullOrBlank() }
    if (!hasDetails && summary.all { it.second.isNullOrBlank() }) return

    Card(
        modifier = modifier.fillMaxWidth().then(
            if (hasDetails) Modifier.clickable(onClick = onToggleExpanded) else Modifier
        ),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Card details",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasDetails) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            summary.forEach { (label, value) ->
                if (!value.isNullOrBlank()) CardDetailRow(label = label, value = value)
            }
            if (hasDetails) {
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically(animationSpec = tween(200)),
                    exit = shrinkVertically(animationSpec = tween(200))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        details.forEach { (label, value) ->
                            if (!value.isNullOrBlank()) CardDetailRow(label = label, value = value.trim())
                        }
                    }
                }
            }
        }
    }
}

/**
 * Card Detail Row Component - Toast POS style
 * 
 * Compact label-value pair with receipt-like styling
 */
@Composable
private fun CardDetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth()
    ) {
        // Label - left aligned, lighter
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        
        // Value - right aligned, darker
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.6f)
        )
    }
}
