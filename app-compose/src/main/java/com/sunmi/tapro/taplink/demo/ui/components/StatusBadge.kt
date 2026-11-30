package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunmi.tapro.taplink.demo.model.TransactionStatus

/**
 * Badge size enum for StatusBadge component
 */
enum class BadgeSize(
    val height: Int,
    val fontSize: Int,
    val iconSize: Int,
    val horizontalPadding: Int,
    val verticalPadding: Int
) {
    Small(24, 12, 14, 10, 4),
    Medium(32, 14, 16, 12, 6),
    Large(40, 16, 18, 14, 8)
}

/**
 * Status badge component for displaying transaction status
 * 
 * @param status Transaction status to display
 * @param modifier Modifier for customization
 * @param size Badge size (Small, Medium, or Large)
 * @param voided Show "Voided" instead of [status]
 */
@Composable
fun StatusBadge(
    status: TransactionStatus,
    modifier: Modifier = Modifier,
    size: BadgeSize = BadgeSize.Medium,
    voided: Boolean = false
) {
    val warning = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFEFC078) else Color(0xFF805008)
    val success = MaterialTheme.colorScheme.tertiary
    val failure = MaterialTheme.colorScheme.error
    val (backgroundColor, textColor, icon, text) = if (voided) StatusConfig(
        backgroundColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f),
        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Icons.Default.Close,
        text = "Voided"
    ) else when (status) {
        TransactionStatus.LOCALLY_ACCEPTED -> StatusConfig(
            backgroundColor = warning.copy(alpha = 0.12f),
            textColor = warning,
            icon = Icons.Default.Refresh,
            text = "Accepted offline"
        )
        TransactionStatus.SUCCESS -> StatusConfig(
            backgroundColor = success.copy(alpha = 0.12f),
            textColor = success,
            icon = Icons.Default.CheckCircle,
            text = "Success"
        )
        TransactionStatus.FAILED -> StatusConfig(
            backgroundColor = failure.copy(alpha = 0.12f),
            textColor = failure,
            icon = Icons.Default.Close,
            text = "Failed"
        )
        TransactionStatus.PENDING -> StatusConfig(
            backgroundColor = warning.copy(alpha = 0.12f),
            textColor = warning,
            icon = Icons.Default.Refresh,
            text = "Pending"
        )
        TransactionStatus.PROCESSING -> StatusConfig(
            backgroundColor = warning.copy(alpha = 0.12f),
            textColor = warning,
            icon = Icons.Default.Refresh,
            text = "Processing"
        )
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = textColor.copy(alpha = 0.08f),
        contentColor = textColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = size.horizontalPadding.dp,
                vertical = size.verticalPadding.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(size.iconSize.dp)
            )
            Text(
                text = text,
                color = textColor,
                fontSize = size.fontSize.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Internal data class for status configuration
 */
private data class StatusConfig(
    val backgroundColor: Color,
    val textColor: Color,
    val icon: ImageVector,
    val text: String
)
