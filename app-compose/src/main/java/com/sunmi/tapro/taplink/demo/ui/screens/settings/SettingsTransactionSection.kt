package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.components.PosDialog
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.TipConfigPreferences

// ─── Helper functions ──────────────────────────────────────────────────────────

internal fun getPrintReceiptLabel(option: PrintReceipt): String = when (option) {
    PrintReceipt.NONE -> "None"
    PrintReceipt.MERCHANT -> "Merchant Copy"
    PrintReceipt.CUSTOMER -> "Customer Copy"
    PrintReceipt.BOTH -> "Both Copies"
}

internal fun getSignatureModeLabel(option: SignatureMode): String = when (option) {
    SignatureMode.ON_SCREEN -> "On screen"
    SignatureMode.ON_RECEIPT -> "On receipt"
    SignatureMode.NONE -> "None"
}

internal fun getSignatureSkipOptionLabel(option: SignatureSkipOption): String = when (option) {
    SignatureSkipOption.TERMINAL_DEFAULT -> "Terminal default"
    SignatureSkipOption.ALLOW -> "Show Skip"
    SignatureSkipOption.REQUIRE_SIGNATURE -> "Hide Skip"
}

// ─── Section content composables ──────────────────────────────────────────────

@Composable
internal fun ParameterConfigurationSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    PrintingSectionContent(state = state, onIntent = onIntent)
    Spacer(modifier = Modifier.height(16.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(16.dp))
    SignatureSectionContent(state = state, onIntent = onIntent)
    Spacer(modifier = Modifier.height(16.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(16.dp))
    StaffInfoSectionContent(state = state, onIntent = onIntent)
}

@Composable
private fun StaffInfoSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Text("Sale staff IDs (optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedTextField(
        value = state.staffOperatorId,
        onValueChange = { onIntent(SettingsIntent.UpdateStaffOperatorId(it)) },
        label = { Text("Operator ID") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = MaterialTheme.shapes.medium
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = state.staffTipRecipientId,
        onValueChange = { onIntent(SettingsIntent.UpdateStaffTipRecipientId(it)) },
        label = { Text("Tip Recipient ID") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = MaterialTheme.shapes.medium
    )
}

@Composable
fun TaxConfigSectionContent(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    SettingsSwitchRow(
        label = "Apply tax to order subtotal",
        checked = state.taxConfigEnabled,
        onCheckedChange = { onIntent(SettingsIntent.UpdateTaxConfigEnabled(it)) }
    )

    AnimatedVisibility(
        visible = state.taxConfigEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = if (state.taxRate == 0) "" else state.taxRate.toString(),
                onValueChange = { text ->
                    val parsed = text.filter { it.isDigit() }.toIntOrNull() ?: 0
                    onIntent(SettingsIntent.UpdateTaxRate(parsed.coerceIn(0, 100)))
                },
                label = { Text("Tax rate (0–100)") },
                suffix = { Text("%") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.medium
            )
        }
    }
}

/**
 * Sale surcharge rate mode (`SurchargeConfig`). Tapro calculates the amount from the rate; the
 * terminal rate applies when "Use terminal surcharge rate" is on. Mutually exclusive with a surcharge
 * amount entered under Additional Amounts.
 */
@Composable
internal fun SurchargeConfigSectionContent(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val surcharge = state.surcharge
    val isCloud = state.selectedMode == com.sunmi.tapro.taplink.demo.model.ConnectionMode.CLOUD
    SettingsSwitchRow(
        label = "Send surcharge rate on Sale",
        description = "The terminal calculates the amount. Surcharge amount entry is disabled.",
        checked = surcharge.enabled,
        onCheckedChange = { onIntent(SettingsIntent.UpdateSurchargeEnabled(it)) }
    )
    AnimatedVisibility(
        visible = surcharge.enabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            SettingsSwitchRow(
                label = "Use terminal surcharge rate",
                checked = surcharge.useHostConfig,
                onCheckedChange = { onIntent(SettingsIntent.UpdateSurchargeUseHostConfig(it)) }
            )
            AnimatedVisibility(
                visible = !surcharge.useHostConfig,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val invalid = surcharge.parsedRate == null
                OutlinedTextField(
                    value = surcharge.rate,
                    onValueChange = { onIntent(SettingsIntent.UpdateSurchargeRate(it)) },
                    label = { Text("Surcharge rate") },
                    suffix = { Text("%") },
                    isError = invalid,
                    supportingText = {
                        Text(if (invalid) "Enter a rate greater than 0, e.g. 3.5" else "Base amount × rate, rounded down to the cent")
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MaterialTheme.shapes.medium
                )
            }
        }
    }
    if (!isCloud) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))
        SettingsSwitchRow(
            label = "Confirm Debit surcharge removal on this POS",
            description = "The terminal prompt stays open; the first answer applies. " +
                "No answer within 60 seconds cancels the sale.",
            checked = surcharge.posConfirmation,
            onCheckedChange = { onIntent(SettingsIntent.UpdateSurchargePosConfirmation(it)) }
        )
    }
}

