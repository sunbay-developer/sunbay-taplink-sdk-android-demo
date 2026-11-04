package com.sunmi.tapro.taplink.saf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.MessageType
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick

/**
 * POS-style notification banner for the SAF demo (self-contained copy).
 */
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
        colors = CardDefaults.cardColors(containerColor = dialogSurface)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .matchParentSize()
                    .background(
                        typeConfig.accentColor,
                        RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 5.dp)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(typeConfig.iconBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = typeConfig.icon,
                            contentDescription = message.type.name,
                            tint = typeConfig.accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = message.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = rememberDebouncedClick(onClick = onDismiss),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (message.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 12,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 48.dp)
                    )
                }

                if (message.actions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        message.actions.forEach { action ->
                            MessageActionButton(action, typeConfig, onDismiss, onAction)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageActionButton(
    action: MessageAction,
    typeConfig: MessageTypeConfig,
    onDismiss: () -> Unit,
    onAction: (MessageAction) -> Unit
) {
    when (action) {
        MessageAction.DISMISS -> TextButton(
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
        MessageAction.RETRY -> Button(
            onClick = rememberDebouncedClick { onAction(action) },
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = typeConfig.accentColor)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Retry", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
        MessageAction.SETTINGS, MessageAction.DETAILS,
        MessageAction.CANCEL, MessageAction.CONTACT_SUPPORT -> OutlinedButton(
            onClick = rememberDebouncedClick { onAction(action) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                action.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class MessageTypeConfig(
    val icon: ImageVector,
    val accentColor: Color,
    val iconBackground: Color
)

@Composable
private fun getMessageTypeConfig(type: MessageType): MessageTypeConfig = when (type) {
    MessageType.SUCCESS -> MessageTypeConfig(
        Icons.Default.CheckCircle,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.tertiaryContainer
    )
    MessageType.ERROR -> MessageTypeConfig(
        Icons.Default.Error,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.errorContainer
    )
    MessageType.WARNING -> MessageTypeConfig(
        Icons.Default.Warning,
        if (isSystemInDarkTheme()) Color(0xFFFFB74D) else Color(0xFFE65100),
        if (isSystemInDarkTheme()) Color(0xFF3A3A3A) else Color(0xFFF1F3F4)
    )
    MessageType.INFO -> MessageTypeConfig(
        Icons.Default.Info,
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.primaryContainer
    )
}
