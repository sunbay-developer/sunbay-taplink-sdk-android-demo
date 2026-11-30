package com.sunmi.tapro.taplink.demo.ui.components

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunmi.tapro.taplink.demo.model.OrderGroup
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * OrderCard - POS receipt-style list item
 *
 * Single compact row: Order # | type • time | amount | status, with optional expand for multiple transactions.
 */
@Composable
fun OrderCard(
    orderGroup: OrderGroup,
    onTransactionClick: (String) -> Unit,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier,
    selectedTransactionId: String? = null,
) {
    var isExpanded by rememberSaveable(orderGroup.orderId) { mutableStateOf(false) }
    val status = orderGroup.getOrderStatus()

    val onCardClick = {
        if (orderGroup.transactions.size == 1) {
            onTransactionClick(orderGroup.primaryTransaction.transactionRequestId)
        } else {
            isExpanded = !isExpanded
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics { selected = isSelected }
            .clickable(onClick = rememberDebouncedClick(onClick = onCardClick)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(durationMillis = 200))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "#${orderGroup.getOrderNumber()}" +
                        if (orderGroup.transactions.size > 1) " (${orderGroup.transactions.size})" else "",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSelected) Icon(Icons.Default.Check, "Selected", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.brandEmphasis)
                if (orderGroup.transactions.size > 1) {
                    Icon(
                        if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse transactions" else "Expand transactions",
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AmountText(orderGroup.totalAmount, style = AmountStyle.Medium,
                    currency = orderGroup.primaryTransaction.currency,
                    color = if (isSelected) MaterialTheme.colorScheme.brandEmphasis else MaterialTheme.colorScheme.onSurface)
                StatusBadge(status = status, size = BadgeSize.Small, voided = orderGroup.isVoided())
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = buildString {
                    append(orderGroup.primaryTransaction.getDisplayName())
                    append(" · ")
                    append(orderGroup.transactions.map { it.connectionMode?.displayName() ?: "Unknown" }
                        .distinct().joinToString(" / "))
                    append(" · ${formatTime(orderGroup.latestTimestamp)}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val safInfo = buildList {
                orderGroup.primaryTransaction.safStatus?.let { add("SAF ${it.name}") }
                if (orderGroup.primaryTransaction.offlineApproved) add("Offline approved")
            }
            if (safInfo.isNotEmpty()) {
                Text(safInfo.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Expanded transactions list
            AnimatedVisibility(
                visible = isExpanded && orderGroup.transactions.size > 1,
                enter = expandVertically(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 200))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))

                    // List all transactions
                    orderGroup.transactions.forEachIndexed { index, transaction ->
                        TransactionRow(
                            transaction = transaction,
                            isSelected = transaction.transactionRequestId == selectedTransactionId,
                            onClick = rememberDebouncedClick { onTransactionClick(transaction.transactionRequestId) }
                        )
                        
                        if (index < orderGroup.transactions.size - 1) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Transaction row within an order card
 */
@Composable
private fun TransactionRow(
    transaction: Transaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { selected = isSelected }
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Transaction type and time
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = buildString {
                    append(transaction.getDisplayName())
                    transaction.safStatus?.let { append(" · SAF ${it.name}") }
                    if (transaction.offlineApproved) append(" · Offline approved")
                },
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${transaction.connectionMode?.displayName() ?: "Unknown"} · ${formatTime(transaction.timestamp)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AmountText(transaction.getDisplayAmount(), currency = transaction.currency,
                style = AmountStyle.Medium, color = MaterialTheme.colorScheme.onSurface)
            StatusBadge(status = transaction.status, size = BadgeSize.Small, voided = transaction.isVoided())
        }
    }
}

/**
 * Format timestamp to time only (HH:mm)
 */
private fun formatTime(timestamp: Long): String {
    val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    return dateFormat.format(Date(timestamp))
}
