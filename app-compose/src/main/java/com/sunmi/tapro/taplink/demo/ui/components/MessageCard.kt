package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.MessageType
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick

/**
 * MessageCard - POS-style notification banner for displaying messages,
 * errors, warnings, and success notifications.
 *
 * Design features:
 * - Type-specific status icon
 * - Compact layout with clear visual hierarchy
 * - Action buttons aligned to the right
 * - Elevated card with rounded corners
 * - Responsive width (max 560dp for landscape)
 *
 * @param message The message to display
 * @param onDismiss Callback when the dismiss button is clicked
 * @param onAction Callback when an action button is clicked
 * @param modifier Optional modifier for the card
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageCard(
    message: Message,
    onDismiss: () -> Unit,
    onAction: (MessageAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val typeConfig = getMessageTypeConfig(message.type)
    val dialogSurface = if (isSystemInDarkTheme()) Color(0xFF202124) else Color.White

    Card(
        modifier = modifier
            .widthIn(min = 300.dp, max = 560.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = dialogSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = typeConfig.icon,
                    contentDescription = message.type.name,
                    tint = typeConfig.accentColor
                )
                Text(
                    text = message.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (MessageAction.DISMISS !in message.actions) {
                    IconButton(onClick = rememberDebouncedClick(onClick = onDismiss)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss")
                    }
                }
            }
            if (message.content.isNotBlank() && message.content != message.title) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                )
            }
            if (message.actions.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    message.actions.forEach { action ->
                        MessageActionButton(
                            action = action,
                            typeConfig = typeConfig,
                            onDismiss = onDismiss,
                            onAction = onAction
                        )
                    }
                }
            }
        }
    }
}

/**
 * Renders a single action button for the MessageCard.
 */
@Composable
private fun MessageActionButton(
    action: MessageAction,
    typeConfig: MessageTypeConfig,
    onDismiss: () -> Unit,
    onAction: (MessageAction) -> Unit
) {
    when (action) {
        MessageAction.DISMISS -> {
            TextButton(
                onClick = rememberDebouncedClick(onClick = onDismiss),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    "Dismiss",
                    style = MaterialTheme.typography.labelLarge,
                    color = typeConfig.accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        MessageAction.RETRY -> {
            Button(
                onClick = rememberDebouncedClick { onAction(action) },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = typeConfig.accentColor
                )
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Retry", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        MessageAction.SETTINGS -> {
            OutlinedButton(
                onClick = rememberDebouncedClick { onAction(action) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Settings", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        MessageAction.DETAILS -> {
            OutlinedButton(
                onClick = rememberDebouncedClick { onAction(action) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        MessageAction.CANCEL -> {
            OutlinedButton(
                onClick = rememberDebouncedClick { onAction(action) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        MessageAction.CONTACT_SUPPORT -> {
            OutlinedButton(
                onClick = rememberDebouncedClick { onAction(action) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Support", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Configuration holder for message type visual properties.
 */
private data class MessageTypeConfig(
    val icon: ImageVector,
    val accentColor: Color
)

/**
 * Returns visual configuration for a given MessageType.
 */
@Composable
private fun getMessageTypeConfig(type: MessageType): MessageTypeConfig {
    return when (type) {
        MessageType.SUCCESS -> MessageTypeConfig(
            icon = Icons.Default.CheckCircle,
            accentColor = MaterialTheme.colorScheme.tertiary
        )
        MessageType.ERROR -> MessageTypeConfig(
            icon = Icons.Default.Error,
            accentColor = MaterialTheme.colorScheme.error
        )
        MessageType.WARNING -> MessageTypeConfig(
            icon = Icons.Default.Warning,
            accentColor = if (isSystemInDarkTheme()) Color(0xFFFFB74D) else Color(0xFFE65100)
        )
        MessageType.INFO -> MessageTypeConfig(
            icon = Icons.Default.Info,
            accentColor = MaterialTheme.colorScheme.primary
        )
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun MessageCardSuccessPreview() {
    TaplinkTheme {
        MessageCard(
            message = Message(
                type = MessageType.SUCCESS,
                title = "Connection Successful",
                content = "Successfully connected to payment terminal\nDevice: SUNMI-P2\nVersion: 1.2.3",
                actions = listOf(MessageAction.DISMISS)
            ),
            onDismiss = {},
            onAction = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun MessageCardErrorPreview() {
    TaplinkTheme {
        MessageCard(
            message = Message(
                type = MessageType.ERROR,
                title = "Connection Failed",
                content = "Failed to connect to payment terminal. Please check your configuration.",
                actions = listOf(MessageAction.RETRY, MessageAction.SETTINGS, MessageAction.DISMISS)
            ),
            onDismiss = {},
            onAction = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun MessageCardQuerySuccessPreview() {
    TaplinkTheme {
        MessageCard(
            message = Message(
                type = MessageType.SUCCESS,
                title = "Query Successful",
                content = "Transaction found: TXN123456\nStatus: SUCCESS",
                actions = listOf(MessageAction.DISMISS)
            ),
            onDismiss = {},
            onAction = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun MessageCardWarningPreview() {
    TaplinkTheme {
        MessageCard(
            message = Message(
                type = MessageType.WARNING,
                title = "Connection Timeout",
                content = "Connection attempt timed out. Please check your configuration and try again.",
                actions = listOf(MessageAction.DISMISS)
            ),
            onDismiss = {},
            onAction = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun MessageCardInfoPreview() {
    TaplinkTheme {
        MessageCard(
            message = Message(
                type = MessageType.INFO,
                title = "Processing Payment",
                content = "Please wait while we process your payment.",
                actions = listOf(MessageAction.CANCEL)
            ),
            onDismiss = {},
            onAction = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
