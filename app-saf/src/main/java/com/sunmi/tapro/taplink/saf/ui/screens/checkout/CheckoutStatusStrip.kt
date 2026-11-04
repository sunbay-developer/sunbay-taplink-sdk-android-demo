package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode

@Composable
fun CheckoutStatusStrip(
    connectionState: ConnectionState,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatusItem(
            icon = if (connectionState is ConnectionState.Connected) {
                Icons.Default.Link
            } else {
                Icons.Default.LinkOff
            },
            text = when (connectionState) {
                is ConnectionState.Connected -> "Connected"
                is ConnectionState.Connecting -> "Connecting"
                is ConnectionState.Error -> "Connection error"
                ConnectionState.Disconnected -> "Disconnected"
            },
            color = if (connectionState is ConnectionState.Connected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
        )
    }
}

@Composable
fun SafStatusIcon(
    saleMode: RestaurantSaleMode,
    terminalOfflineModeEnabled: Boolean?,
    modifier: Modifier = Modifier,
) {
    val statusColor = when {
        saleMode == RestaurantSaleMode.OFFLINE_ONLY &&
            terminalOfflineModeEnabled == false -> MaterialTheme.colorScheme.error
        terminalOfflineModeEnabled == true -> MaterialTheme.colorScheme.primary
        terminalOfflineModeEnabled == false -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.outline
    }
    val status = when (terminalOfflineModeEnabled) {
        true -> "enabled"
        false -> "disabled"
        null -> "unknown"
    }
    Box(modifier = modifier.size(24.dp)) {
        Icon(
            imageVector = Icons.Default.CloudQueue,
            contentDescription = "SAF $status, ${saleMode.displayName}",
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp),
            tint = statusColor,
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 1.dp, y = (-1).dp)
                .size(7.dp)
                .background(statusColor, CircleShape),
        )
    }
}

@Composable
private fun StatusItem(
    icon: ImageVector,
    text: String,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = text,
            modifier = Modifier.size(14.dp),
            tint = color,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}
