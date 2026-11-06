package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import androidx.compose.material3.TopAppBarDefaults
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.RestaurantSaleMode
import com.sunmi.tapro.taplink.saf.ui.components.MessageCard
import com.sunmi.tapro.taplink.saf.ui.components.SafPageTitle
import com.sunmi.tapro.taplink.saf.ui.components.safWindowSize
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantPaymentReviewScreen(
    viewModel: RestaurantCheckoutViewModel,
    onBack: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RestaurantPaymentReviewContent(state, viewModel::handleIntent, onBack, onOpenResult)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RestaurantPaymentReviewContent(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onBack: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val window = safWindowSize()
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val split = if (fontScale > 1.3f) window.width >= 1000.dp else
        window.width >= 720.dp || (window.width >= 600.dp && window.height < 480.dp)
    val dialogBodyMaxHeight = safWindowSize().height * 0.45f
    var showPaymentConfirmation by remember { mutableStateOf(false) }

    val handleBack = {
        if (state.isPaying) onIntent(RestaurantCheckoutIntent.RequestAbort) else onBack()
    }
    BackHandler(onBack = handleBack)
    LaunchedEffect(state.navigationRequestId) {
        state.navigationRequestId?.let {
            onOpenResult(it)
            onIntent(RestaurantCheckoutIntent.NavigationHandled)
        }
    }

    Scaffold(
        bottomBar = {
            if (!split && !state.isPaying) {
                Surface(color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    PayCheckButton(state, { showPaymentConfirmation = true },
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.brandSurface),
                title = {
                    Column {
                        SafPageTitle(if (state.isPaying) "Payment in progress" else "Settle")
                        CheckoutStatusStrip(
                            connectionState = state.connectionState,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = handleBack, enabled = !state.isPaying || state.paymentProgress?.canAbort == true) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    SafStatusIcon(
                        saleMode = state.saleMode,
                        terminalOfflineModeEnabled = state.terminalOfflineModeEnabled,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val progress = state.paymentProgress
            val progressContent: @Composable () -> Unit = {
                if (progress != null) RestaurantPaymentProgressContent(
                    progress = progress,
                    connected = state.connectionState is ConnectionState.Connected,
                    onCancel = { onIntent(RestaurantCheckoutIntent.RequestAbort) },
                    onQuery = { onIntent(RestaurantCheckoutIntent.QueryActivePayment) },
                )
            }
            if (split) {
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CheckSummary(state, Modifier.width((window.width * 0.36f).coerceIn(240.dp, 380.dp))
                        .verticalScroll(rememberScrollState()))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.isPaying && progress != null) {
                            progressContent()
                        } else {
                            PaymentOptions(
                                state = state,
                                onIntent = onIntent,
                                onSubmit = { showPaymentConfirmation = true },
                                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                                showPayButton = false,
                            )
                            PayCheckButton(state, { showPaymentConfirmation = true }, Modifier.fillMaxWidth())
                        }
                    }
                }
            } else if (state.isPaying && progress != null) {
                progressContent()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { CheckSummary(state, Modifier.fillMaxWidth()) }
                    item {
                        PaymentOptions(
                            state = state,
                            onIntent = onIntent,
                            onSubmit = { showPaymentConfirmation = true },
                            modifier = Modifier.fillMaxWidth(),
                            showPayButton = false,
                        )
                    }
                }
            }

            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { onIntent(RestaurantCheckoutIntent.DismissMessage) },
                    onAction = {
                        if (it == MessageAction.DISMISS) {
                            onIntent(RestaurantCheckoutIntent.DismissMessage)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                )
            }
        }
    }

    if (state.showAbortConfirmation && state.isPaying) {
        AlertDialog(
            onDismissRequest = { onIntent(RestaurantCheckoutIntent.DismissAbort) },
            title = { Text("Cancel this payment?") },
            text = { Text("A cancellation request will be sent to the terminal. Keep this screen open until the payment result is confirmed.") },
            confirmButton = {
                Button(onClick = { onIntent(RestaurantCheckoutIntent.ConfirmAbort) }) { Text("Cancel payment") }
            },
            dismissButton = {
                OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = { onIntent(RestaurantCheckoutIntent.DismissAbort) }) { Text("Continue payment") }
            },
        )
    }

    if (showPaymentConfirmation) {
        AlertDialog(
            onDismissRequest = { showPaymentConfirmation = false },
            title = { Text("Send check to terminal?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${state.tableName} · ${state.saleMode.displayName}")
                    Text(
                        "Total before terminal-selected tip: " +
                            RestaurantAmount.formatCents(state.estimatedTotalCents),
                        fontWeight = FontWeight.Bold,
                    )
                    if (state.saleMode == RestaurantSaleMode.OFFLINE_ONLY) {
                        Text(
                            "Offline acceptance is not final approval and may be declined later.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPaymentConfirmation = false
                        onIntent(RestaurantCheckoutIntent.SubmitPayment)
                    },
                ) { Text("Take Payment") }
            },
            dismissButton = {
                OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = { showPaymentConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    state.offlineAcceptancePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { onIntent(RestaurantCheckoutIntent.RejectOffline) },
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
                        text = "Offline Transaction Acceptance",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                            .heightIn(max = dialogBodyMaxHeight)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Reference: ${prompt.referenceOrderId}")
                    Text("Transaction request ID: ${prompt.transactionRequestId}")
                    Text(
                        "Amount: ${RestaurantAmount.formatCents(prompt.amountCents)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("${prompt.remainingSeconds} seconds remaining")
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Text(
                            text = "Accepting stores the transaction as pending; it is not " +
                                "issuer authorization or a guarantee of payment. The issuer " +
                                "may decline it after upload, and the merchant bears the " +
                                "associated risk.",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        onClick = rememberDebouncedClick {
                            onIntent(RestaurantCheckoutIntent.RejectOffline)
                        },
                    ) {
                        Text("Decline")
                    }
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        onClick = rememberDebouncedClick {
                            onIntent(RestaurantCheckoutIntent.AcceptOffline)
                        },
                    ) {
                        Text(
                            text = "Accept Offline",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun CheckSummary(
    state: RestaurantCheckoutState,
    modifier: Modifier,
) {
    Card(modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.brandSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                state.tableName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (state.diningMode == com.sunmi.tapro.taplink.saf.model.DiningMode.DINE_IN) {
                    "Dine-in"
                } else {
                    "Takeout"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            state.menuItems.forEach { item ->
                val quantity = state.quantities[item.id] ?: 0
                if (quantity > 0) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("$quantity × ${item.name}", modifier = Modifier.weight(1f))
                        Text(RestaurantAmount.formatCents(item.priceCents * quantity))
                    }
                }
            }
            HorizontalDivider()
            AmountRow("Subtotal", state.subtotalCents)
            AmountRow("Tax", state.taxCents ?: 0L)
            AmountRow("Total before tip", state.estimatedTotalCents, emphasized = true)
        }
    }
}

@Composable
internal fun PaymentOptions(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier,
    showPayButton: Boolean = true,
) {
    Card(modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.taxInput,
                onValueChange = {
                    onIntent(RestaurantCheckoutIntent.SetTaxInput(it))
                },
                label = { Text("Sales tax (USD)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                enabled = !state.isPaying,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Processing route", fontWeight = FontWeight.SemiBold)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.selectableGroup()) {
                    RestaurantSaleMode.entries.forEachIndexed { index, mode ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(selected = state.saleMode == mode, enabled = !state.isPaying,
                                    role = Role.RadioButton,
                                    onClick = { onIntent(RestaurantCheckoutIntent.SetSaleMode(mode)) })
                                .heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = state.saleMode == mode, onClick = null, enabled = !state.isPaying)
                            Text(mode.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (showPayButton) PayCheckButton(state, onSubmit, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PayCheckButton(state: RestaurantCheckoutState, onSubmit: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onSubmit,
        enabled = state.connectionState is ConnectionState.Connected &&
            state.subtotalCents > 0 && state.taxCents != null && !state.isPaying,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Text("Pay ${RestaurantAmount.formatCents(state.estimatedTotalCents)} + tip")
    }
}

@Composable
private fun AmountRow(label: String, cents: Long, emphasized: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Text(
            RestaurantAmount.formatCents(cents),
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasized) MaterialTheme.colorScheme.brandEmphasis else MaterialTheme.colorScheme.onSurface,
            style = (if (emphasized) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge).copy(fontFeatureSettings = "tnum"),
        )
    }
}
