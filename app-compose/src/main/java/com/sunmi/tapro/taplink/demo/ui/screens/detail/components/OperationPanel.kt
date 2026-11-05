package com.sunmi.tapro.taplink.demo.ui.screens.detail.components

import android.annotation.SuppressLint
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick

/**
 * Operation Panel - Order-detail style
 *
 * Shows a single "More actions" entry; refund/void/tip/query are in a dialog
 * so the main screen stays receipt-focused like a real ordering app.
 */
@Composable
fun OperationPanel(
    availableOperations: List<TransactionType>,
    isQuerying: Boolean,
    isEnabled: Boolean,
    showQueryButton: Boolean = true,
    labelOverrides: Map<TransactionType, String> = emptyMap(),
    onPerformOperation: (TransactionType) -> Unit,
    onQueryClick: () -> Unit,
    terminalSelector: @Composable () -> Unit,
    showSafActions: Boolean = false,
    isSafOperationInProgress: Boolean = false,
    onUploadSaf: () -> Unit = {},
    onVoidSaf: () -> Unit = {},
    @SuppressLint("ModifierParameter") modifier: Modifier = Modifier
) {
    var showActionsDialog by remember { mutableStateOf(false) }

    // Calculate total available actions
    val totalActions = availableOperations.size +
        (if (showQueryButton) 1 else 0) +
        (if (showSafActions) 2 else 0)

    // If only one action available, show it directly
    val showDirectButton = totalActions == 1

    Column(modifier = modifier.fillMaxWidth()) {
        terminalSelector()
        if (showDirectButton) {
            if (availableOperations.size == 1) {
                OutlinedButton(
                    onClick = rememberDebouncedClick { onPerformOperation(availableOperations[0]) },
                    enabled = isEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(labelOverrides[availableOperations[0]] ?: availableOperations[0].displayName())
                }
            } else if (showQueryButton) {
                OutlinedButton(
                    onClick = rememberDebouncedClick(onClick = onQueryClick),
                    enabled = isEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isQuerying) "Querying…" else "Query")
                }
            }
        } else {
            OutlinedButton(
                onClick = { showActionsDialog = true },
                enabled = isEnabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.MoreHoriz, contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("More actions")
            }
        }
    }

    // POS-style operations dialog
    if (showActionsDialog && !showDirectButton) {
        val dialogSurface = if (isSystemInDarkTheme()) Color(0xFF202124) else Color.White
        Dialog(
            onDismissRequest = { showActionsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(0.92f),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = dialogSurface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Operations",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSystemInDarkTheme()) Color(0xFFF1F3F4) else Color(0xFF202124)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    availableOperations.forEach { operationType ->
                        val label = labelOverrides[operationType] ?: operationType.displayName()
                        OperationActionRow(
                            label = label,
                            onClick = rememberDebouncedClick {
                                showActionsDialog = false
                                onPerformOperation(operationType)
                            }
                        )
                    }
                    if (showQueryButton) {
                        OperationActionRow(
                            label = if (isQuerying) "Querying…" else "Query",
                            enabled = isEnabled,
                            onClick = rememberDebouncedClick {
                                showActionsDialog = false
                                onQueryClick()
                            }
                        )
                    }
                    if (showSafActions) {
                        OperationActionRow(
                            label = if (isSafOperationInProgress) {
                                "Processing SAF transaction…"
                            } else {
                                "Upload SAF transaction"
                            },
                            enabled = isEnabled && !isSafOperationInProgress,
                            onClick = rememberDebouncedClick {
                                showActionsDialog = false
                                onUploadSaf()
                            }
                        )
                        OperationActionRow(
                            label = "Void pending SAF transaction",
                            enabled = isEnabled && !isSafOperationInProgress,
                            onClick = rememberDebouncedClick {
                                showActionsDialog = false
                                onVoidSaf()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showActionsDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Close", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/**
 * Single action row inside the operations dialog
 */
@Composable
private fun OperationActionRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.38f

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent
    ) {
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
        )
    }
}
