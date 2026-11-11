package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick

/**
 * PosDialog - Unified dialog base component for POS-style dialogs.
 *
 * Provides consistent styling across all dialogs:
 * - Rounded card container with elevation
 * - Optional icon header with colored circle background
 * - Title and optional subtitle
 * - Scrollable content area
 * - Action buttons row (confirm + optional dismiss)
 * - Landscape/portrait adaptive width
 *
 * @param onDismissRequest Callback when dialog is dismissed
 * @param title Dialog title text
 * @param subtitle Optional subtitle / description text
 * @param icon Optional header icon
 * @param iconTint Icon tint color (defaults to primary)
 * @param iconBackgroundColor Icon circle background color
 * @param confirmText Confirm button text
 * @param onConfirm Confirm button callback
 * @param confirmEnabled Whether confirm button is enabled
 * @param confirmColors Optional button colors for confirm
 * @param dismissText Optional dismiss button text (null hides dismiss button)
 * @param onDismiss Optional dismiss button callback
 * @param confirmLoading Show loading indicator on confirm button
 * @param content Composable content between subtitle and buttons
 */
@Composable
fun PosDialog(
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBackgroundColor: Color = MaterialTheme.colorScheme.primaryContainer,
    confirmText: String = "Confirm",
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmColors: ButtonColors? = null,
    dismissText: String? = "Cancel",
    onDismiss: (() -> Unit)? = null,
    confirmLoading: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val dialogSurface = if (isSystemInDarkTheme()) Color(0xFF202124) else Color.White
    val dialogText = if (isSystemInDarkTheme()) Color(0xFFF1F3F4) else Color(0xFF202124)
    val dialogSecondaryText = if (isSystemInDarkTheme()) Color(0xFFDADCE0) else Color(0xFF4A4A4A)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = dialogSurface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Keep the actions reachable on short landscape screens and with the keyboard open.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(iconBackgroundColor)
                                    .padding(6.dp)
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = dialogText
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = dialogSecondaryText
                        )
                    }
                    if (content != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        content()
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (dismissText != null) {
                        OutlinedButton(
                            onClick = rememberDebouncedClick(onClick = onDismiss ?: onDismissRequest),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = DialogButtonPadding
                        ) {
                            Text(
                                text = dismissText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSystemInDarkTheme()) Color(0xFFFFB74D) else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Button(
                        onClick = rememberDebouncedClick(onClick = onConfirm),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        enabled = confirmEnabled && !confirmLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = confirmColors ?: ButtonDefaults.buttonColors(),
                        contentPadding = DialogButtonPadding
                    ) {
                        if (confirmLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = confirmText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** Narrow two-button rows keep whole words at large font scales; buttons grow in height instead. */
private val DialogButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
