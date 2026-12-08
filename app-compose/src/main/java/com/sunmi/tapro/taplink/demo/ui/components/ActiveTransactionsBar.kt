package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.service.ActiveTransactionBannerItem
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.demo.util.AmountFormatter

/**
 * Persistent top bar showing in-progress and recently completed parallel transactions.
 *
 * Allows users to monitor background transactions across terminals and tap any item
 * to return to its TransactionProgressScreen.
 */
@Composable
fun ActiveTransactionsBar(
    items: List<ActiveTransactionBannerItem>,
    currentProgressTransactionId: String?,
    onTransactionClick: (String) -> Unit,
    onDismissCompleted: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleItems = items.filter { it.transactionRequestId != currentProgressTransactionId }

    AnimatedVisibility(
        visible = visibleItems.isNotEmpty(),
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.brandSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "Active (${visibleItems.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(
                            items = visibleItems,
                            key = { it.transactionRequestId }
                        ) { item ->
                            ActiveTransactionChip(
                                item = item,
                                onClick = { onTransactionClick(item.transactionRequestId) },
                                onDismiss = { onDismissCompleted(item.transactionRequestId) }
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun ActiveTransactionChip(
    item: ActiveTransactionBannerItem,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val txn = item.transaction
    val isInProgress = item.isInProgress
    val isSuccess = txn.status == TransactionStatus.SUCCESS ||
        txn.status == TransactionStatus.LOCALLY_ACCEPTED
    val colors = MaterialTheme.colorScheme

    val borderColor = when {
        isInProgress -> colors.primary.copy(alpha = 0.45f)
        isSuccess -> colors.tertiary.copy(alpha = 0.55f)
        else -> colors.error.copy(alpha = 0.55f)
    }

    val containerColor = when {
        isInProgress -> colors.surface
        isSuccess -> colors.tertiary.copy(alpha = 0.08f)
        else -> colors.error.copy(alpha = 0.08f)
    }

    val terminalLabel = txn.terminalSn?.takeIf { it.isNotBlank() } ?: "Terminal"
    val amountLabel = AmountFormatter.format(txn.getDisplayAmount())
    val statusText = when {
        txn.status == TransactionStatus.SUCCESS -> "Approved"
        txn.status == TransactionStatus.FAILED -> txn.errorMessage?.takeIf { it.isNotBlank() } ?: "Failed"
        item.isMinimizedDraft -> "Ready to pay"
        !txn.progressMessage.isNullOrBlank() -> txn.progressMessage
        txn.status == TransactionStatus.PROCESSING -> "Processing..."
        else -> "In progress..."
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .widthIn(min = 160.dp, max = 250.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                isInProgress -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary
                    )
                }
                isSuccess -> {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Success",
                        tint = colors.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Filled.Error,
                        contentDescription = "Failed",
                        tint = colors.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$terminalLabel · $amountLabel",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isSuccess -> colors.tertiary
                        !isInProgress -> colors.error
                        else -> colors.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isInProgress) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onDismiss)
                )
            }
        }
    }
}