/**
 * Printing section: receipt copies selection as an inline radio list.
 */
@Composable
private fun PrintingSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Text(
        text = "Receipt Copies",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(4.dp))
    PrintReceipt.values().forEach { option ->
        SettingsRadioRow(getPrintReceiptLabel(option), state.printReceipt == option) {
            onIntent(SettingsIntent.UpdatePrintReceipt(option))
        }
    }
}

@Composable
private fun SignatureSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    SettingsSwitchRow(
        label = "Configure signature on Sale and Auth",
        checked = state.signatureEnabled,
        onCheckedChange = { onIntent(SettingsIntent.UpdateSignatureEnabled(it)) }
    )
    AnimatedVisibility(
        visible = state.signatureEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            SettingsSwitchRow(
                label = "Override terminal signature settings",
                checked = !state.signatureUseHostConfig,
                onCheckedChange = { onIntent(SettingsIntent.UpdateSignatureUseHostConfig(!it)) }
            )
            AnimatedVisibility(
                visible = !state.signatureUseHostConfig,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    SignatureMode.values().forEach { option ->
                        SettingsRadioRow(getSignatureModeLabel(option), state.signatureMode == option) {
                            onIntent(SettingsIntent.UpdateSignatureMode(option))
                        }
                    }
                    AnimatedVisibility(visible = state.signatureMode != SignatureMode.NONE) {
                        Column {
                            SettingsSwitchRow(
                                label = "Require signature only above threshold",
                                checked = state.signatureThresholdEnabled,
                                onCheckedChange = { onIntent(SettingsIntent.UpdateSignatureThresholdEnabled(it)) }
                            )
                            AnimatedVisibility(visible = state.signatureThresholdEnabled) {
                                OutlinedTextField(
                                    value = state.signatureThreshold,
                                    onValueChange = { onIntent(SettingsIntent.UpdateSignatureThreshold(it)) },
                                    label = { Text("Final amount threshold (cents)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = MaterialTheme.shapes.medium
                                )
                            }
                        }
                    }
                }
            }
            SignatureSkipOptionContent(state = state, onIntent = onIntent)
        }
    }
}

/**
 * `SignatureConfig.allowSkip`: applies with terminal or overridden signature settings alike,
 * and only when Tapro shows its on-screen signature page.
 */
