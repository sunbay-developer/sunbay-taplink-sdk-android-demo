package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sunmi.tapro.taplink.saf.ui.components.safWindowSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.demo.ui.components.TaplinkMark
import com.sunmi.tapro.taplink.demo.ui.components.posPressFeedback
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCategory
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuItem
import com.sunmi.tapro.taplink.saf.ui.theme.SafDemoTheme
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantCheckoutScreen(
    viewModel: RestaurantCheckoutViewModel,
    onReviewCheck: () -> Unit,
    onOpenRecentChecks: () -> Unit,
    onOpenSafQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUsbDevices: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onIntent = viewModel::handleIntent
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onIntent(RestaurantCheckoutIntent.RefreshTerminalState)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    RestaurantCheckoutContent(state, onIntent, onReviewCheck, onOpenRecentChecks,
        onOpenSafQueue, onOpenSettings, onOpenUsbDevices)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RestaurantCheckoutContent(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onReviewCheck: () -> Unit,
    onOpenRecentChecks: () -> Unit,
    onOpenSafQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUsbDevices: () -> Unit,
) {
    var showCart by remember { mutableStateOf(false) }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = fontScale <= 1.3f && (maxWidth >= 720.dp || (maxWidth >= 600.dp && maxHeight < 480.dp))
        val cartWidth = if (maxWidth >= 900.dp) 340.dp else 280.dp
        Scaffold(
            topBar = {
                CheckoutHeader(state, onOpenRecentChecks, onOpenSafQueue, onOpenSettings, onOpenUsbDevices)
            },
            bottomBar = {
                if (!split) MobileCartBar(state.quantities.values.sum(), state.subtotalCents,
                    state.subtotalCents > 0, onOpenCart = { showCart = true })
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { padding ->
            if (split) {
                Row(Modifier.fillMaxSize().padding(padding).padding(end = 16.dp, bottom = 16.dp)) {
                    OrderWorkspace(state, onIntent, Modifier.weight(1f).fillMaxHeight())
                    CartPanel(state, onIntent, onReviewCheck,
                        Modifier.width(cartWidth).fillMaxHeight())
                }
            } else {
                OrderWorkspace(state, onIntent, Modifier.fillMaxSize().padding(padding))
            }
        }
    }

    if (showCart) {
        ModalBottomSheet(
            onDismissRequest = { showCart = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            CartContent(
                state = state,
                onIntent = onIntent,
                onReviewCheck = {
                    showCart = false
                    onReviewCheck()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun CheckoutHeader(
    state: RestaurantCheckoutState,
    onOpenRecentChecks: () -> Unit,
    onOpenSafQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUsbDevices: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxWidth().statusBarsPadding()) {
            val compact = maxWidth < 600.dp || LocalDensity.current.fontScale > 1.3f
            val stackedStatus = maxWidth < 360.dp && LocalDensity.current.fontScale > 1.3f
            val actions: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenUsbDevices) { Icon(Icons.Default.Usb, "USB devices") }
                    IconButton(onClick = onOpenRecentChecks) { Icon(Icons.Default.History, "Recent checks") }
                    IconButton(onClick = onOpenSafQueue, modifier = Modifier.semantics {
                        onClick(label = "Open Store-and-Forward", action = null)
                    }) { SafStatusIcon(state.saleMode, state.terminalOfflineModeEnabled) }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Settings") }
                }
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TaplinkMark()
                    Column(Modifier.weight(1f)) {
                        Text("Sunbay Bistro", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (!compact) CheckoutStatusStrip(state.connectionState)
                    }
                    if (!compact) actions()
                }
                if (stackedStatus) {
                    CheckoutStatusStrip(state.connectionState)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { actions() }
                } else if (compact) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { CheckoutStatusStrip(state.connectionState) }
                        actions()
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderWorkspace(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { onIntent(RestaurantCheckoutIntent.SetSearchQuery(it)) },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search menu") },
            singleLine = true,
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RestaurantMenuCategory.entries) { category ->
                FilterChip(
                    selected = state.selectedCategory == category,
                    onClick = {
                        onIntent(RestaurantCheckoutIntent.SetCategory(category))
                    },
                    leadingIcon = if (category == RestaurantMenuCategory.FAVORITES) {
                        {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    label = { Text(category.displayName) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (state.visibleMenuItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("No menu items found", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (LocalDensity.current.fontScale > 1.3f) 200.dp else 140.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.visibleMenuItems, key = { it.id }) { menuItem ->
                    MenuProductCard(
                        item = menuItem,
                        quantity = state.quantities[menuItem.id] ?: 0,
                        onAdd = {
                            onIntent(
                                RestaurantCheckoutIntent.ChangeQuantity(menuItem.id, 1)
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuProductCard(
    item: RestaurantMenuItem,
    quantity: Int,
    onAdd: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val compact = safWindowSize().height < 480.dp
    Card(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth().posPressFeedback(interactionSource).semantics {
            stateDescription = "$quantity in check"
        },
        interactionSource = interactionSource,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (quantity > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!compact) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Icon(if (item.category == RestaurantMenuCategory.DRINKS) Icons.Default.LocalCafe else Icons.Default.Restaurant,
                        null, Modifier.padding(10.dp).size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                if (quantity > 0) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                        Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Check, null, Modifier.size(14.dp))
                            Text(quantity.toString(), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.heightIn(min = 44.dp))
            if (!compact) Text(item.description, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.heightIn(min = 48.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(RestaurantAmount.formatCents(item.priceCents), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold)
                Icon(Icons.Default.Add, "Add ${item.name}", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun CartPanel(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onReviewCheck: () -> Unit,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        CartContent(
            state = state,
            onIntent = onIntent,
            onReviewCheck = onReviewCheck,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
internal fun CartContent(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onReviewCheck: () -> Unit,
    modifier: Modifier,
) {
    val selectedItems = state.menuItems.filter { (state.quantities[it.id] ?: 0) > 0 }
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.ShoppingCart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(8.dp))
            Text(
                "Current Check",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        if (selectedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                    Text("Your check is empty", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(selectedItems, key = { it.id }) { item ->
                    CartLineItem(
                        item = item,
                        quantity = state.quantities[item.id] ?: 0,
                        onDecrease = {
                            onIntent(RestaurantCheckoutIntent.ChangeQuantity(item.id, -1))
                        },
                        onIncrease = {
                            onIntent(RestaurantCheckoutIntent.ChangeQuantity(item.id, 1))
                        },
                        onDelete = {
                            onIntent(RestaurantCheckoutIntent.RemoveItem(item.id))
                        },
                    )
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Subtotal", modifier = Modifier.weight(1f))
            Text(
                RestaurantAmount.formatCents(state.subtotalCents),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onReviewCheck,
            enabled = selectedItems.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Review Check")
        }
    }
}

@Composable
private fun CartLineItem(
    item: RestaurantMenuItem,
    quantity: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(RestaurantAmount.formatCents(item.priceCents * quantity),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrease) { Icon(Icons.Default.Remove, "Decrease ${item.name}", Modifier.size(18.dp)) }
            Text(quantity.toString(), fontWeight = FontWeight.Bold)
            IconButton(onClick = onIncrease) { Icon(Icons.Default.Add, "Increase ${item.name}", Modifier.size(18.dp)) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "Remove ${item.name}", tint = MaterialTheme.colorScheme.error) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun MobileCartBar(
    itemCount: Int,
    subtotalCents: Long,
    enabled: Boolean,
    onOpenCart: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (itemCount == 1) "1 item" else "$itemCount items",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    RestaurantAmount.formatCents(subtotalCents),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(onClick = onOpenCart, enabled = enabled, modifier = Modifier.heightIn(min = 56.dp), shape = MaterialTheme.shapes.medium) {
                Icon(Icons.Default.ShoppingCart, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("View Cart")
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, widthDp = 1024, heightDp = 720)
@Composable
private fun CartAndMenuPreview() {
    SafDemoTheme {
        RestaurantCheckoutContent(RestaurantCheckoutState(quantities = mapOf("burger" to 2, "fries" to 1)), {}, {}, {}, {}, {}, {})
    }
}
