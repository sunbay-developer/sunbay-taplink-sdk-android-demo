package com.sunmi.tapro.taplink.demo.ui.screens.progress.table

import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import com.sunmi.tapro.taplink.demo.ui.screens.progress.SettleLeftPanel
import com.sunmi.tapro.taplink.demo.ui.screens.progress.SettleRightPanel
import com.sunmi.tapro.taplink.demo.ui.screens.progress.TransactionProgressState

@Composable
fun TransactionProgressTableScreen(
    state: TransactionProgressState,
    canSwitchToManualEntry: Boolean,
    showInlineManualEntry: Boolean,
    onAbort: () -> Unit,
    onSwitchToManualEntry: () -> Unit,
    onRetry: () -> Unit,
    onQuery: () -> Unit,
    onSelectPaymentOption: (PaymentOption) -> Unit,
    onStartPayment: () -> Unit,
    onToggleSplit: () -> Unit,
    onSplitAmountChange: (String) -> Unit,
    onSplitCountChange: (Int) -> Unit,
    onSplitLinePaymentOptionChange: (Int, PaymentOption) -> Unit,
    onSplitLineAmountChange: (Int, String) -> Unit,
    onStartSplitLinePayment: (Int) -> Unit,
    onMemberInput: () -> Unit,
    showMemberInputButton: Boolean,
    onTipSelection: () -> Unit,
    showTipSelectionButton: Boolean,
    onDone: () -> Unit = {},
    onCancelOrder: () -> Unit = {},
    onSelectSafMode: (SafModeOption) -> Unit = {}
) {
    var showSummary by rememberSaveable { mutableStateOf(false) }
    val fontScale = LocalDensity.current.fontScale
    @Composable
    fun Summary() {
        Card(
            modifier = Modifier
                .fillMaxSize(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.brandSurface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                SettleLeftPanel(
                    state = state,
                    modifier = Modifier.weight(1f)
                )
                if (showMemberInputButton && state.isReadyForPaymentSelection()) {
                    Button(
                        onClick = onMemberInput,
                        enabled = !state.isAwaitingSecondaryMemberInput,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Enter Member ID on Customer Display")
                    }
                }
                if (showTipSelectionButton &&
                    state.isReadyForPaymentSelection() &&
                    state.transaction?.tipAmount == null
                ) {
                    OutlinedButton(
                        onClick = onTipSelection,
                        enabled = !state.isAwaitingSecondaryTipSelection,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Select Tip on Customer Display")
                    }
                }
            }
        }
    }
    @Composable
    fun Payment(compact: Boolean = false) {
        SettleRightPanel(
            state = state,
            canSwitchToManualEntry = canSwitchToManualEntry,
            showInlineManualEntry = showInlineManualEntry,
            onAbort = onAbort,
            onSwitchToManualEntry = onSwitchToManualEntry,
            onRetry = onRetry,
            onQuery = onQuery,
            onSelectPaymentOption = onSelectPaymentOption,
            onSelectSafMode = onSelectSafMode,
            onStartPayment = onStartPayment,
            onToggleSplit = onToggleSplit,
            onSplitAmountChange = onSplitAmountChange,
            onSplitCountChange = onSplitCountChange,
            onSplitLinePaymentOptionChange = onSplitLinePaymentOptionChange,
            onSplitLineAmountChange = onSplitLineAmountChange,
            onStartSplitLinePayment = onStartSplitLinePayment,
            onDone = onDone,
            onCancelOrder = onCancelOrder,
            useTableSplitUi = true,
            onShowSummary = if (compact) ({ showSummary = true }) else null
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val summaryWidth = (maxWidth * 0.36f).coerceIn(280.dp, 380.dp)
        val split = maxWidth >= if (fontScale > 1.3f) 1000.dp else 720.dp
        if (split) {
            Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.width(summaryWidth).fillMaxHeight()) { Summary() }
                Box(Modifier.weight(1f).fillMaxHeight()) { Payment() }
            }
        } else {
            Payment(compact = true)
            if (showSummary) {
                AlertDialog(
                    onDismissRequest = { showSummary = false },
                    title = { Text("Order summary") },
                    text = { Box(Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.65f)) { Summary() } },
                    confirmButton = { TextButton(onClick = { showSummary = false }) { Text("Done") } },
                )
            }
        }
    }
}