@Composable
private fun SignatureSkipOptionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Skip button on signature screen",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(4.dp))
    SignatureSkipOption.entries.forEach { option ->
        SettingsRadioRow(getSignatureSkipOptionLabel(option), state.signatureSkipOption == option) {
            onIntent(SettingsIntent.UpdateSignatureSkipOption(option))
        }
    }
    AnimatedVisibility(
        visible = state.signatureSkipOption == SignatureSkipOption.REQUIRE_SIGNATURE,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Text(
            text = "The cardholder must sign to continue. Requires Tapro 1.0.6 or later.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * Tip Configuration section: enable/disable tipConfig for SALE and POST_AUTH transactions.
 * Allows configuring on-screen tip, tip mode, tip with tax, and suggestion values.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TipConfigSectionContent(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit
) {
    val isCloud = state.selectedMode == com.sunmi.tapro.taplink.demo.model.ConnectionMode.CLOUD
    SettingsSwitchRow(
        label = "Allow tip adjustment on Sale",
        checked = if (isCloud) state.cloudAllowTipAdjustment else state.localAllowTipAdjustment,
        onCheckedChange = {
            onIntent(
                if (isCloud) SettingsIntent.UpdateCloudAllowTipAdjustment(it)
                else SettingsIntent.UpdateLocalAllowTipAdjustment(it)
            )
        }
    )
    SettingsSwitchRow(
        label = "Configure tips on Sale and Post-Auth",
        description = "Applies when the request omits tipAmount.",
        checked = state.tipConfigEnabled,
        onCheckedChange = { onIntent(SettingsIntent.UpdateTipConfigEnabled(it)) }
    )

    AnimatedVisibility(
        visible = state.tipConfigEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            Spacer(modifier = Modifier.height(12.dp))

            SettingsSwitchRow(
                label = "Use terminal tip settings",
                checked = state.tipUseHostConfig,
                onCheckedChange = { onIntent(SettingsIntent.UpdateTipUseHostConfig(it)) }
            )

            AnimatedVisibility(
                visible = !state.tipUseHostConfig,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))

                    // On-Screen Tip toggle
                    SettingsSwitchRow(
                        label = "Collect tip on screen",
                        description = "When off, enabled suggestions print on the receipt.",
                        checked = state.tipOnScreenTip,
                        onCheckedChange = { onIntent(SettingsIntent.UpdateTipOnScreenTip(it)) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    SettingsSwitchRow(
                        label = "Include tipMode in Cloud requests",
                        checked = state.tipIncludeModeField,
                        onCheckedChange = { onIntent(SettingsIntent.UpdateTipIncludeModeField(it)) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Tip Mode selection
                    Text(
                        text = "Tip Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TipConfigPreferences.TipMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.tipMode == mode,
                                onClick = rememberDebouncedClick { onIntent(SettingsIntent.UpdateTipMode(mode)) },
                                label = { Text(mode.name) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Tip With Tax toggle
                    SettingsSwitchRow(
                        label = "Include tax in tip calculation",
                        checked = state.tipWithTax,
                        onCheckedChange = { onIntent(SettingsIntent.UpdateTipWithTax(it)) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Suggestions section
                    SettingsSwitchRow(
                        label = "Suggest tip amounts",
                        checked = state.tipSuggestionsEnabled,
                        onCheckedChange = { onIntent(SettingsIntent.UpdateTipSuggestionsEnabled(it)) }
                    )

                    AnimatedVisibility(
                        visible = state.tipSuggestionsEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))

                            // Fee Mode selection
                            Text(
                                text = "Suggestion type",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TipConfigPreferences.FeeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = state.tipFeeMode == mode,
                                        onClick = rememberDebouncedClick { onIntent(SettingsIntent.UpdateTipFeeMode(mode)) },
                                        label = { Text(if (mode == TipConfigPreferences.FeeMode.RATE) "Percentage" else "Fixed amount") }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            val suffixText = if (state.tipFeeMode == TipConfigPreferences.FeeMode.RATE) "%" else "¢"
                            val values = listOf(state.tipSuggestionValue1, state.tipSuggestionValue2, state.tipSuggestionValue3)
                            val names = listOf(state.tipSuggestionName1, state.tipSuggestionName2, state.tipSuggestionName3)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                values.forEachIndexed { index, value ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = if (value == 0) "" else value.toString(),
                                            onValueChange = { text ->
                                                val parsed = text.filter { it.isDigit() }.toIntOrNull() ?: 0
                                                onIntent(SettingsIntent.UpdateTipSuggestionValue(index, parsed))
                                            },
                                            label = { Text("Suggestion ${index + 1}") },
                                            suffix = { Text(suffixText) },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = MaterialTheme.shapes.medium
                                        )
                                        OutlinedTextField(
                                            value = names[index],
                                            onValueChange = { onIntent(SettingsIntent.UpdateTipSuggestionName(index, it.take(50))) },
                                            label = { Text("Name (optional)") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = MaterialTheme.shapes.medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrintReceiptConfigDialog(
    selectedReceipt: PrintReceipt,
    onReceiptChange: (PrintReceipt) -> Unit,
    onDismiss: () -> Unit
) {
    PosDialog(
        onDismissRequest = onDismiss,
        title = "Receipt copies",
        icon = Icons.Default.Receipt,
        iconTint = MaterialTheme.colorScheme.primary,
        iconBackgroundColor = MaterialTheme.colorScheme.primaryContainer,
        confirmText = "Done",
        onConfirm = onDismiss,
        dismissText = null
    ) {
        PrintReceipt.values().forEach { option ->
            SettingsRadioRow(getPrintReceiptLabel(option), selectedReceipt == option) { onReceiptChange(option) }
        }
    }
}

@Composable
fun SdkParamsConfigDialog(
    appId: String,
    merchantId: String,
    secretKey: String,
    hasExistingSecretKey: Boolean,
    isApplying: Boolean,
    isValid: Boolean,
    onAppIdChange: (String) -> Unit,
    onMerchantIdChange: (String) -> Unit,
    onSecretKeyChange: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    timeout: String = "",
    onTimeoutChange: (String) -> Unit = {}
) {
    PosDialog(
        onDismissRequest = onDismiss,
        title = "SDK Parameters",
        icon = Icons.Default.Settings,
        iconTint = MaterialTheme.colorScheme.secondary,
        iconBackgroundColor = MaterialTheme.colorScheme.surfaceVariant,
        confirmText = "Save & Apply",
        onConfirm = onApply,
        confirmEnabled = isValid,
        confirmLoading = isApplying,
        dismissText = "Cancel",
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = appId,
            onValueChange = onAppIdChange,
            label = { Text("App ID (required)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = merchantId,
            onValueChange = onMerchantIdChange,
            label = { Text("Merchant ID (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = secretKey,
            onValueChange = onSecretKeyChange,
            label = { Text("Secret Key") },
            placeholder = {
                if (hasExistingSecretKey && secretKey.isEmpty()) Text("••••••••")
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            supportingText = {
                Text(
                    if (hasExistingSecretKey && secretKey.isEmpty()) {
                        "Existing key hidden. Enter new key to update."
                    } else {
                        "Can be empty for some environments"
                    }
                )
            },
            shape = MaterialTheme.shapes.medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = timeout,
            onValueChange = onTimeoutChange,
            label = { Text("Per-request timeout (ms)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text("Default: 180000 ms.") },
            shape = MaterialTheme.shapes.medium
        )
    }
}

@Composable
fun PrintReceiptConfigurationCard(
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    selectedReceipt: PrintReceipt,
    onReceiptChange: (PrintReceipt) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = rememberDebouncedClick { onExpandChange(!isExpanded) }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Receipt copies",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = getPrintReceiptLabel(selectedReceipt),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    HorizontalDivider(
                        modifier = Modifier.padding(bottom = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                    )
                    PrintReceipt.values().forEach { option ->
                        SettingsRadioRow(getPrintReceiptLabel(option), selectedReceipt == option) { onReceiptChange(option) }
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun CloudTipsPreview() {
    com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme {
        Column(Modifier.padding(16.dp)) {
            TipConfigSectionContent(SettingsState(selectedMode = com.sunmi.tapro.taplink.demo.model.ConnectionMode.CLOUD), {})
        }
    }
}
