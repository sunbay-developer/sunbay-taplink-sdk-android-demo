package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceDecision
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceInfo
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.SafAmountFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Human-readable short chip label for [SafModeOption] on transaction initiation screens.
 */
fun SafModeOption.shortLabel(): String = when (this) {
    SafModeOption.DEFAULT -> "DEFAULT"
    SafModeOption.ONLINE_ONLY -> "ONLINE ONLY"
    SafModeOption.OFFLINE_ONLY -> "OFFLINE ONLY"
}

/**
 * Compact display label for buttons and segmented controls.
 */
fun SafModeOption.displayLabel(): String = when (this) {
    SafModeOption.DEFAULT -> "Default"
    SafModeOption.ONLINE_ONLY -> "Online Only"
    SafModeOption.OFFLINE_ONLY -> "Offline Only"
}

/**
 * Concise summary of the selected [SafModeOption] behavior.
 */
fun SafModeOption.summaryLabel(): String = when (this) {
    SafModeOption.DEFAULT -> "Online, then confirm"
    SafModeOption.ONLINE_ONLY -> "Online only"
    SafModeOption.OFFLINE_ONLY -> "Offline only"
}

/**
 * Selector providing the three Store-and-Forward (SAF) configurations
 * ([SafModeOption.DEFAULT], [SafModeOption.ONLINE_ONLY], [SafModeOption.OFFLINE_ONLY])
 * on the main checkout screen when SAF is enabled.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafModeSelector(
    selectedMode: SafModeOption,
    onSelectMode: (SafModeOption) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val fontScale = LocalDensity.current.fontScale
    Surface(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val useSingleRow = maxWidth >= 280.dp && fontScale <= 1.2f
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SAF Mode",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = selectedMode.summaryLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.brandEmphasis,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (useSingleRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SafModeOption.entries.forEach { mode ->
                            SafOptionSegmentButton(
                                mode = mode,
                                isSelected = selectedMode == mode,
                                enabled = enabled,
                                onClick = { onSelectMode(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SafModeOption.entries.forEach { mode ->
                            val isSelected = selectedMode == mode
                            FilterChip(
                                selected = isSelected,
                                onClick = rememberDebouncedClick { onSelectMode(mode) },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp),
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = {
                                    Text(
                                        text = mode.displayLabel(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = enabled,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary,
                                    selectedBorderWidth = 1.5.dp,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafOptionSegmentButton(
    mode: SafModeOption,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = rememberDebouncedClick(onClick = onClick),
        enabled = enabled,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(
            text = mode.displayLabel(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Compact inline dropdown button for selecting [SafModeOption] in the Settle top toolbar,
 * matching the visual style and height of the payment method selector button.
 */
@Composable
fun SafModeCompactDropdown(
    selectedMode: SafModeOption,
    onSelectMode: (SafModeOption) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text(
                text = "SAF: ${selectedMode.displayLabel()}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select SAF mode",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            SafModeOption.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = mode.shortLabel(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = mode.summaryLabel(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSelectMode(mode)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * Shared coordinator for SAF offline-acceptance confirmation prompts across
 * MainScreen and TransactionProgressScreen.
 */
object OfflineAcceptancePrompts {
    data class Prompt(
        val info: OfflineAcceptanceInfo,
        val decision: OfflineAcceptanceDecision,
    )

    private val _prompt = MutableStateFlow<Prompt?>(null)
    val prompt: StateFlow<Prompt?> = _prompt.asStateFlow()

    fun show(info: OfflineAcceptanceInfo, decision: OfflineAcceptanceDecision) {
        _prompt.value = Prompt(info, decision)
    }

    fun answer(accept: Boolean) {
        val current = _prompt.value ?: return
        _prompt.value = null
        if (accept) current.decision.accept() else current.decision.reject()
    }

    fun resolve(transactionRequestId: String? = null) {
        val current = _prompt.value ?: return
        if (transactionRequestId == null || current.info.transactionRequestId == transactionRequestId) {
            _prompt.value = null
        }
    }
}

@Composable
fun OfflineAcceptanceDialog(
    info: OfflineAcceptanceInfo,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = "Accept offline payment?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Store-and-Forward (SAF) allows the terminal to store this eligible " +
                        "payment for later submission when online authorization is unavailable."
                )
                Text("Reference: ${info.referenceOrderId}")
                Text("Transaction request ID: ${info.transactionRequestId}")
                Text(
                    "Amount: ${SafAmountFormatter.centsToUsdCurrency(info.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text("Decision time: ${info.timeoutSeconds} seconds remaining")
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Important risk notice",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Accepting stores the transaction as pending; it is not " +
                                "issuer authorization or a guarantee of payment. The issuer " +
                                "may decline it after upload, and the merchant bears the " +
                                "associated risk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    onClick = rememberDebouncedClick(onClick = onDecline),
                ) {
                    Text("Decline")
                }
                Button(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    onClick = rememberDebouncedClick(onClick = onAccept),
                ) {
                    Text(
                        text = "Accept Offline",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        },
    )
}
